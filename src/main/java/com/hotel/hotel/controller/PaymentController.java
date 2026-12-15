package com.hotel.hotel.controller;

import com.hotel.hotel.dto.PaymentRequest;
import com.hotel.hotel.dto.PaymentResponse;
import com.hotel.hotel.service.PaymentService;

import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/payments")
public class PaymentController {

    private final PaymentService paymentService;

    public PaymentController(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    // 1. 가상 결제 처리
    @PostMapping
    public PaymentResponse processPayment(
            @RequestBody PaymentRequest request) {

        return paymentService.processPayment(request);
    }

    @GetMapping("/{reservationId}/amount")
    public java.math.BigDecimal amount(@PathVariable("reservationId") int id) {
        return paymentService.getAmount(id);
    }

    // 2. 예약번호별 결제 내역 조회
    @GetMapping("/{reservationId}")
    public PaymentResponse getPayment(
            @PathVariable("reservationId") int reservationId) {

        return paymentService.getPayment(reservationId);
    }

    // 3. 전체 결제 내역 조회
    @GetMapping
    public List<PaymentResponse> getAllPayments() {

        return paymentService.getAllPayments();
    }
}