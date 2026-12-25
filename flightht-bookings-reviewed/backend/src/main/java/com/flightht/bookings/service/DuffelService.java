package com.flightht.bookings.service;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

import java.time.LocalDate;
import java.util.*;

@Service
public class DuffelService {
    private final RestClient client;
    private final String accessToken;

    public DuffelService(@Value("${DUFFEL_ACCESS_TOKEN:}") String accessToken) {
        this.accessToken = accessToken == null ? "" : accessToken.trim();
        this.client = RestClient.builder()
            .baseUrl("https://api.duffel.com")
            .defaultHeader(HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE)
            .defaultHeader(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
            .defaultHeader("Duffel-Version", "v2")
            .build();
    }

    private void requireToken() {
        if (accessToken.isBlank()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                "Duffel is not configured. Add DUFFEL_ACCESS_TOKEN to the backend environment.");
        }
    }

    public Map<String,Object> searchFlights(String origin, String destination, LocalDate departure,
                                            LocalDate returnDate, int adults, String cabin) {
        requireToken();
        String normalizedCabin = normalizeCabin(cabin);
        List<Map<String,Object>> slices = new ArrayList<>();
        slices.add(Map.of("origin", origin, "destination", destination, "departure_date", departure.toString()));
        if (returnDate != null) {
            slices.add(Map.of("origin", destination, "destination", origin, "departure_date", returnDate.toString()));
        }
        List<Map<String,Object>> passengers = new ArrayList<>();
        for (int i = 0; i < adults; i++) passengers.add(Map.of("type", "adult"));

        Map<String,Object> data = new LinkedHashMap<>();
        data.put("slices", slices);
        data.put("passengers", passengers);
        data.put("cabin_class", normalizedCabin);
        Map<String,Object> payload = Map.of("data", data);

        try {
            JsonNode response = client.post()
                .uri("/air/offer_requests?return_offers=true&supplier_timeout=20000")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .body(payload)
                .retrieve().body(JsonNode.class);

            JsonNode offers = response == null ? null : response.path("data").path("offers");
            List<Map<String,Object>> results = new ArrayList<>();
            if (offers != null && offers.isArray()) {
                for (JsonNode offer : offers) {
                    JsonNode firstSlice = offer.path("slices").path(0);
                    JsonNode firstSegment = firstSlice.path("segments").path(0);
                    String carrier = text(firstSegment.path("operating_carrier").path("name"), "Airline");
                    StringBuilder itinerary = new StringBuilder();
                    JsonNode allSlices = offer.path("slices");
                    for (int sliceIndex = 0; sliceIndex < allSlices.size(); sliceIndex++) {
                        JsonNode slice = allSlices.path(sliceIndex);
                        JsonNode segments = slice.path("segments");
                        if (segments.isArray() && segments.size() > 0) {
                            JsonNode first = segments.path(0);
                            JsonNode last = segments.path(segments.size() - 1);
                            if (itinerary.length() > 0) itinerary.append(" | ");
                            itinerary.append(text(first.path("origin").path("iata_code"), ""))
                                .append(" → ")
                                .append(text(last.path("destination").path("iata_code"), ""));
                            String start = text(first.path("departing_at"), "");
                            String end = text(last.path("arriving_at"), "");
                            if (!start.isBlank()) itinerary.append(" · ").append(start);
                            if (!end.isBlank()) itinerary.append(" – ").append(end);
                        }
                    }
                    String route = origin + " → " + destination;
                    Map<String,Object> price = new LinkedHashMap<>();
                    price.put("amount", text(offer.path("total_amount"), ""));
                    price.put("currency", text(offer.path("total_currency"), ""));
                    Map<String,Object> item = new LinkedHashMap<>();
                    item.put("id", text(offer.path("id"), ""));
                    item.put("offerId", text(offer.path("id"), ""));
                    item.put("name", carrier);
                    item.put("title", carrier + " · " + route);
                    item.put("description", itinerary.length() == 0 ? route : itinerary.toString());
                    item.put("route", route);
                    item.put("price", price);
                    item.put("expiresAt", text(offer.path("expires_at"), ""));
                    results.add(item);
                }
            }
            Map<String,Object> result = new LinkedHashMap<>();
            result.put("configured", true);
            result.put("provider", "Duffel");
            result.put("offerRequestId", text(response == null ? null : response.path("data").path("id"), ""));
            result.put("offers", results);
            result.put("message", results.isEmpty()
                ? "Duffel accepted the flight search but returned no offers. Try different dates or airports."
                : "Live flight offers returned by Duffel. Prices and availability can change.");
            return result;
        } catch (RestClientResponseException ex) {
            throw supplierError("Duffel flight search", ex);
        } catch (ResponseStatusException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Could not complete the Duffel flight search. Please try again.");
        }
    }

