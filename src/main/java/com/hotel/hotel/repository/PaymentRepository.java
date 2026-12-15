package com.hotel.hotel.repository;

import com.hotel.hotel.entity.Payment;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.BeanPropertyRowMapper;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

@Repository
public class PaymentRepository {

    private final JdbcTemplate jdbcTemplate;

    public PaymentRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    // 1. 결제 내역 등록
    public int insertPayment(Payment payment) {

        String sql = """
            INSERT INTO payment (
                reservation_id,
                payment_amount,
                payment_method,
                payment_date,
                status
            )
            VALUES (?, ?, ?, NULL, '결제대기')
            """;

        return jdbcTemplate.update(
            sql,
            payment.getReservationId(),
            payment.getPaymentAmount(),
            payment.getPaymentMethod()
        );
    }

    // 2. 예약번호로 결제 내역 조회
    public Optional<Payment> findByReservationId(
            int reservationId) {

        String sql = """
            SELECT *
            FROM payment
            WHERE reservation_id = ?
            """;

        List<Payment> payments = jdbcTemplate.query(
            sql,
            new BeanPropertyRowMapper<>(Payment.class),
            reservationId
        );

        return payments.stream().findFirst();
    }

    // 3. 전체 결제 내역 조회
    public List<Payment> findAllPayments() {

        String sql = """
            SELECT *
            FROM payment
            ORDER BY payment_date DESC
            """;

        return jdbcTemplate.query(
            sql,
            new BeanPropertyRowMapper<>(Payment.class)
        );
    }

    // 4. 결제 완료 처리
    public int completePayment(int reservationId) {

        String sql = """
            UPDATE payment
            SET status = '결제완료',
                payment_date = NOW()
            WHERE reservation_id = ?
              AND status = '결제대기'
            """;

        return jdbcTemplate.update(sql, reservationId);
    }

    // 5. 결제 실패 처리
    public int failPayment(int reservationId) {

        String sql = """
            UPDATE payment
            SET status = '결제실패',
                payment_date = NULL
            WHERE reservation_id = ?
              AND status = '결제대기'
            """;

        return jdbcTemplate.update(sql, reservationId);
    }

    // 6. 결제 재시도
    public int retryPayment(
            int reservationId,
            BigDecimal paymentAmount,
            String paymentMethod) {

        String sql = """
            UPDATE payment
            SET payment_amount = ?,
                payment_method = ?,
                payment_date = NULL,
                status = '결제대기'
            WHERE reservation_id = ?
              AND status = '결제실패'
            """;

        return jdbcTemplate.update(
            sql,
            paymentAmount,
            paymentMethod,
            reservationId
        );
    }

    // 7. 환불 완료 처리
    public int refundPayment(int reservationId) {

        String sql = """
            UPDATE payment
            SET status = '환불완료'
            WHERE reservation_id = ?
              AND status = '결제완료'
            """;

        return jdbcTemplate.update(sql, reservationId);
    }

    // 8. 결제 내역 존재 여부 확인
    public boolean existsByReservationId(
            int reservationId) {

        String sql = """
            SELECT COUNT(*)
            FROM payment
            WHERE reservation_id = ?
            """;

        Integer count = jdbcTemplate.queryForObject(
            sql,
            Integer.class,
            reservationId
        );

        return count != null && count > 0;
    }
}