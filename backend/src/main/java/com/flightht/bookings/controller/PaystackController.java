package com.flightht.bookings.controller;

import com.flightht.bookings.service.PaystackService;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/payments")
@CrossOrigin(origins = "${APP_CORS_ORIGIN:http://localhost:5173}")
@Validated
public class PaystackController {
    private final PaystackService paystack;

    public PaystackController(PaystackService paystack) {
        this.paystack = paystack;
    }

    public record InitializeRequest(@NotNull @Positive Long bookingId) {}
    public record VerifyRequest(@NotBlank String reference) {}

    @PostMapping("/paystack/initialize")
    public Map<String, Object> initialize(@jakarta.validation.Valid @RequestBody InitializeRequest request) {
        return paystack.initialize(request.bookingId());
    }

    @GetMapping("/paystack/verify/{reference}")
    public Map<String, Object> verify(@PathVariable String reference) {
        return paystack.verify(reference);
    }
}
