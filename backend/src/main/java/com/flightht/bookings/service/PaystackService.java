package com.flightht.bookings.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.flightht.bookings.model.Booking;
import com.flightht.bookings.repository.BookingRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

import java.util.Map;
import java.util.UUID;

@Service
public class PaystackService {
    private final BookingRepository bookings;
    private final RestClient client;
    private final String secretKey;
    private final String callbackUrl;

    public PaystackService(BookingRepository bookings,
            @Value("${PAYSTACK_SECRET_KEY:}") String secretKey,
            @Value("${PAYSTACK_CALLBACK_URL:}") String callbackUrl) {
        this.bookings = bookings;
        this.secretKey = secretKey;
        this.callbackUrl = callbackUrl;
        this.client = RestClient.builder().baseUrl("https://api.paystack.co")
                .defaultHeader(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE).build();
    }

    private void requireConfigured() {
        if (secretKey == null || secretKey.isBlank()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Paystack is not configured on the backend.");
        }
    }

    @Transactional
    public Map<String, Object> initialize(Long bookingId) {
        requireConfigured();
        Booking booking = bookings.findById(bookingId).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Booking not found."));
        if (booking.getAmountMinor() == null || booking.getAmountMinor() <= 0
                || booking.getCurrency() == null || booking.getCurrency().isBlank()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "This booking has no trusted server-side price. Payment cannot be initialized.");
        }
        if ("PAID".equals(booking.getPaymentStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This booking is already paid.");
        }

        String reference = "FHT-" + booking.getId() + "-" + UUID.randomUUID().toString().replace("-", "");
        Map<String, Object> payload = new java.util.HashMap<>();
        payload.put("email", booking.getCustomerEmail());
        payload.put("amount", booking.getAmountMinor());
        payload.put("currency", booking.getCurrency().toUpperCase());
        payload.put("reference", reference);
        if (callbackUrl != null && !callbackUrl.isBlank()) payload.put("callback_url", callbackUrl);
        payload.put("metadata", Map.of("booking_id", booking.getId(), "platform", "Flight.ht Bookings"));

        JsonNode response = client.post().uri("/transaction/initialize")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + secretKey)
                .body(payload).retrieve().body(JsonNode.class);
        if (response == null || !response.path("status").asBoolean(false)
                || !response.path("data").path("authorization_url").isTextual()) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "Paystack did not return a valid payment authorization URL.");
        }
        booking.setPaymentReference(reference);
        booking.setPaymentStatus("PENDING");
        bookings.save(booking);
        JsonNode data = response.path("data");
        return Map.of("status", "pending", "reference", reference,
                "authorizationUrl", data.path("authorization_url").asText(),
                "accessCode", data.path("access_code").asText(""));
    }

    @Transactional
    public Map<String, Object> verify(String reference) {
        requireConfigured();
        if (reference == null || reference.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Payment reference is required.");
        }
        Booking booking = bookings.findByPaymentReference(reference)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Payment reference not found."));

        JsonNode response = client.get().uri("/transaction/verify/{reference}", reference)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + secretKey)
                .retrieve().body(JsonNode.class);
        JsonNode data = response == null ? null : response.path("data");
        boolean successful = response != null && response.path("status").asBoolean(false)
                && data != null && "success".equalsIgnoreCase(data.path("status").asText())
                && data.path("amount").asLong(-1) == booking.getAmountMinor()
                && booking.getCurrency().equalsIgnoreCase(data.path("currency").asText())
                && reference.equals(data.path("reference").asText());

        if (successful) {
            booking.setPaymentStatus("PAID");
            booking.setStatus("PAID");
            bookings.save(booking);
            return Map.of("status", "success", "paid", true, "bookingId", booking.getId(),
                    "reference", reference, "amount", booking.getAmountMinor(), "currency", booking.getCurrency());
        }
        String paystackStatus = data == null ? "unknown" : data.path("status").asText("unknown");
        return Map.of("status", paystackStatus, "paid", false, "reference", reference);
    }
}
