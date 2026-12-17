package com.hotel.hotel.controller;

import static com.hotel.hotel.controller.AccountController.*;
import com.hotel.hotel.dto.PaymentRequest;
import com.hotel.hotel.dto.PaymentResponse;
import com.hotel.hotel.service.ReservationService;
import jakarta.servlet.http.HttpServletRequest;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.web.bind.annotation.*;

// 기존 결제 URL을 유지하되 예약 서비스에서 권한 및 상태를 검사한다.
@RestController
@RequestMapping("/api/payments")
public class PaymentController {
    private final ReservationService reservations;
    public PaymentController(ReservationService reservations) { this.reservations = reservations; }

    @PostMapping
    public PaymentResponse processPayment(@RequestBody PaymentRequest input, HttpServletRequest request) {
        return reservations.pay(requireAccount(request, MEMBER_ID), input);
    }

    @GetMapping("/{reservationId}/amount")
    public BigDecimal amount(@PathVariable("reservationId") int id, HttpServletRequest request) {
        return reservations.paymentAmount(requireAccount(request, MEMBER_ID), id);
    }

    @GetMapping("/{reservationId}")
    public PaymentResponse getPayment(@PathVariable("reservationId") int id, HttpServletRequest request) {
        return reservations.payment(requireAccount(request, MEMBER_ID), id);
    }

    @GetMapping
    public List<PaymentResponse> getAllPayments(HttpServletRequest request) {
        return reservations.managedPayments(requireAccount(request, MANAGER_ID));
    }
}
