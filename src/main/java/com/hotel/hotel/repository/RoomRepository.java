package com.hotel.hotel.repository;

import com.hotel.hotel.entity.RoomType;
import com.hotel.hotel.entity.Room;
import com.hotel.hotel.dto.RoomSearchRequest;
import com.hotel.hotel.dto.RoomSearchResponse;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.BeanPropertyRowMapper;
import org.springframework.stereotype.Repository;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.time.LocalDate;

@Repository
public class RoomRepository {

    private final JdbcTemplate jdbcTemplate;

    public RoomRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    // 1. 전체 객실타입 조회
    public List<RoomType> findAllRoomTypes() {

        String sql = """
            SELECT *
            FROM room_type
            ORDER BY hotel_id, room_type_id
            """;

        return jdbcTemplate.query(
            sql,
            new BeanPropertyRowMapper<>(RoomType.class)
        );
    }

    // 2. 호텔별 객실타입 조회
    public List<RoomType> findRoomTypesByHotelId(int hotelId) {

        String sql = """
            SELECT *
            FROM room_type
            WHERE hotel_id = ?
            ORDER BY base_price
            """;

        return jdbcTemplate.query(
            sql,
            new BeanPropertyRowMapper<>(RoomType.class),
            hotelId
        );
    }

    // 3. 객실타입별 실제 객실 조회
    public List<Room> findRoomsByRoomTypeId(int roomTypeId) {

        String sql = """
            SELECT *
            FROM room
            WHERE room_type_id = ?
            ORDER BY room_number
            """;

        return jdbcTemplate.query(
            sql,
            new BeanPropertyRowMapper<>(Room.class),
            roomTypeId
        );
    }

    // 4. 날짜 및 조건별 예약 가능 객실 검색
    public List<RoomSearchResponse> searchRooms(
            RoomSearchRequest request) {

        StringBuilder sql = new StringBuilder("""
            SELECT
                rt.hotel_id,
                rt.room_type_id,
                rt.type_name,
                rt.area,
                rt.base_capacity,
                rt.max_capacity,
                rt.bed_type,
                rt.base_price,
                rt.description,
                COUNT(r.room_id) AS available_rooms,
                rt.base_price * DATEDIFF(?, ?)
                    AS total_room_price
            FROM room_type rt
            JOIN room r
                ON rt.room_type_id = r.room_type_id
            JOIN (
                SELECT room_id
                FROM room_date
                WHERE stay_date >= ?
                  AND stay_date < ?
                  AND reservation_room_id IS NULL
                GROUP BY room_id
                HAVING COUNT(*) = DATEDIFF(?, ?)
            ) available
                ON r.room_id = available.room_id
            WHERE 1 = 1
            """);

        List<Object> params = new ArrayList<>();

        params.add(request.getCheckOut());
        params.add(request.getCheckIn());

        params.add(request.getCheckIn());
        params.add(request.getCheckOut());

        params.add(request.getCheckOut());
        params.add(request.getCheckIn());

        // 호텔 조건
        if (request.getHotelId() != null) {
            sql.append(" AND rt.hotel_id = ?");
            params.add(request.getHotelId());
        }

        // 객실당 투숙 인원 조건
        if (request.getGuests() != null) {
            sql.append(" AND rt.max_capacity >= ?");
            params.add(request.getGuests());
        }

        // 최소 면적 조건
        if (request.getMinArea() != null) {
            sql.append(" AND rt.area >= ?");
            params.add(request.getMinArea());
        }

        // 침대 구성 조건
        if (request.getBedType() != null
                && !request.getBedType().isBlank()) {

            sql.append(" AND rt.bed_type LIKE ?");
            params.add("%" + request.getBedType() + "%");
        }

        // 최소 가격 조건
        if (request.getMinPrice() != null) {
            sql.append(" AND rt.base_price >= ?");
            params.add(request.getMinPrice());
        }

        // 최대 가격 조건
        if (request.getMaxPrice() != null) {
            sql.append(" AND rt.base_price <= ?");
            params.add(request.getMaxPrice());
        }

        sql.append("\n").append("""
            GROUP BY
                rt.hotel_id,
                rt.room_type_id,
                rt.type_name,
                rt.area,
                rt.base_capacity,
                rt.max_capacity,
                rt.bed_type,
                rt.base_price,
                rt.description
            HAVING COUNT(r.room_id) >= ?
            ORDER BY rt.base_price ASC
            """);

        int roomCount = request.getRoomCount() == null
                ? 1 : request.getRoomCount();

        params.add(roomCount);

        return jdbcTemplate.query(
            sql.toString(),
            new BeanPropertyRowMapper<>(
                RoomSearchResponse.class
            ),
            params.toArray()
        );
    }

