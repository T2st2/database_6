package com.hotel.hotel;

import com.hotel.hotel.dto.PaymentRequest;
import com.hotel.hotel.entity.Payment;
import com.hotel.hotel.repository.PaymentRepository;
import com.hotel.hotel.repository.ReservationAmountReader;
import com.hotel.hotel.service.PaymentService;
import com.hotel.hotel.service.VirtualPaymentGateway;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class PaymentServiceTest {
    private final PaymentRepository repo = mock(PaymentRepository.class);
    private final ReservationAmountReader amounts = mock(ReservationAmountReader.class);
    private final VirtualPaymentGateway gateway = mock(VirtualPaymentGateway.class);
    private final PaymentService service = new PaymentService(repo, amounts, gateway);
    private final BigDecimal total = BigDecimal.valueOf(200000);

    private PaymentRequest request() {
        var request = new PaymentRequest();
        request.setReservationId(1);
        request.setPaymentMethod("카드");
        request.setPaymentAmount(total);
        when(amounts.read(1, true)).thenReturn(total);
        return request;
    }

    private Payment payment(String status) {
        var payment = new Payment();
        payment.setStatus(status);
        payment.setReservationId(1);
        payment.setPaymentAmount(total);
        payment.setPaymentMethod("카드");
        return payment;
    }

    @Test
    void alteredAmountRejectedBeforeWrite() {
        var req = request();
        req.setPaymentAmount(BigDecimal.ONE);
        assertEquals(409, assertThrows(ResponseStatusException.class,
            () -> service.processPayment(req)).getStatusCode().value());
        verifyNoInteractions(repo, gateway);
    }

    @Test
    void declineRetryDuplicateRefund() {
        var req = request();
        var failed = Optional.of(payment("결제실패"));
        var paid = Optional.of(payment("결제완료"));
        when(repo.findByReservationId(1)).thenReturn(Optional.empty()).thenReturn(failed)
            .thenReturn(failed).thenReturn(paid).thenReturn(paid).thenReturn(Optional.of(payment("환불완료")));
        when(gateway.approve(total, "카드")).thenReturn(false, true);
        when(repo.failPayment(1)).thenReturn(1);
        when(repo.retryPayment(1, total, "카드")).thenReturn(1);
        when(repo.completePayment(1)).thenReturn(1);
        when(repo.refundPayment(1)).thenReturn(1, 0);
        assertEquals("결제실패", service.processPayment(req).getStatus());
        assertEquals("결제완료", service.processPayment(req).getStatus());
        assertThrows(ResponseStatusException.class, () -> service.processPayment(req));
        service.refundPayment(1);
        assertThrows(ResponseStatusException.class, () -> service.refundPayment(1));
        assertThrows(ResponseStatusException.class, () -> service.processPayment(req));
        verify(repo).insertPayment(any());
        verify(repo).completePayment(1);
    }
}
