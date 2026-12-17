package com.hotel.hotel.repository;

import com.hotel.hotel.entity.Reservation;
import com.hotel.hotel.dto.ManagedReservationRow;
import com.hotel.hotel.dto.ManagedReservationSummary;
import java.util.ArrayList;
import java.math.BigDecimal;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Repository;

@Repository
public class ReservationRepository {
    private final JdbcTemplate jdbc;
    private static final RowMapper<Reservation> MAPPER = (rs, row) -> new Reservation(
        rs.getInt("reservation_id"), rs.getInt("member_id"), rs.getInt("hotel_id"),
        rs.getObject("check_in_date", LocalDate.class), rs.getObject("check_out_date", LocalDate.class),
        rs.getBigDecimal("total_amount"), rs.getString("status"),
        rs.getObject("cancel_date", LocalDateTime.class), rs.getBigDecimal("refund_amount"), rs.getString("cancel_reason"));

    public ReservationRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    // 같은 호텔의 예약 생성 및 기존 호실 관리 작업을 직렬화한다.
    public boolean lockHotel(int hotelId) {
        return !jdbc.queryForList("SELECT hotel_id FROM hotel WHERE hotel_id = ? FOR UPDATE",
            Integer.class, hotelId).isEmpty();
    }

    public int insert(int memberId, int hotelId, LocalDate checkIn, LocalDate checkOut, BigDecimal total) {
        var keys = new GeneratedKeyHolder();
        jdbc.update(connection -> {
            PreparedStatement ps = connection.prepareStatement("""
                INSERT INTO reservation (member_id, hotel_id, check_in_date, check_out_date, total_amount, status)
                VALUES (?, ?, ?, ?, ?, 'P')
                """, Statement.RETURN_GENERATED_KEYS);
            ps.setInt(1, memberId);
            ps.setInt(2, hotelId);
            ps.setObject(3, checkIn);
            ps.setObject(4, checkOut);
            ps.setBigDecimal(5, total);
            return ps;
        }, keys);
        return java.util.Objects.requireNonNull(keys.getKey()).intValue();
    }

    public Optional<Reservation> findOwned(int id, int memberId, boolean lock) {
        return jdbc.query("SELECT * FROM reservation WHERE reservation_id = ? AND member_id = ?"
            + (lock ? " FOR UPDATE" : ""), MAPPER, id, memberId).stream().findFirst();
    }

    public List<Reservation> findByMember(int memberId) {
        return jdbc.query("SELECT * FROM reservation WHERE member_id = ? ORDER BY reservation_id DESC",
            MAPPER, memberId);
    }

    public boolean managesHotel(int managerId, int hotelId) {
        return !jdbc.queryForList("SELECT hotel_id FROM hotel WHERE hotel_id = ? AND manager_id = ?",
            Integer.class, hotelId, managerId).isEmpty();
    }

    // 모든 조회는 세션 관리자와 선택 호텔을 함께 조건으로 사용한다.
    public List<ManagedReservationRow> findManagedReservations(int managerId, int hotelId,
            String status, String keyword, int limit, int offset, LocalDate today) {
        var sql = new StringBuilder("""
            SELECT r.reservation_id, r.member_id, m.name, r.check_in_date, r.check_out_date,
                   r.total_amount, r.status,
                   (SELECT COUNT(*) FROM reservation_room rr WHERE rr.reservation_id = r.reservation_id) AS room_count,
                   (r.status IN ('R', 'I') AND r.check_out_date <= ?) AS can_complete
            FROM reservation r JOIN hotel h ON h.hotel_id = r.hotel_id
            JOIN member m ON m.member_id = r.member_id
            WHERE h.manager_id = ? AND h.hotel_id = ?
            """);
        var args = new ArrayList<Object>();
        args.add(today); args.add(managerId); args.add(hotelId);
        if (!status.isEmpty()) { sql.append(" AND r.status = ?"); args.add(status); }
        if (!keyword.isEmpty()) {
            // LOCATE는 %와 _도 일반 문자로 검색한다. SQL 파라미터로 전달한다.
            sql.append(" AND (CAST(r.reservation_id AS CHAR) = ? OR LOCATE(?, m.name) > 0)");
            args.add(keyword); args.add(keyword);
        }
        sql.append(" ORDER BY r.reservation_id DESC LIMIT ? OFFSET ?");
        args.add(limit); args.add(offset);
        return jdbc.query(sql.toString(), (rs, row) -> new ManagedReservationRow(
            rs.getInt("reservation_id"), rs.getInt("member_id"), rs.getString("name"),
            rs.getObject("check_in_date", LocalDate.class), rs.getObject("check_out_date", LocalDate.class),
            rs.getBigDecimal("total_amount"), rs.getString("status"), rs.getInt("room_count"),
            rs.getBoolean("can_complete")), args.toArray());
    }