    public Map<String,Object> searchStays(String destination, LocalDate checkIn, LocalDate checkOut,
                                          int guests, int rooms, double latitude, double longitude) {
        requireToken();
        List<Map<String,Object>> guestList = new ArrayList<>();
        for (int i = 0; i < guests; i++) guestList.add(Map.of("type", "adult"));

        Map<String,Object> location = Map.of(
            "radius", 20,
            "geographic_coordinates", Map.of("latitude", latitude, "longitude", longitude)
        );
        Map<String,Object> data = new LinkedHashMap<>();
        data.put("check_in_date", checkIn.toString());
        data.put("check_out_date", checkOut.toString());
        data.put("location", location);
        data.put("rooms", rooms);
        data.put("guests", guestList);

        try {
            JsonNode response = client.post().uri("/stays/search")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .body(Map.of("data", data))
                .retrieve().body(JsonNode.class);

            JsonNode resultsNode = response == null ? null : response.path("data");
            List<Map<String,Object>> results = new ArrayList<>();
            if (resultsNode != null && resultsNode.isArray()) {
                for (JsonNode result : resultsNode) {
                    JsonNode accommodation = result.path("accommodation");
                    JsonNode rate = result.path("cheapest_rate_total_amount");
                    Map<String,Object> price = new LinkedHashMap<>();
                    price.put("amount", rate.isMissingNode() ? "" : rate.asText());
                    price.put("currency", text(result.path("cheapest_rate_currency"), ""));
                    Map<String,Object> item = new LinkedHashMap<>();
                    String name = text(accommodation.path("name"), "Accommodation");
                    item.put("id", text(result.path("id"), ""));
                    item.put("name", name);
                    item.put("title", name);
                    item.put("description", text(accommodation.path("location").path("address"), destination));
                    item.put("location", destination);
                    item.put("price", price);
                    results.add(item);
                }
            }
            return Map.of(
                "configured", true,
                "provider", "Duffel Stays",
                "properties", results,
                "message", results.isEmpty()
                    ? "Duffel Stays returned no available properties for these dates and location."
                    : "Live accommodation results returned by Duffel Stays. Confirm room rates before booking."
            );
        } catch (RestClientResponseException ex) {
            throw supplierError("Duffel Stays search", ex);
        } catch (Exception ex) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Could not complete the Duffel hotel search. Please try again.");
        }
    }


    public Map<String,Object> fetchStayRates(String searchResultId) {
        requireToken();
        try {
            JsonNode response = client.post().uri("/stays/search_results/{id}/actions/fetch_all_rates", searchResultId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .retrieve().body(JsonNode.class);
            JsonNode data = response == null ? null : response.path("data");
            List<Map<String,Object>> rooms = new ArrayList<>();
            JsonNode roomNodes = data == null ? null : data.path("accommodation").path("rooms");
            if (roomNodes != null && roomNodes.isArray()) {
                for (JsonNode room : roomNodes) {
                    List<Map<String,Object>> rates = new ArrayList<>();
                    JsonNode rateNodes = room.path("rates");
                    if (rateNodes.isArray()) for (JsonNode rate : rateNodes) {
                        Map<String,Object> r = new LinkedHashMap<>();
                        r.put("id", text(rate.path("id"), ""));
                        r.put("name", text(rate.path("name"), "Room rate"));
                        r.put("description", text(rate.path("description"), ""));
                        r.put("totalAmount", text(rate.path("total_amount"), ""));
                        r.put("currency", text(rate.path("total_currency"), ""));
                        r.put("paymentType", text(rate.path("payment_type"), ""));
                        r.put("cancellationTimeline", rate.path("cancellation_timeline"));
                        rates.add(r);
                    }
                    Map<String,Object> roomMap = new LinkedHashMap<>();
                    roomMap.put("name", text(room.path("name"), "Room"));
                    roomMap.put("rates", rates);
                    roomMap.put("photos", room.path("photos"));
                    rooms.add(roomMap);
                }
            }
            return Map.of("searchResultId", searchResultId, "accommodation", data == null ? Map.of() : data.path("accommodation"), "rooms", rooms);
        } catch (RestClientResponseException ex) { throw supplierError("Duffel room-rate retrieval", ex); }
    }

    public Map<String,Object> createStayQuote(String rateId) {
        requireToken();
        try {
            JsonNode response = client.post().uri("/stays/quotes")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .body(Map.of("data", Map.of("rate_id", rateId)))
                .retrieve().body(JsonNode.class);
            JsonNode data = response == null ? null : response.path("data");
            if (data == null || !data.path("id").isTextual()) throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Duffel did not return a valid hotel quote.");
            return Map.of("quoteId", text(data.path("id"), ""), "totalAmount", text(data.path("total_amount"), ""), "currency", text(data.path("total_currency"), ""), "checkIn", text(data.path("check_in_date"), ""), "checkOut", text(data.path("check_out_date"), ""), "accommodation", data.path("accommodation"));
        } catch (RestClientResponseException ex) { throw supplierError("Duffel final hotel quote", ex); }
    }

    public Map<String,Object> retrieveFlightOffer(String offerId) {
        requireToken();
        try {
            JsonNode response = client.get().uri("/air/offers/{id}", offerId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .retrieve().body(JsonNode.class);
            JsonNode data = response == null ? null : response.path("data");
            if (data == null || !data.path("id").isTextual()) throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Duffel did not return the selected flight offer.");
            return Map.of("offerId", text(data.path("id"), ""), "amount", text(data.path("total_amount"), ""), "currency", text(data.path("total_currency"), ""), "expiresAt", text(data.path("expires_at"), ""), "paymentRequirements", data.path("payment_requirements"), "offer", data);
        } catch (RestClientResponseException ex) { throw supplierError("Duffel flight offer revalidation", ex); }
    }

    private String normalizeCabin(String cabin) {
        String value = cabin == null ? "economy" : cabin.trim().toLowerCase().replace(' ', '_');
        if (value.equals("premium_economy") || value.equals("business") || value.equals("first") || value.equals("economy")) return value;
        return "economy";
    }

    private String text(JsonNode node, String fallback) {
        return node == null || node.isMissingNode() || node.isNull() ? fallback : node.asText(fallback);
    }

    private ResponseStatusException supplierError(String label, RestClientResponseException ex) {
        // Do not return supplier response bodies: they can contain internal details.
        if (ex.getStatusCode().is4xxClientError()) {
            return new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                label + " rejected the request. Check that your Duffel token is valid and that Duffel Stays access is enabled for hotel searches.");
        }
        return new ResponseStatusException(HttpStatus.BAD_GATEWAY, label + " is temporarily unavailable. Please try again.");
    }
}
