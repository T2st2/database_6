package com.hotel.hotel.controller;

import static com.hotel.hotel.controller.AccountController.*;
import com.hotel.hotel.dto.ManagedReservationPage;
import com.hotel.hotel.dto.ManagedReservationSummary;
import com.hotel.hotel.dto.ReservationRequest;
import com.hotel.hotel.dto.ReservationResponse;
import com.hotel.hotel.service.ReservationService;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class ReservationController {
    private final ReservationService service;
    public ReservationController(ReservationService service) { this.service = service; }

    @PostMapping("/reservations")
    @ResponseStatus(HttpStatus.CREATED)
    public ReservationResponse create(@RequestBody ReservationRequest input, HttpServletRequest request) {
        return service.create(requireAccount(request, MEMBER_ID), input);
    }

    @GetMapping("/reservations")
    public List<ReservationResponse> list(HttpServletRequest request) {
        return service.list(requireAccount(request, MEMBER_ID));
    }

    @GetMapping("/reservations/{reservationId}")
    public ReservationResponse get(@PathVariable("reservationId") int id, HttpServletRequest request) {
        return service.get(requireAccount(request, MEMBER_ID), id);
    }

    public record CancelInput(String reason) {}

    @PostMapping("/reservations/{reservationId}/cancel")
    public ReservationResponse cancel(@PathVariable("reservationId") int id,
                                      @RequestBody CancelInput input, HttpServletRequest request) {
        return service.cancel(requireAccount(request, MEMBER_ID), id, input.reason());
    }

    @GetMapping("/manager/hotels/{hotelId}/reservations")
    public ManagedReservationPage managedList(@PathVariable("hotelId") int hotelId,
            @RequestParam(name = "status", defaultValue = "") String status,
            @RequestParam(name = "keyword", defaultValue = "") String keyword,
            @RequestParam(name = "page", defaultValue = "1") int page, HttpServletRequest request) {
        return service.managedList(requireAccount(request, MANAGER_ID), hotelId, status, keyword, page);
    }

    @GetMapping("/manager/hotels/{hotelId}/reservations/{reservationId}")
    public ReservationResponse managedDetail(@PathVariable("hotelId") int hotelId,
            @PathVariable("reservationId") int id, HttpServletRequest request) {
        return service.managedDetail(requireAccount(request, MANAGER_ID), hotelId, id);
    }

    @GetMapping("/manager/hotels/{hotelId}/reservation-summary")
    public ManagedReservationSummary managedSummary(@PathVariable("hotelId") int hotelId, HttpServletRequest request) {
        return service.managedSummary(requireAccount(request, MANAGER_ID), hotelId);
    }

    @PostMapping("/manager/hotels/{hotelId}/reservations/{reservationId}/complete")
    public ReservationResponse completeInHotel(@PathVariable("hotelId") int hotelId,
            @PathVariable("reservationId") int id, HttpServletRequest request) {
        return service.completeInHotel(requireAccount(request, MANAGER_ID), hotelId, id);
    }

    @PostMapping("/manager/reservations/{reservationId}/complete")
    public ReservationResponse complete(@PathVariable("reservationId") int id, HttpServletRequest request) {
        return service.complete(requireAccount(request, MANAGER_ID), id);
    }
}
