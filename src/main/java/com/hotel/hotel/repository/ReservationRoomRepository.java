package com.hotel.hotel.repository;

import com.hotel.hotel.entity.ReservationRoom;
import java.math.BigDecimal;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Repository;

@Repository
public class ReservationRoomRepository {
    private final JdbcTemplate jdbc;
    public ReservationRoomRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }
    public record RoomRate(int hotelId, int maxCapacity, BigDecimal basePrice) {}

    // 요금과 수용 인원은 DB에서 읽고 예약 중 변경되지 않도록 잠근다.
    public Optional<RoomRate> lockRoomRate(int typeId) {
        return jdbc.query("""
            SELECT hotel_id, max_capacity, base_price FROM room_type WHERE room_type_id = ? FOR SHARE
            """, (rs, row) -> new RoomRate(rs.getInt(1), rs.getInt(2), rs.getBigDecimal(3)), typeId)
            .stream().findFirst();
    }

    public int insert(int reservationId, int roomId, int guests, BigDecimal unitPrice, BigDecimal amount) {
        var keys = new GeneratedKeyHolder();
        jdbc.update(connection -> {
            PreparedStatement ps = connection.prepareStatement("""
                INSERT INTO reservation_room (reservation_id, room_id, guest_count, unit_price, room_amount)
                VALUES (?, ?, ?, ?, ?)
                """, Statement.RETURN_GENERATED_KEYS);
            ps.setInt(1, reservationId);
            ps.setInt(2, roomId);
            ps.setInt(3, guests);
            ps.setBigDecimal(4, unitPrice);
            ps.setBigDecimal(5, amount);
            return ps;
        }, keys);
        return java.util.Objects.requireNonNull(keys.getKey()).intValue();
    }

    public List<ReservationRoom> findByReservation(int reservationId) {
        return jdbc.query("SELECT * FROM reservation_room WHERE reservation_id = ? ORDER BY room_id",
            (rs, row) -> new ReservationRoom(rs.getInt("reservation_room_id"), rs.getInt("reservation_id"),
                rs.getInt("room_id"), rs.getInt("guest_count"), rs.getBigDecimal("unit_price"),
                rs.getBigDecimal("room_amount")), reservationId);
    }
}
