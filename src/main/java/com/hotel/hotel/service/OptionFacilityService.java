package com.hotel.hotel.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * 추가옵션 · 예약추가옵션 · 부대시설 · 부대시설이용 (4번 담당)
 *
 * 예약 총금액(reservation.total_amount)은 객실 금액 + 옵션 금액 + 부대시설 이용 금액이다.
 * 옵션·시설 금액이 바뀌는 모든 경로는 이 클래스의 apply 메서드를 거치며, 같은 트랜잭션에서 총금액을 함께 고친다.
 * 예약 담당 서비스는 예약을 객실 금액으로 먼저 저장한 뒤 applyOptions / applyFacilityUsage를 호출하면 된다.
 */
@Service
public class OptionFacilityService {
    private static final BigDecimal MAX_PRICE = new BigDecimal("9999999999"); // DECIMAL(10,0)
    private static final int MAX_QUANTITY = 99;

    // 테이블 정의서 코드값 (예약 status, 결제 status는 CHAR(1))
    // 예약 : P 예약대기, R 예약확정, I 이용중, F 이용완료, C 예약취소
    // 결제 : P 결제대기, S 결제완료, F 결제실패, R 환불완료
    private static final String PAYMENT_DONE = "S";
    private static final String PAYMENT_REFUNDED = "R";

    private final JdbcTemplate jdbc;
    private final String completedStatus;
    private final String cancelledStatus;

    public OptionFacilityService(JdbcTemplate jdbc,
                                 @Value("${staygrid.reservation.completed-status:F}") String completedStatus,
                                 @Value("${staygrid.reservation.cancelled-status:C}") String cancelledStatus) {
        this.jdbc = jdbc;
        this.completedStatus = completedStatus;
        this.cancelledStatus = cancelledStatus;
    }

    // =====================================================================
    // 1. 추가옵션 (extra_option) - 조회는 공개, 등록·수정·삭제는 호텔 담당 관리자
    // =====================================================================

    public List<ExtraOption> options(int hotelId) {
        return jdbc.query("""
            SELECT option_id, hotel_id, option_name, option_price, description
            FROM extra_option WHERE hotel_id = ? ORDER BY option_id
            """, (rs, row) -> new ExtraOption(rs.getInt(1), rs.getInt(2), rs.getString(3),
                rs.getBigDecimal(4), rs.getString(5)), hotelId);
    }

    @Transactional
    public void createOption(int managerId, int hotelId, OptionInput input) {
        int inserted = jdbc.update("""
            INSERT INTO extra_option (hotel_id, option_name, option_price, description)
            SELECT hotel_id, ?, ?, ? FROM hotel WHERE hotel_id = ? AND manager_id = ?
            """, text(input.optionName(), 100, "옵션명"), price(input.optionPrice(), "옵션가격"),
            optionalText(input.description(), 500, "설명"), hotelId, managerId);
        checkManaged(inserted, "추가옵션");
    }

    @Transactional
    public void updateOption(int managerId, int hotelId, int optionId, OptionInput input) {
        int updated = jdbc.update("""
            UPDATE extra_option o JOIN hotel h ON h.hotel_id = o.hotel_id
            SET o.option_name = ?, o.option_price = ?, o.description = ?
            WHERE o.option_id = ? AND h.hotel_id = ? AND h.manager_id = ?
            """, text(input.optionName(), 100, "옵션명"), price(input.optionPrice(), "옵션가격"),
            optionalText(input.description(), 500, "설명"), optionId, hotelId, managerId);
        checkManaged(updated, "추가옵션");
    }

    @Transactional
    public void deleteOption(int managerId, int hotelId, int optionId) {
        try {
            int deleted = jdbc.update("""
                DELETE o FROM extra_option o JOIN hotel h ON h.hotel_id = o.hotel_id
                WHERE o.option_id = ? AND h.hotel_id = ? AND h.manager_id = ?
                """, optionId, hotelId, managerId);
            checkManaged(deleted, "추가옵션");
        } catch (DataIntegrityViolationException exception) {
            throw error(HttpStatus.CONFLICT, "예약에서 이미 선택된 옵션은 삭제할 수 없습니다. 내용이나 가격을 수정해 주세요.");
        }
    }

    // =====================================================================
    // 2. 부대시설 (facility) - 조회는 공개, 등록·수정·삭제는 호텔 담당 관리자
    // =====================================================================

