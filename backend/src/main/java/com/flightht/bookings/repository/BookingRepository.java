package com.flightht.bookings.repository;

import com.flightht.bookings.model.Booking;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface BookingRepository extends JpaRepository<Booking, Long> {
    long countByStatus(String status);
    Optional<Booking> findByPaymentReference(String paymentReference);
}
