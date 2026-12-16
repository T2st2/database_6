package com.hotel.hotel.controller;

import static com.hotel.hotel.controller.AccountController.*;

import jakarta.servlet.http.HttpServletRequest;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class HotelInfoController {
    private static final String HOTEL_COLUMNS = "SELECT hotel_id, hotel_name, region, address FROM hotel";

    private final JdbcTemplate jdbc;
    private final String completedStatus;

    public HotelInfoController(JdbcTemplate jdbc,
                               @Value("${staygrid.reservation.completed-status:이용완료}") String completedStatus) {
        this.jdbc = jdbc;
        this.completedStatus = completedStatus;
    }

    @GetMapping("/hotels")
    public List<HotelInfo> hotels() {
        return jdbc.query(HOTEL_COLUMNS + " ORDER BY hotel_id", this::hotelInfo);
    }

    @GetMapping("/hotels/{hotelId}")
    public HotelInfo hotel(@PathVariable int hotelId) {
        return jdbc.query(HOTEL_COLUMNS + " WHERE hotel_id = ?", this::hotelInfo, hotelId)
            .stream().findFirst().orElseThrow(() -> error(HttpStatus.NOT_FOUND, "호텔을 찾을 수 없습니다."));
    }

    @GetMapping("/manager/hotels")
    public List<HotelInfo> managedHotels(HttpServletRequest request) {
        int managerId = requireAccount(request, MANAGER_ID);
        return jdbc.query(HOTEL_COLUMNS + " WHERE manager_id = ? ORDER BY hotel_id",
            this::hotelInfo, managerId);
    }

    @PutMapping(path = "/manager/hotels/{hotelId}", consumes = "application/json")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void updateHotel(@PathVariable int hotelId, @RequestBody HotelInput input,
                            HttpServletRequest request) {
        int managerId = requireAccount(request, MANAGER_ID);
        String name = required(input.hotelName(), 100, "호텔명");
        String region = required(input.region(), 50, "지역");
        String address = required(input.address(), 200, "주소");
        int updated = jdbc.update("""
            UPDATE hotel SET hotel_name = ?, region = ?, address = ?
            WHERE hotel_id = ? AND manager_id = ?
            """, name, region, address, hotelId, managerId);
        checkManagedWrite(updated);
    }

    @GetMapping("/hotels/{hotelId}/notices")
    public List<Notice> notices(@PathVariable int hotelId) {
        return jdbc.query("""
            SELECT notice_id, title, content, created_at
            FROM notice WHERE hotel_id = ? ORDER BY created_at DESC, notice_id DESC
            """, (rs, row) -> new Notice(rs.getInt(1), rs.getString(2), rs.getString(3),
                rs.getObject(4, LocalDateTime.class)), hotelId);
    }

    @PostMapping(path = "/manager/hotels/{hotelId}/notices", consumes = "application/json")
    @ResponseStatus(HttpStatus.CREATED)
    public void createNotice(@PathVariable int hotelId, @RequestBody NoticeInput input,
                             HttpServletRequest request) {
        int managerId = requireAccount(request, MANAGER_ID);
        int inserted = jdbc.update("""
            INSERT INTO notice (hotel_id, title, content)
            SELECT hotel_id, ?, ? FROM hotel WHERE hotel_id = ? AND manager_id = ?
            """, required(input.title(), 200, "제목"), required(input.content(), 16000, "내용"),
            hotelId, managerId);
        checkManagedWrite(inserted);
    }

    @PutMapping(path = "/manager/hotels/{hotelId}/notices/{noticeId}", consumes = "application/json")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void updateNotice(@PathVariable int hotelId, @PathVariable int noticeId,
                             @RequestBody NoticeInput input, HttpServletRequest request) {
        int managerId = requireAccount(request, MANAGER_ID);
        int updated = jdbc.update("""
            UPDATE notice n JOIN hotel h ON h.hotel_id = n.hotel_id
            SET n.title = ?, n.content = ?
            WHERE n.notice_id = ? AND h.hotel_id = ? AND h.manager_id = ?
            """, required(input.title(), 200, "제목"), required(input.content(), 16000, "내용"),
            noticeId, hotelId, managerId);
        checkManagedWrite(updated);
    }

    @DeleteMapping("/manager/hotels/{hotelId}/notices/{noticeId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteNotice(@PathVariable int hotelId, @PathVariable int noticeId,
                             HttpServletRequest request) {
        int managerId = requireAccount(request, MANAGER_ID);
        int deleted = jdbc.update("""
            DELETE n FROM notice n JOIN hotel h ON h.hotel_id = n.hotel_id
            WHERE n.notice_id = ? AND h.hotel_id = ? AND h.manager_id = ?
            """, noticeId, hotelId, managerId);
        checkManagedWrite(deleted);
    }

    @GetMapping("/hotels/{hotelId}/reviews")
    public List<Review> reviews(@PathVariable int hotelId) {
        return jdbc.query("""
            SELECT v.rating, v.content, v.created_at
            FROM review v JOIN reservation r ON r.reservation_id = v.reservation_id
            WHERE r.hotel_id = ? ORDER BY v.created_at DESC, v.reservation_id DESC
            """, (rs, row) -> new Review(rs.getInt(1), rs.getString(2),
                rs.getObject(3, LocalDateTime.class)), hotelId);
    }

    @PostMapping(path = "/reservations/{reservationId}/review", consumes = "application/json")
    @ResponseStatus(HttpStatus.CREATED)
    public void createReview(@PathVariable int reservationId, @RequestBody ReviewInput input,
                             HttpServletRequest request) {
        int memberId = requireAccount(request, MEMBER_ID);
        if (input.rating() == null || input.rating() < 1 || input.rating() > 5) {
            throw error(HttpStatus.BAD_REQUEST, "별점은 1점부터 5점까지 입력해 주세요.");
        }
        String content = input.content();
        if (content != null) {
            content = content.isBlank() ? null : required(content, 16000, "내용");
        }
        try {
            int inserted = jdbc.update("""
                INSERT INTO review (reservation_id, rating, content)
                SELECT reservation_id, ?, ? FROM reservation
                WHERE reservation_id = ? AND member_id = ? AND status = ?
                """, input.rating(), content,
                reservationId, memberId, completedStatus);
            if (inserted == 0) {
                throw error(HttpStatus.FORBIDDEN, "본인의 이용 완료 예약에만 리뷰를 작성할 수 있습니다.");
            }
        } catch (DuplicateKeyException exception) {
            throw error(HttpStatus.CONFLICT, "이미 이 예약에 작성한 리뷰가 있습니다.");
        }
    }

    private HotelInfo hotelInfo(ResultSet rs, int row) throws SQLException {
        return new HotelInfo(rs.getInt(1), rs.getString(2), rs.getString(3), rs.getString(4));
    }

    private void checkManagedWrite(int affected) {
        if (affected == 0) {
            throw error(HttpStatus.NOT_FOUND, "관리 가능한 호텔 또는 공지사항을 찾을 수 없습니다.");
        }
    }

    public record HotelInfo(int hotelId, String hotelName, String region, String address) {}
    public record HotelInput(String hotelName, String region, String address) {}
    public record Notice(int noticeId, String title, String content, LocalDateTime createdAt) {}
    public record NoticeInput(String title, String content) {}
    public record Review(int rating, String content, LocalDateTime createdAt) {}
    public record ReviewInput(Integer rating, String content) {}
}