    public List<Facility> facilities(int hotelId) {
        return jdbc.query("""
            SELECT facility_id, hotel_id, facility_name, usage_fee, operating_hours
            FROM facility WHERE hotel_id = ? ORDER BY facility_id
            """, (rs, row) -> new Facility(rs.getInt(1), rs.getInt(2), rs.getString(3),
                rs.getBigDecimal(4), rs.getString(5)), hotelId);
    }

    @Transactional
    public void createFacility(int managerId, int hotelId, FacilityInput input) {
        int inserted = jdbc.update("""
            INSERT INTO facility (hotel_id, facility_name, usage_fee, operating_hours)
            SELECT hotel_id, ?, ?, ? FROM hotel WHERE hotel_id = ? AND manager_id = ?
            """, text(input.facilityName(), 100, "시설명"), price(input.usageFee(), "이용요금"),
            text(input.operatingHours(), 100, "운영시간"), hotelId, managerId);
        checkManaged(inserted, "부대시설");
    }

    @Transactional
    public void updateFacility(int managerId, int hotelId, int facilityId, FacilityInput input) {
        int updated = jdbc.update("""
            UPDATE facility f JOIN hotel h ON h.hotel_id = f.hotel_id
            SET f.facility_name = ?, f.usage_fee = ?, f.operating_hours = ?
            WHERE f.facility_id = ? AND h.hotel_id = ? AND h.manager_id = ?
            """, text(input.facilityName(), 100, "시설명"), price(input.usageFee(), "이용요금"),
            text(input.operatingHours(), 100, "운영시간"), facilityId, hotelId, managerId);
        checkManaged(updated, "부대시설");
    }

    @Transactional
    public void deleteFacility(int managerId, int hotelId, int facilityId) {
        try {
            int deleted = jdbc.update("""
                DELETE f FROM facility f JOIN hotel h ON h.hotel_id = f.hotel_id
                WHERE f.facility_id = ? AND h.hotel_id = ? AND h.manager_id = ?
                """, facilityId, hotelId, managerId);
            checkManaged(deleted, "부대시설");
        } catch (DataIntegrityViolationException exception) {
            throw error(HttpStatus.CONFLICT, "이용 내역이 있는 부대시설은 삭제할 수 없습니다. 내용이나 요금을 수정해 주세요.");
        }
    }

    // =====================================================================
    // 3. 예약추가옵션 (reservation_extra_option)
    // =====================================================================

    /** 예약 상세 화면용: 예약에 선택된 옵션 목록 */
    public List<ReservedOption> reservationOptions(int reservationId) {
        return jdbc.query("""
            SELECT ro.reservation_option_id, ro.option_id, o.option_name,
                   ro.quantity, ro.unit_price, ro.option_amount, r.status
            FROM reservation_extra_option ro JOIN reservation r ON r.reservation_id = ro.reservation_id JOIN extra_option o ON o.option_id = ro.option_id
            WHERE ro.reservation_id = ? ORDER BY ro.reservation_option_id
            """, (rs, row) -> new ReservedOption(rs.getInt(1), rs.getInt(2), rs.getString(3),
                rs.getInt(4), rs.getBigDecimal(5), rs.getBigDecimal(6)), reservationId);
    }

    /**
     * 예약의 옵션 선택을 통째로 바꾸고 예약 총금액을 같이 고친다. 빈 목록이면 옵션을 모두 취소한다.
     * 적용단가는 지금의 옵션가격을 복사하고, 옵션금액 = 수량 × 적용단가로 저장한다.
     * 예약 담당 서비스가 예약 생성 트랜잭션 안에서 호출해도 되고(권한·상태 확인은 호출한 쪽 책임),
     * 회원 API에서는 changeOptionsByMember를 거쳐 호출된다.
     * @return 바뀐 뒤의 옵션 금액 합계
     */
    @Transactional
    public BigDecimal applyOptions(int reservationId, List<OptionChoice> choices) {
        lockReservation(reservationId);
        List<OptionChoice> list = choices == null ? List.of() : choices;
        if (list.size() > 100) throw error(HttpStatus.BAD_REQUEST, "옵션은 100개 항목 이하여야 합니다.");
        Set<Integer> seen = new HashSet<>();
        for (OptionChoice choice : list) {
            if (choice == null || choice.optionId() == null || !seen.add(choice.optionId())) {
                throw error(HttpStatus.BAD_REQUEST, "옵션번호를 확인해 주세요. 같은 옵션은 한 번만 선택합니다.");
            }
            quantity(choice.quantity());
        }

        BigDecimal before = optionSum(reservationId);
        jdbc.update("DELETE FROM reservation_extra_option WHERE reservation_id = ?", reservationId);
        for (OptionChoice choice : list) {
            // 예약한 호텔의 옵션일 때만 저장된다.
            int inserted = jdbc.update("""
                INSERT INTO reservation_extra_option
                    (reservation_id, option_id, quantity, unit_price, option_amount)
                SELECT r.reservation_id, o.option_id, ?, o.option_price, o.option_price * ?
                FROM reservation r JOIN extra_option o ON o.hotel_id = r.hotel_id
                WHERE r.reservation_id = ? AND o.option_id = ?
                """, choice.quantity(), choice.quantity(), reservationId, choice.optionId());
            if (inserted == 0) {
                throw error(HttpStatus.BAD_REQUEST, "예약한 호텔에서 제공하는 옵션만 선택할 수 있습니다.");
            }
        }
        BigDecimal after = optionSum(reservationId);
        changeTotal(reservationId, after.subtract(before));
        return after;
    }