    public Optional<Reservation> findManagedInHotel(int id, int managerId, int hotelId, boolean lock) {
        return jdbc.query("""
            SELECT r.* FROM reservation r JOIN hotel h ON r.hotel_id = h.hotel_id
            WHERE r.reservation_id = ? AND h.manager_id = ? AND h.hotel_id = ?
            """ + (lock ? " FOR UPDATE" : ""), MAPPER, id, managerId, hotelId).stream().findFirst();
    }

    public ManagedReservationSummary managedSummary(int managerId, int hotelId, LocalDate today) {
        // payment의 PK는 reservation_id이므로 JOIN으로 예약 건수가 중복되지 않는다.
        return jdbc.queryForObject("""
            SELECT COUNT(*) AS total_count,
              COUNT(CASE WHEN r.status = 'P' THEN 1 END) AS pending_count,
              COUNT(CASE WHEN r.status = 'R' THEN 1 END) AS confirmed_count,
              COUNT(CASE WHEN r.status = 'I' THEN 1 END) AS in_progress_count,
              COUNT(CASE WHEN r.status = 'F' THEN 1 END) AS completed_count,
              COUNT(CASE WHEN r.status = 'C' THEN 1 END) AS cancelled_count,
              COUNT(CASE WHEN r.status IN ('R', 'I', 'F') AND r.check_in_date = ? THEN 1 END) AS checkins,
              COALESCE(SUM(CASE WHEN p.status IN ('S', 'R') THEN p.payment_amount ELSE 0 END), 0) AS gross_paid,
              COALESCE(SUM(CASE WHEN p.status = 'R' THEN COALESCE(r.refund_amount, 0) ELSE 0 END), 0) AS refunds,
              (SELECT COUNT(*) FROM room rm JOIN room_type rt ON rm.room_type_id = rt.room_type_id
               JOIN hotel hh ON rt.hotel_id = hh.hotel_id WHERE hh.hotel_id = ? AND hh.manager_id = ?) AS total_rooms,
              (SELECT COUNT(*) FROM room_date rd JOIN room rm ON rd.room_id = rm.room_id
               JOIN room_type rt ON rm.room_type_id = rt.room_type_id JOIN hotel hh ON rt.hotel_id = hh.hotel_id
               WHERE hh.hotel_id = ? AND hh.manager_id = ? AND rd.stay_date = ?
                 AND rd.reservation_room_id IS NOT NULL) AS occupied_rooms
            FROM reservation r JOIN hotel h ON r.hotel_id = h.hotel_id
            LEFT JOIN payment p ON p.reservation_id = r.reservation_id
            WHERE h.manager_id = ? AND h.hotel_id = ?
            """, (rs, row) -> {
                BigDecimal gross = rs.getBigDecimal("gross_paid"), refunds = rs.getBigDecimal("refunds");
                return new ManagedReservationSummary(today, rs.getLong("total_count"), rs.getLong("pending_count"),
                    rs.getLong("confirmed_count"), rs.getLong("in_progress_count"), rs.getLong("completed_count"), rs.getLong("cancelled_count"),
                    rs.getLong("checkins"), gross, refunds, gross.subtract(refunds),
                    rs.getLong("total_rooms"), rs.getLong("occupied_rooms"));
            }, today, hotelId, managerId, hotelId, managerId, today, managerId, hotelId);
    }

    public Optional<Reservation> findManaged(int id, int managerId) {
        return jdbc.query("""
            SELECT r.* FROM reservation r JOIN hotel h ON r.hotel_id = h.hotel_id
            WHERE r.reservation_id = ? AND h.manager_id = ? FOR UPDATE
            """, MAPPER, id, managerId).stream().findFirst();
    }

    public List<Integer> findManagedPaymentIds(int managerId) {
        return jdbc.queryForList("""
            SELECT p.reservation_id FROM payment p JOIN reservation r ON p.reservation_id = r.reservation_id
            JOIN hotel h ON r.hotel_id = h.hotel_id WHERE h.manager_id = ?
            ORDER BY p.payment_date DESC, p.reservation_id DESC
            """, Integer.class, managerId);
    }

    public int changeStatus(int id, String before, String after) {
        return jdbc.update("UPDATE reservation SET status = ? WHERE reservation_id = ? AND status = ?", after, id, before);
    }

    public int cancel(int id, String before, BigDecimal refund, String reason) {
        return jdbc.update("""
            UPDATE reservation SET status = 'C', cancel_date = ?, refund_amount = ?, cancel_reason = ?
            WHERE reservation_id = ? AND status = ?
            """, LocalDateTime.now(java.time.ZoneId.of("Asia/Seoul")), refund, reason, id, before);
    }
}