        // 5. 객실타입 등록
    public int insertRoomType(RoomType roomType) {

        String sql = """
            INSERT INTO room_type (
                hotel_id,
                type_name,
                area,
                base_capacity,
                max_capacity,
                bed_type,
                base_price,
                description
            )
            VALUES (?, ?, ?, ?, ?, ?, ?, ?)
            """;

        return jdbcTemplate.update(
            sql,
            roomType.getHotelId(),
            roomType.getTypeName(),
            roomType.getArea(),
            roomType.getBaseCapacity(),
            roomType.getMaxCapacity(),
            roomType.getBedType(),
            roomType.getBasePrice(),
            roomType.getDescription()
        );
    }

    // 6. 객실타입 수정
    public int updateRoomType(int roomTypeId, RoomType roomType) {

        String sql = """
            UPDATE room_type
            SET type_name = ?,
                area = ?,
                base_capacity = ?,
                max_capacity = ?,
                bed_type = ?,
                base_price = ?,
                description = ?
            WHERE room_type_id = ?
            """;

        return jdbcTemplate.update(
            sql,
            roomType.getTypeName(),
            roomType.getArea(),
            roomType.getBaseCapacity(),
            roomType.getMaxCapacity(),
            roomType.getBedType(),
            roomType.getBasePrice(),
            roomType.getDescription(),
            roomTypeId
        );
    }

    // 7. 객실타입 삭제
    public int deleteRoomType(int roomTypeId) {

        String sql = """
            DELETE FROM room_type
            WHERE room_type_id = ?
            """;

        return jdbcTemplate.update(sql, roomTypeId);
    }

    // 8. 객실타입번호로 상세 조회
    public java.util.Optional<RoomType> findRoomTypeById(
            int roomTypeId) {

        String sql = """
            SELECT *
            FROM room_type
            WHERE room_type_id = ?
            """;

        List<RoomType> result = jdbcTemplate.query(
            sql,
            new BeanPropertyRowMapper<>(RoomType.class),
            roomTypeId
        );

        return result.stream().findFirst();
    }

    // 9. 해당 객실타입에 속한 객실 수 확인
    public int countRoomsByRoomTypeId(int roomTypeId) {

        String sql = """
            SELECT COUNT(*)
            FROM room
            WHERE room_type_id = ?
            """;

        Integer count = jdbcTemplate.queryForObject(
            sql,
            Integer.class,
            roomTypeId
        );

        return count == null ? 0 : count;
    }

        // 10. 전체 객실 조회
    public List<Room> findAllRooms() {

        String sql = """
            SELECT *
            FROM room
            ORDER BY room_type_id, room_number
            """;

        return jdbcTemplate.query(
            sql,
            new BeanPropertyRowMapper<>(Room.class)
        );
    }

    // 11. 객실번호(ID)로 상세 조회
    public java.util.Optional<Room> findRoomById(int roomId) {

        String sql = """
            SELECT *
            FROM room
            WHERE room_id = ?
            """;

        List<Room> result = jdbcTemplate.query(
            sql,
            new BeanPropertyRowMapper<>(Room.class),
            roomId
        );

        return result.stream().findFirst();
    }

        // 12. 객실 등록 및 생성된 객실 ID 반환
    public int insertRoom(Room room) {

        String sql = """
            INSERT INTO room (
                room_type_id,
                room_number
            )
            VALUES (?, ?)
            """;

        KeyHolder keyHolder = new GeneratedKeyHolder();

        jdbcTemplate.update(connection -> {

            PreparedStatement ps =
                connection.prepareStatement(
                    sql,
                    Statement.RETURN_GENERATED_KEYS
                );

            ps.setInt(1, room.getRoomTypeId());
            ps.setString(2, room.getRoomNumber());

            return ps;

        }, keyHolder);

        Number key = keyHolder.getKey();

        if (key == null) {
            throw new IllegalStateException(
                "생성된 객실 ID를 가져올 수 없습니다."
            );
        }

        return key.intValue();
    }

    // 13. 객실 수정
    public int updateRoom(int roomId, Room room) {

        String sql = """
            UPDATE room
            SET room_number = ?
            WHERE room_id = ?
            """;

        return jdbcTemplate.update(
            sql,
            room.getRoomNumber(),
            roomId
        );
    }

    // 14. 객실 삭제
    public int deleteRoom(int roomId) {

        String sql = """
            DELETE FROM room
            WHERE room_id = ?
            """;

        return jdbcTemplate.update(sql, roomId);
    }

    // 호텔 단위로 호실 쓰기를 직렬화한다. 중복 검사 역시 최신 커밋을 읽어야 한다.
    public void lockHotel(int hotelId) {
        jdbcTemplate.queryForObject("SELECT hotel_id FROM hotel WHERE hotel_id = ? FOR UPDATE",
            Integer.class, hotelId);
    }