    @Transactional
    public List<ReservedOption> changeOptionsByMember(int memberId, int reservationId, List<OptionChoice> choices) {
        lockEditableReservation(memberId, reservationId);
        applyOptions(reservationId, choices);
        return reservationOptions(reservationId);
    }

    public List<ReservedOption> optionsOfMember(int memberId, int reservationId) {
        requireOwner(memberId, reservationId);
        return reservationOptions(reservationId);
    }

    // =====================================================================
    // 4. 부대시설이용 (facility_usage)
    // =====================================================================

    public List<FacilityUsage> facilityUsages(int reservationId) {
        return jdbc.query("""
            SELECT u.usage_id, u.facility_id, f.facility_name, u.usage_datetime,
                   u.quantity, u.unit_price, u.usage_amount
            FROM facility_usage u JOIN facility f ON f.facility_id = u.facility_id
            WHERE u.reservation_id = ? ORDER BY u.usage_datetime, u.usage_id
            """, (rs, row) -> new FacilityUsage(rs.getInt(1), rs.getInt(2), rs.getString(3),
                rs.getObject(4, LocalDateTime.class), rs.getInt(5), rs.getBigDecimal(6),
                rs.getBigDecimal(7)), reservationId);
    }

    /**
     * 부대시설 이용 1건을 등록하고 예약 총금액에 더한다.
     * 이용일시는 체크인일 ~ 체크아웃일 사이여야 하고, 예약한 호텔의 시설만 등록된다.
     * @return 새 이용번호
     */
    @Transactional
    public int applyFacilityUsage(int reservationId, FacilityUsageInput input) {
        lockReservation(reservationId);
        if (input == null || input.facilityId() == null || input.usageDatetime() == null) {
            throw error(HttpStatus.BAD_REQUEST, "시설번호와 이용일시를 입력해 주세요.");
        }
        int quantity = quantity(input.quantity());
        LocalDate day = input.usageDatetime().toLocalDate();

        int inserted = jdbc.update("""
            INSERT INTO facility_usage
                (reservation_id, facility_id, usage_datetime, quantity, unit_price, usage_amount)
            SELECT r.reservation_id, f.facility_id, ?, ?, f.usage_fee, f.usage_fee * ?
            FROM reservation r JOIN facility f ON f.hotel_id = r.hotel_id
            WHERE r.reservation_id = ? AND f.facility_id = ?
              AND ? BETWEEN r.check_in_date AND r.check_out_date
            """, input.usageDatetime(), quantity, quantity, reservationId, input.facilityId(), day);
        if (inserted == 0) {
            throw error(HttpStatus.BAD_REQUEST,
                "예약한 호텔의 시설을 숙박 기간(체크인일 ~ 체크아웃일) 안에서만 이용할 수 있습니다.");
        }
        int usageId = jdbc.queryForObject("SELECT LAST_INSERT_ID()", Integer.class);
        BigDecimal amount = jdbc.queryForObject(
            "SELECT usage_amount FROM facility_usage WHERE usage_id = ?", BigDecimal.class, usageId);
        changeTotal(reservationId, amount);
        return usageId;
    }

    /** 부대시설 이용 1건을 취소하고 예약 총금액에서 뺀다. */
    @Transactional
    public void removeFacilityUsage(int reservationId, int usageId) {
        lockReservation(reservationId);
        List<BigDecimal> amounts = jdbc.queryForList("""
            SELECT usage_amount FROM facility_usage WHERE usage_id = ? AND reservation_id = ?
            """, BigDecimal.class, usageId, reservationId);
        if (amounts.isEmpty()) {
            throw error(HttpStatus.NOT_FOUND, "해당 예약의 부대시설 이용 내역을 찾을 수 없습니다.");
        }
        jdbc.update("DELETE FROM facility_usage WHERE usage_id = ?", usageId);
        changeTotal(reservationId, amounts.get(0).negate());
    }

