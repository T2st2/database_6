package com.hotel.hotel.repository;

import java.math.BigDecimal;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.web.server.ResponseStatusException;

/** 3번 담당자와의 읽기 전용 연동 지점. 결제 시 예약 행을 먼저 잠근다. */
@Repository
public class ReservationAmountReader {
    private final JdbcTemplate jdbc;

    public ReservationAmountReader(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public BigDecimal read(int reservationId, boolean lock) {
        if (reservationId <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "예약번호를 확인해 주세요.");
        }
        Integer ready = jdbc.queryForObject("""
            SELECT COUNT(*) FROM information_schema.columns
            WHERE table_schema = DATABASE() AND table_name = 'reservation'
              AND column_name = 'total_amount'
            """, Integer.class);
        if (!Integer.valueOf(1).equals(ready)) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                "예약 총금액이 아직 연동되지 않아 결제할 수 없습니다.");
        }
        List<BigDecimal> amounts = jdbc.queryForList(
            "SELECT total_amount FROM reservation WHERE reservation_id = ?" + (lock ? " FOR UPDATE" : ""),
            BigDecimal.class, reservationId);
        if (amounts.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "해당 예약을 찾을 수 없습니다.");
        }
        BigDecimal amount = amounts.get(0);
        if (amount == null || amount.signum() < 0 || amount.stripTrailingZeros().scale() > 0
                || amount.compareTo(new BigDecimal("999999999999")) > 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "예약 총금액을 확인해 주세요.");
        }
        return amount;
    }
}
