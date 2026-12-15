package com.hotel.hotel.service;

import com.hotel.hotel.entity.Payment;
import com.hotel.hotel.repository.ReservationAmountReader;
import com.hotel.hotel.dto.PaymentRequest;
import com.hotel.hotel.dto.PaymentResponse;
import com.hotel.hotel.repository.PaymentRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

@Service
public class PaymentService {

    private final PaymentRepository paymentRepository;

    private final ReservationAmountReader amounts;
    private final VirtualPaymentGateway gateway;

    public PaymentService(PaymentRepository paymentRepository, ReservationAmountReader amounts,
                          VirtualPaymentGateway gateway) {
        this.paymentRepository = paymentRepository;
        this.amounts = amounts;
        this.gateway = gateway;
    }

    public BigDecimal getAmount(int reservationId) {
        return amounts.read(reservationId, false);
    }

    // 예약 취소 트랜잭션에서 호출한다. 외부 환불 API는 노출하지 않는다.
    @Transactional
    public void refundPayment(int reservationId) {
        if (reservationId <= 0 || paymentRepository.refundPayment(reservationId) != 1) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "환불 가능한 결제가 없습니다.");
        }
    }

    // 1. 가상 결제 처리
    @Transactional
    public PaymentResponse processPayment(
            PaymentRequest request) {

        validatePaymentRequest(request);

        int reservationId = request.getReservationId();

        BigDecimal amount = amounts.read(reservationId, true);
        if (amount.compareTo(request.getPaymentAmount()) != 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "예약 금액이 변경되었습니다. 다시 조회해 주세요.");
        }

        Optional<Payment> existingPayment =
            paymentRepository.findByReservationId(
                reservationId
            );

        if (existingPayment.isPresent()) {

            Payment payment = existingPayment.get();

            // 이미 결제된 예약
            if ("결제완료".equals(payment.getStatus())) {
                throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "이미 결제가 완료된 예약입니다."
                );
            }

            // 환불된 예약
            if ("환불완료".equals(payment.getStatus())) {
                throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "이미 환불된 예약입니다."
                );
            }

            // 실패한 결제 재시도
            if ("결제실패".equals(payment.getStatus())) {

                int updated = paymentRepository.retryPayment(
                    reservationId,
                    amount,
                    request.getPaymentMethod()
                );

                if (updated != 1) {
                    throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "결제 재시도에 실패했습니다."
                    );
                }

            } else if ("결제대기".equals(payment.getStatus())) {

                if (payment.getPaymentAmount().compareTo(
                        request.getPaymentAmount()) != 0
                        || !payment.getPaymentMethod().equals(
                            request.getPaymentMethod())) {

                    throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "기존 결제 정보와 일치하지 않습니다."
                    );
                }

            } else {
                throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "결제할 수 없는 상태입니다."
                );
            }

        } else {

            // 최초 결제 내역 생성
            Payment payment = new Payment();

            payment.setReservationId(reservationId);
            payment.setPaymentAmount(amount);
            payment.setPaymentMethod(
                request.getPaymentMethod()
            );

            paymentRepository.insertPayment(payment);
        }

        boolean approved = gateway.approve(amount, request.getPaymentMethod());
        int updated = approved ? paymentRepository.completePayment(reservationId)
                               : paymentRepository.failPayment(reservationId);

        if (updated != 1) {
            throw new ResponseStatusException(
                HttpStatus.CONFLICT,
                "결제 처리에 실패했습니다."
            );
        }

        Payment completedPayment =
            paymentRepository.findByReservationId(
                reservationId
            ).orElseThrow(() ->
                new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "결제 내역을 찾을 수 없습니다."
                )
            );

        return convertToResponse(
            completedPayment,
            approved ? "결제가 완료되었습니다." : "승인이 거절되었습니다. 다시 시도해 주세요."
        );
    }

    // 2. 예약번호별 결제 내역 조회
    public PaymentResponse getPayment(int reservationId) {

        if (reservationId <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "예약번호를 확인해 주세요.");
        }
        Payment payment =
            paymentRepository.findByReservationId(
                reservationId
            ).orElseThrow(() ->
                new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "결제 내역이 존재하지 않습니다."
                )
            );

        return convertToResponse(
            payment,
            "결제 내역 조회 성공"
        );
    }

    // 3. 전체 결제 내역 조회
    public List<PaymentResponse> getAllPayments() {

        return paymentRepository.findAllPayments()
            .stream()
            .map(payment ->
                convertToResponse(payment, "조회 성공")
            )
            .toList();
    }

    // 4. 결제 요청 유효성 검사
    private void validatePaymentRequest(
            PaymentRequest request) {

        if (request == null) {
            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "결제 요청 정보가 없습니다."
            );
        }

        if (request.getReservationId() == null
                || request.getReservationId() <= 0) {

            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "올바르지 않은 예약번호입니다."
            );
        }

        if (request.getPaymentAmount() == null
                || request.getPaymentAmount()
                    .compareTo(BigDecimal.ZERO) < 0) {

            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "올바르지 않은 결제금액입니다."
            );
        }

        // 원 단위 금액 및 DB 저장 범위 검사
        if (request.getPaymentAmount()
                .stripTrailingZeros().scale() > 0
                || request.getPaymentAmount().compareTo(
                    new BigDecimal("999999999999")) > 0) {

            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "결제금액의 형식 또는 범위가 올바르지 않습니다."
            );
        }

        if (request.getPaymentMethod() == null
                || request.getPaymentMethod().isBlank()) {

            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "결제수단을 선택해주세요."
            );
        }

        if (!List.of("카드", "간편결제", "계좌이체")
                .contains(request.getPaymentMethod())) {

            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "지원하지 않는 결제수단입니다."
            );
        }
    }

    // 5. Entity를 Response DTO로 변환
    private PaymentResponse convertToResponse(
            Payment payment, String message) {

        PaymentResponse response = new PaymentResponse();

        response.setReservationId(
            payment.getReservationId()
        );

        response.setPaymentAmount(
            payment.getPaymentAmount()
        );

        response.setPaymentMethod(
            payment.getPaymentMethod()
        );

        response.setPaymentDate(
            payment.getPaymentDate()
        );

        response.setStatus(payment.getStatus());
        response.setMessage(message);

        return response;
    }
}