    @Transactional
    public List<FacilityUsage> addFacilityUsageByMember(int memberId, int reservationId, FacilityUsageInput input) {
        lockEditableReservation(memberId, reservationId);
        applyFacilityUsage(reservationId, input);
        return facilityUsages(reservationId);
    }

    @Transactional
    public void removeFacilityUsageByMember(int memberId, int reservationId, int usageId) {
        lockEditableReservation(memberId, reservationId);
        removeFacilityUsage(reservationId, usageId);
    }

    public List<FacilityUsage> usagesOfMember(int memberId, int reservationId) {
        requireOwner(memberId, reservationId);
        return facilityUsages(reservationId);
    }

    // =====================================================================
    // 5. 관리자 조회 - 담당 호텔의 예약별 옵션 · 시설 이용 현황
    // =====================================================================

    public List<HotelReservedOption> hotelReservedOptions(int managerId, int hotelId) {
        requireManagedHotel(managerId, hotelId);
        return jdbc.query("""
            SELECT ro.reservation_id, o.option_name, ro.quantity, ro.unit_price, ro.option_amount, r.status
            FROM reservation_extra_option ro JOIN reservation r ON r.reservation_id = ro.reservation_id
            JOIN extra_option o ON o.option_id = ro.option_id
            WHERE o.hotel_id = ? ORDER BY ro.reservation_id, ro.reservation_option_id
            """, (rs, row) -> new HotelReservedOption(rs.getInt(1), rs.getString(2), rs.getInt(3),
                rs.getBigDecimal(4), rs.getBigDecimal(5), rs.getString(6)), hotelId);
    }

    public List<HotelFacilityUsage> hotelFacilityUsages(int managerId, int hotelId) {
        requireManagedHotel(managerId, hotelId);
        return jdbc.query("""
            SELECT u.usage_id, u.reservation_id, f.facility_name, u.usage_datetime,
                   u.quantity, u.unit_price, u.usage_amount, r.status
            FROM facility_usage u JOIN facility f ON f.facility_id = u.facility_id
            JOIN reservation r ON r.reservation_id = u.reservation_id
            WHERE f.hotel_id = ? ORDER BY u.usage_datetime, u.usage_id
            """, (rs, row) -> new HotelFacilityUsage(rs.getInt(1), rs.getInt(2), rs.getString(3),
                rs.getObject(4, LocalDateTime.class), rs.getInt(5), rs.getBigDecimal(6),
                rs.getBigDecimal(7), rs.getString(8)), hotelId);
    }

    // =====================================================================
    // 내부 확인 메서드
    // =====================================================================

    private void lockReservation(int reservationId) {
        List<Integer> found = jdbc.queryForList(
            "SELECT reservation_id FROM reservation WHERE reservation_id = ? FOR UPDATE",
            Integer.class, reservationId);
        if (found.isEmpty()) {
            throw error(HttpStatus.NOT_FOUND, "해당 예약을 찾을 수 없습니다.");
        }
    }

    /** 본인 예약인지, 예약취소(C)·이용완료(F)·결제완료(S)·환불완료(R) 전인지 확인한다. 결제 후에는 금액이 바뀌면 안 되기 때문이다. */
    private void lockEditableReservation(int memberId, int reservationId) {
        List<String> statuses = jdbc.queryForList("""
            SELECT status FROM reservation WHERE reservation_id = ? AND member_id = ? FOR UPDATE
            """, String.class, reservationId, memberId);
        if (statuses.isEmpty()) {
            throw error(HttpStatus.NOT_FOUND, "본인의 예약을 찾을 수 없습니다.");
        }
        String status = statuses.get(0);
        if (cancelledStatus.equals(status) || completedStatus.equals(status)) {
            throw error(HttpStatus.CONFLICT, "취소되었거나 이용이 끝난 예약은 옵션·부대시설을 바꿀 수 없습니다.");
        }
        if (!"P".equals(status)) {
            throw error(HttpStatus.CONFLICT, "결제대기 예약만 옵션·부대시설을 바꿀 수 있습니다.");
        }
        Integer paid = jdbc.queryForObject("""
            SELECT COUNT(*) FROM payment WHERE reservation_id = ? AND status IN (?, ?, ?)
            """, Integer.class, reservationId, PAYMENT_DONE, PAYMENT_REFUNDED, "P");
        if (paid != null && paid > 0) {
            throw error(HttpStatus.CONFLICT, "결제가 진행 중이거나 끝난 예약은 옵션·부대시설을 바꿀 수 없습니다.");
        }
    }