    public record DateStatus(LocalDate stayDate, boolean reserved) {}

    public List<DateStatus> dates(int roomId, LocalDate from, LocalDate until) {
        return jdbcTemplate.query("""
            SELECT stay_date, reservation_room_id IS NOT NULL AS reserved
            FROM room_date WHERE room_id = ? AND stay_date >= ? AND stay_date < ?
            ORDER BY stay_date
            """, (rs, index) -> new DateStatus(rs.getObject(1, LocalDate.class), rs.getBoolean(2)),
            roomId, from, until);
    }

    // 15. 같은 호텔 내 객실 호실 중복 확인
    public boolean existsRoomNumber(
            int hotelId, String roomNumber, int excludeRoomId) {

        String sql = """
            SELECT r.room_id
            FROM room r
            JOIN room_type rt
                ON r.room_type_id = rt.room_type_id
            WHERE rt.hotel_id = ?
              AND r.room_number = ?
              AND r.room_id <> ?
            LIMIT 1 FOR UPDATE
            """;
        return !jdbcTemplate.queryForList(sql, Integer.class, hotelId, roomNumber, excludeRoomId).isEmpty();
    }

    // 16. 객실에 연결된 예약 기록 확인
    public boolean existsRoomReservation(int roomId) {

        // 현재 테스트용 reservation_room은 PK만 있다. 통합 후 취소 이력도 보호한다.
        Integer linked = jdbcTemplate.queryForObject("""
            SELECT COUNT(*) FROM information_schema.columns
            WHERE table_schema = DATABASE() AND table_name = 'reservation_room'
              AND column_name = 'room_id'
            """, Integer.class);
        if (Integer.valueOf(1).equals(linked) && !jdbcTemplate.queryForList(
                "SELECT room_id FROM reservation_room WHERE room_id = ? LIMIT 1 FOR UPDATE",
                Integer.class, roomId).isEmpty()) {
            return true;
        }
        String sql = """
            SELECT COUNT(*)
            FROM room_date
            WHERE room_id = ?
              AND reservation_room_id IS NOT NULL
            """;

        Integer count = jdbcTemplate.queryForObject(
            sql,
            Integer.class,
            roomId
        );

        return count != null && count > 0;
    }

    // 17. 객실의 미예약 날짜 데이터 삭제
    public int deleteAvailableRoomDates(int roomId) {

        String sql = """
            DELETE FROM room_date
            WHERE room_id = ?
              AND reservation_room_id IS NULL
            """;

        return jdbcTemplate.update(sql, roomId);
    }

        // 18. 객실날짜 자동 생성
    public int createRoomDates(
            int roomId,
            LocalDate startDate,
            LocalDate endDate) {

        String sql = """
            INSERT INTO room_date (
                stay_date,
                room_id,
                reservation_room_id
            )
            VALUES (?, ?, NULL)
            ON DUPLICATE KEY UPDATE
                room_id = room_date.room_id
            """;

        List<Object[]> batchArgs =
            new java.util.ArrayList<>();

        LocalDate date = startDate;

        while (date.isBefore(endDate)) {

            batchArgs.add(new Object[]{
                java.sql.Date.valueOf(date),
                roomId
            });

            date = date.plusDays(1);
        }

        jdbcTemplate.batchUpdate(sql, batchArgs);

        return batchArgs.size();
    }

        // 19. 특정 객실의 예약 가능 날짜 수 확인
    public int countAvailableRoomDates(
            int roomId,
            LocalDate checkIn,
            LocalDate checkOut) {

        String sql = """
            SELECT COUNT(*)
            FROM room_date
            WHERE room_id = ?
              AND stay_date >= ?
              AND stay_date < ?
              AND reservation_room_id IS NULL
            """;

        Integer count = jdbcTemplate.queryForObject(
            sql,
            Integer.class,
            roomId,
            checkIn,
            checkOut
        );

        return count == null ? 0 : count;
    }

    // 20. 객실날짜 점유 처리
    public int occupyRoomDates(
            int roomId,
            int reservationRoomId,
            LocalDate checkIn,
            LocalDate checkOut) {

        String sql = """
            UPDATE room_date
            SET reservation_room_id = ?
            WHERE room_id = ?
              AND stay_date >= ?
              AND stay_date < ?
              AND reservation_room_id IS NULL
            """;

        return jdbcTemplate.update(
            sql,
            reservationRoomId,
            roomId,
            checkIn,
            checkOut
        );
    }

    // 21. 예약 취소 시 객실날짜 점유 해제
    public int releaseRoomDates(int reservationRoomId) {

        String sql = """
            UPDATE room_date
            SET reservation_room_id = NULL
            WHERE reservation_room_id = ?
            """;

        return jdbcTemplate.update(
            sql,
            reservationRoomId
        );
    }
}