package com.flightht.bookings.controller;

import com.flightht.bookings.model.Booking;
import com.flightht.bookings.repository.BookingRepository;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;

@RestController
@RequestMapping("/api/bookings")
@CrossOrigin(origins = "${APP_CORS_ORIGIN:http://localhost:5173}")
public class BookingController {
    private final BookingRepository bookings;

    public BookingController(BookingRepository bookings) {
        this.bookings = bookings;
    }

    public record CreateBookingRequest(
        @NotBlank @Size(max = 20) String type,
        @NotBlank @Email @Size(max = 254) String customerEmail,
        @NotBlank @Size(max = 120) String customerName,
        @Size(max = 40) String phone,
        @NotBlank @Size(max = 500) String summary,
        @Size(max = 2000) String notes
    ) {}

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, Object> create(@Valid @RequestBody CreateBookingRequest request) {
        String type = request.type().trim().toUpperCase();
        if (!type.equals("FLIGHT") && !type.equals("HOTEL")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Booking type must be FLIGHT or HOTEL.");
        }

        Booking booking = new Booking(
            type,
            request.customerEmail().trim().toLowerCase(),
            request.summary().trim(),
            request.customerName().trim(),
            request.phone() == null ? null : request.phone().trim(),
            request.notes() == null ? null : request.notes().trim()
        );
        Booking saved = bookings.save(booking);

        return Map.of(
            "id", saved.getId(),
            "type", saved.getType(),
            "status", saved.getStatus(),
            "paymentStatus", saved.getPaymentStatus(),
            "message", "Your booking request has been saved. It is not yet a confirmed ticket or hotel reservation."
        );
    }
}