    private void requireOwner(int memberId, int reservationId) {
        Integer count = jdbc.queryForObject(
            "SELECT COUNT(*) FROM reservation WHERE reservation_id = ? AND member_id = ?",
            Integer.class, reservationId, memberId);
        if (count == null || count == 0) {
            throw error(HttpStatus.NOT_FOUND, "본인의 예약을 찾을 수 없습니다.");
        }
    }

    private void requireManagedHotel(int managerId, int hotelId) {
        Integer count = jdbc.queryForObject(
            "SELECT COUNT(*) FROM hotel WHERE hotel_id = ? AND manager_id = ?",
            Integer.class, hotelId, managerId);
        if (count == null || count == 0) {
            throw error(HttpStatus.NOT_FOUND, "관리 가능한 호텔을 찾을 수 없습니다.");
        }
    }

    private BigDecimal optionSum(int reservationId) {
        return jdbc.queryForObject("""
            SELECT COALESCE(SUM(option_amount), 0) FROM reservation_extra_option WHERE reservation_id = ?
            """, BigDecimal.class, reservationId);
    }

    private void changeTotal(int reservationId, BigDecimal difference) {
        if (difference.signum() != 0) {
            int updated = jdbc.update("""
                UPDATE reservation SET total_amount = total_amount + ? WHERE reservation_id = ?
                AND total_amount + ? BETWEEN 0 AND 999999999999
                """, difference, reservationId, difference);
            if (updated != 1) throw error(HttpStatus.BAD_REQUEST, "예약 총금액이 저장 범위를 초과했습니다.");
        }
    }

    private static void checkManaged(int affected, String label) {
        if (affected == 0) {
            throw error(HttpStatus.NOT_FOUND, "관리 가능한 호텔 또는 " + label + "을(를) 찾을 수 없습니다.");
        }
    }

    private static String text(String value, int limit, String label) {
        if (value == null || value.isBlank() || value.strip().length() > limit) {
            throw error(HttpStatus.BAD_REQUEST, label + " 입력값을 확인해 주세요.");
        }
        return value.strip();
    }

    private static String optionalText(String value, int limit, String label) {
        return value == null || value.isBlank() ? null : text(value, limit, label);
    }

    /** 0원 이상, 소수점 없는 금액만 허용한다 (DECIMAL(10,0)). 0원은 무료. */
    private static BigDecimal price(BigDecimal value, String label) {
        if (value == null || value.signum() < 0 || value.stripTrailingZeros().scale() > 0
                || value.compareTo(MAX_PRICE) > 0) {
            throw error(HttpStatus.BAD_REQUEST, label + "은(는) 0원 이상의 정수로 입력해 주세요.");
        }
        return value;
    }

    private static int quantity(Integer value) {
        if (value == null || value < 1 || value > MAX_QUANTITY) {
            throw error(HttpStatus.BAD_REQUEST, "수량은 1개부터 " + MAX_QUANTITY + "개까지 입력해 주세요.");
        }
        return value;
    }

    private static ResponseStatusException error(HttpStatus status, String message) {
        return new ResponseStatusException(status, message);
    }

    // 요청 · 응답 형식
    public record ExtraOption(int optionId, int hotelId, String optionName, BigDecimal optionPrice, String description) {}
    public record OptionInput(String optionName, BigDecimal optionPrice, String description) {}
    public record Facility(int facilityId, int hotelId, String facilityName, BigDecimal usageFee, String operatingHours) {}
    public record FacilityInput(String facilityName, BigDecimal usageFee, String operatingHours) {}
    public record OptionChoice(Integer optionId, Integer quantity) {}
    public record ReservedOption(int reservationOptionId, int optionId, String optionName,
                                 int quantity, BigDecimal unitPrice, BigDecimal optionAmount) {}
    public record FacilityUsageInput(Integer facilityId, LocalDateTime usageDatetime, Integer quantity) {}
    public record FacilityUsage(int usageId, int facilityId, String facilityName, LocalDateTime usageDatetime,
                                int quantity, BigDecimal unitPrice, BigDecimal usageAmount) {}
    public record HotelReservedOption(int reservationId, String optionName, int quantity,
                                      BigDecimal unitPrice, BigDecimal optionAmount, String reservationStatus) {}
    public record HotelFacilityUsage(int usageId, int reservationId, String facilityName, LocalDateTime usageDatetime,
                                     int quantity, BigDecimal unitPrice, BigDecimal usageAmount, String reservationStatus) {}
}
