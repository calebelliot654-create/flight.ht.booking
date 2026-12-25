package com.flightht.bookings.controller;

import com.flightht.bookings.service.DuffelService;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import java.time.LocalDate;
import java.util.Map;
import java.util.List;

@RestController
@RequestMapping("/api")
@CrossOrigin(origins = "${APP_CORS_ORIGIN:http://localhost:5173}")
public class ApiController {
    private final DuffelService duffel;

    public ApiController(DuffelService duffel) {
        this.duffel = duffel;
    }

    @GetMapping("/health")
    public Map<String,String> health() {
        return Map.of("status","ok","application","Flight.ht Bookings");
    }

    @GetMapping("/flights/search")
    public Map<String,Object> flights(
            @RequestParam String origin,
            @RequestParam String destination,
            @RequestParam String departureDate,
            @RequestParam(defaultValue="1") int adults,
            @RequestParam(defaultValue="economy") String cabin,
            @RequestParam(defaultValue="oneway") String tripType,
            @RequestParam(required=false) String returnDate) {
        if (origin.isBlank() || destination.isBlank() || adults < 1 || adults > 9) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Enter a valid route and 1–9 adult travellers.");
        }
        LocalDate depart = parseDate(departureDate, "departureDate");
        String originCode = airportCode(origin);
        String destinationCode = airportCode(destination);
        if (originCode.equals(destinationCode)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Origin and destination must be different.");
        }
        LocalDate ret = null;
        if ("round".equalsIgnoreCase(tripType) && returnDate != null && !returnDate.isBlank()) {
            ret = parseDate(returnDate, "returnDate");
            if (ret.isBefore(depart)) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Return date must be on or after departure date.");
        }
        return duffel.searchFlights(originCode, destinationCode, depart, ret, adults, cabin);
    }

    @GetMapping("/hotels/search")
    public Map<String,Object> hotels(
            @RequestParam String destination,
            @RequestParam String checkIn,
            @RequestParam String checkOut,
            @RequestParam(defaultValue="2") int guests,
            @RequestParam(defaultValue="1") int rooms,
            @RequestParam(required=false) Double latitude,
            @RequestParam(required=false) Double longitude) {
        if (destination.isBlank() || guests < 1 || guests > 16 || rooms < 1 || rooms > 8) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Enter a destination, 1–16 guests and 1–8 rooms.");
        }
        LocalDate in = parseDate(checkIn, "checkIn");
        LocalDate out = parseDate(checkOut, "checkOut");
        if (!out.isAfter(in)) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Check-out must be after check-in.");
        if (latitude == null || longitude == null || latitude < -90 || latitude > 90 || longitude < -180 || longitude > 180) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                "Duffel Stays needs map coordinates for the destination. Enter valid latitude and longitude to search hotels.");
        }
        return duffel.searchStays(destination, in, out, guests, rooms, latitude, longitude);
    }

    @PostMapping("/flights/offers/{offerId}/revalidate")
    public Map<String,Object> revalidateFlight(@PathVariable String offerId) {
        return duffel.retrieveFlightOffer(offerId);
    }

    @PostMapping("/hotels/search-results/{searchResultId}/rates")
    public Map<String,Object> hotelRates(@PathVariable String searchResultId) {
        return duffel.fetchStayRates(searchResultId);
    }

    @PostMapping("/hotels/rates/{rateId}/quote")
    public Map<String,Object> hotelQuote(@PathVariable String rateId) {
        return duffel.createStayQuote(rateId);
    }

    private LocalDate parseDate(String value, String field) {
        try { return LocalDate.parse(value); }
        catch (Exception ex) { throw new ResponseStatusException(HttpStatus.BAD_REQUEST, field + " must be a valid YYYY-MM-DD date."); }
    }

    private String airportCode(String value) {
        var matcher = java.util.regex.Pattern.compile("\\(([A-Za-z]{3})\\)").matcher(value);
        String code = matcher.find() ? matcher.group(1) : value.trim();
        code = code.toUpperCase();
        if (!code.matches("[A-Z]{3}")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                "Use a three-letter airport code, for example ACC or LHR. You can enter 'Accra (ACC)'.");
        }
        return code;
    }
}
