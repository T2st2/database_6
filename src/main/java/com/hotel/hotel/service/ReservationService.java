package com.hotel.hotel.service;

import com.hotel.hotel.dto.ManagedReservationPage;
import com.hotel.hotel.dto.ManagedReservationSummary;
import com.hotel.hotel.dto.PaymentRequest;
import com.hotel.hotel.dto.PaymentResponse;
import com.hotel.hotel.dto.ReservationRequest;
import com.hotel.hotel.dto.ReservationResponse;
import com.hotel.hotel.entity.Reservation;
import com.hotel.hotel.entity.Room;
import com.hotel.hotel.repository.ReservationRepository;
import com.hotel.hotel.repository.ReservationRoomRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ReservationService {
    public static final String PENDING = "P";
    public static final String CONFIRMED = "R";
    public static final String CANCELLED = "C";
    public static final String COMPLETED = "F";
    public static final String IN_PROGRESS = "I";
    private static final BigDecimal MAX_TOTAL = new BigDecimal("999999999999");
    private final ReservationRepository reservations;
    private final ReservationRoomRepository reservationRooms;
    private final RoomService rooms;
    private final PaymentService payments;
    private final OptionFacilityService optionFacilityService;

    public ReservationService(ReservationRepository reservations, ReservationRoomRepository reservationRooms,
                              RoomService rooms, PaymentService payments, OptionFacilityService optionFacilityService) {
        this.reservations = reservations;
        this.reservationRooms = reservationRooms;
        this.rooms = rooms;
        this.payments = payments;
        this.optionFacilityService = optionFacilityService;
    }

    private record Allocation(int roomId, int guests, BigDecimal price, BigDecimal amount) {}

    // 예약과 예약객실 저장, 날짜 점유는 하나의 트랜잭션에서 수행한다.
    @Transactional
    public ReservationResponse create(int memberId, ReservationRequest request) {
        validate(request);
        if (!reservations.lockHotel(request.hotelId())) throw notFound("호텔을 찾을 수 없습니다.");
        long nights = ChronoUnit.DAYS.between(request.checkIn(), request.checkOut());
        List<Allocation> allocated = new ArrayList<>();
        BigDecimal total = BigDecimal.ZERO;
        for (var selection : request.rooms().stream()
                .sorted(Comparator.comparingInt(ReservationRequest.RoomSelection::roomTypeId)).toList()) {
            var rate = reservationRooms.lockRoomRate(selection.roomTypeId())
                .orElseThrow(() -> notFound("객실타입을 찾을 수 없습니다."));
            if (rate.hotelId() != request.hotelId()) throw bad("해당 호텔의 객실타입이 아닙니다.");
            if (selection.guests() > rate.maxCapacity()) throw bad("객실 최대 수용 인원을 초과했습니다.");
            BigDecimal price = rate.basePrice();
            if (price == null || price.signum() < 0) throw conflict("객실 요금을 확인해 주세요.");
            BigDecimal amount = price.multiply(BigDecimal.valueOf(nights));
            var available = rooms.getRoomsByRoomTypeId(selection.roomTypeId()).stream()
                .sorted(Comparator.comparingInt(Room::getRoomId))
                .filter(room -> rooms.isRoomAvailable(room.getRoomId(), request.checkIn(), request.checkOut()))
                .limit(selection.quantity()).toList();
            if (available.size() != selection.quantity()) throw conflict("예약 가능한 객실 수가 부족합니다.");
            for (Room room : available) {
                allocated.add(new Allocation(room.getRoomId(), selection.guests(), price, amount));
                total = total.add(amount);
            }
        }
        if (total.compareTo(MAX_TOTAL) > 0) throw bad("예약 금액이 저장 범위를 초과했습니다.");
        int id = reservations.insert(memberId, request.hotelId(), request.checkIn(), request.checkOut(), total);
        Map<Integer, Integer> occupancy = new TreeMap<>();
        for (Allocation a : allocated.stream().sorted(Comparator.comparingInt(Allocation::roomId)).toList()) {
            int reservationRoomId = reservationRooms.insert(id, a.roomId(), a.guests(), a.price(), a.amount());
            occupancy.put(a.roomId(), reservationRoomId);
        }
        if (occupancy.size() != allocated.size()) throw conflict("객실 배정 정보가 중복되었습니다.");
        // 기존 객실 서비스에서 날짜별 UPDATE 건수를 검증한다. 실패 시 전체 롤백.
        rooms.occupyRooms(occupancy, request.checkIn(), request.checkOut());
        // 4번 담당 서비스가 DB 단가로 계산하고 total_amount를 갱신한다.
        // 예외를 그대로 전달해 객실·날짜·옵션·시설 저장을 모두 롤백한다.
        if (request.options() != null && !request.options().isEmpty())
            optionFacilityService.applyOptions(id, request.options());
        if (request.facilityUsages() != null)
            for (var usage : request.facilityUsages()) optionFacilityService.applyFacilityUsage(id, usage);
        return response(owned(id, memberId, false));
    }

    @Transactional(readOnly = true)
    public List<ReservationResponse> list(int memberId) {
        return reservations.findByMember(memberId).stream().map(this::response).toList();
    }

    @Transactional(readOnly = true)
    public ReservationResponse get(int memberId, int id) {
        return response(owned(id, memberId, false));
    }

    // 결제 API도 이 메서드를 거쳐 소유권과 예약 상태를 검사한다.
    @Transactional
    public PaymentResponse pay(int memberId, PaymentRequest request) {
        if (request == null || request.getReservationId() == null) throw bad("예약번호를 확인해 주세요.");
        Reservation r = owned(request.getReservationId(), memberId, true);
        if (!PENDING.equals(r.status()) || r.checkInDate().isBefore(today())) {
            throw conflict("결제할 수 없는 예약입니다.");
        }
        PaymentResponse result = payments.processPayment(request);
        if ("S".equals(result.getStatus())) change(r, CONFIRMED);
        return result;
    }

    @Transactional(readOnly = true)
    public BigDecimal paymentAmount(int memberId, int id) {
        Reservation r = owned(id, memberId, false);
        if (!PENDING.equals(r.status()) || r.checkInDate().isBefore(today())) throw conflict("결제할 수 없는 예약입니다.");
        return r.totalAmount();
    }

    @Transactional(readOnly = true)
    public PaymentResponse payment(int memberId, int id) {
        owned(id, memberId, false);
        return payments.getPayment(id);
    }

    @Transactional(readOnly = true)
    public List<PaymentResponse> managedPayments(int managerId) {
        return reservations.findManagedPaymentIds(managerId).stream().map(payments::getPayment).toList();
    }

    @Transactional
    public ReservationResponse cancel(int memberId, int id, String reason) {
        Reservation r = owned(id, memberId, true);
        if (!PENDING.equals(r.status()) && !CONFIRMED.equals(r.status())) throw conflict("취소할 수 없는 예약입니다.");
        if (CONFIRMED.equals(r.status()) && r.checkInDate().isBefore(today())) throw conflict("체크인 날짜가 지난 예약은 취소할 수 없습니다.");
        if (reason == null || reason.isBlank() || reason.strip().length() > 200) throw bad("취소 사유를 1~200자로 입력해 주세요.");
        BigDecimal refund = BigDecimal.ZERO;
        if (CONFIRMED.equals(r.status())) {
            payments.refundPayment(id);
            refund = r.totalAmount(); // 과제용 정책: 체크인 당일까지 전액 환불
        }
        for (var room : reservationRooms.findByReservation(id)) rooms.releaseRoomDates(room.reservationRoomId());
        if (reservations.cancel(id, r.status(), refund, reason.strip()) != 1) throw conflict("예약 상태가 변경되었습니다.");
        return response(owned(id, memberId, false));
    }

    @Transactional(readOnly = true)
    public ManagedReservationPage managedList(int managerId, int hotelId, String status, String keyword, int page) {
        requireManagedHotel(managerId, hotelId);
        String filter = status == null ? "" : status.strip();
        String search = keyword == null ? "" : keyword.strip();
        if (!filter.isEmpty() && !List.of(PENDING, CONFIRMED, IN_PROGRESS, CANCELLED, COMPLETED).contains(filter))
            throw bad("예약 상태를 확인해 주세요.");
        if (search.length() > 50 || page < 1 || page > Integer.MAX_VALUE / 20)
            throw bad("검색어 또는 페이지 번호를 확인해 주세요.");
        int size = 20;
        var found = reservations.findManagedReservations(managerId, hotelId, filter, search, size + 1,
            (page - 1) * size, today());
        return new ManagedReservationPage(List.copyOf(found.subList(0, Math.min(size, found.size()))),
            page, found.size() > size);
    }

    @Transactional(readOnly = true)
    public ReservationResponse managedDetail(int managerId, int hotelId, int id) {
        return response(managedReservation(managerId, hotelId, id, false));
    }

    @Transactional(readOnly = true)
    public ManagedReservationSummary managedSummary(int managerId, int hotelId) {
        requireManagedHotel(managerId, hotelId);
        return reservations.managedSummary(managerId, hotelId, today());
    }

    @Transactional
    public ReservationResponse completeInHotel(int managerId, int hotelId, int id) {
        Reservation r = managedReservation(managerId, hotelId, id, true);
        completeReservation(r);
        return response(managedReservation(managerId, hotelId, id, false));
    }

    private void requireManagedHotel(int managerId, int hotelId) {
        if (hotelId <= 0) throw bad("호텔 번호를 확인해 주세요.");
        if (!reservations.managesHotel(managerId, hotelId)) throw notFound("담당 호텔을 찾을 수 없습니다.");
    }

    private Reservation managedReservation(int managerId, int hotelId, int id, boolean lock) {
        if (id <= 0 || hotelId <= 0) throw bad("호텔 또는 예약번호를 확인해 주세요.");
        return reservations.findManagedInHotel(id, managerId, hotelId, lock)
            .orElseThrow(() -> notFound("관리 가능한 예약을 찾을 수 없습니다."));
    }

    private void completeReservation(Reservation r) {
        if ((!CONFIRMED.equals(r.status()) && !IN_PROGRESS.equals(r.status())) || r.checkOutDate().isAfter(today()))
            throw conflict("숙박이 종료된 확정 예약만 완료할 수 있습니다.");
        change(r, COMPLETED);
    }

    @Transactional
    public ReservationResponse complete(int managerId, int id) {
        if (id <= 0) throw bad("예약번호를 확인해 주세요.");
        Reservation r = reservations.findManaged(id, managerId).orElseThrow(() -> notFound("관리 가능한 예약을 찾을 수 없습니다."));
        completeReservation(r);
        return response(reservations.findManaged(id, managerId).orElseThrow(() -> notFound("예약을 찾을 수 없습니다.")));
    }

    private Reservation owned(int id, int memberId, boolean lock) {
        if (id <= 0) throw bad("예약번호를 확인해 주세요.");
        return reservations.findOwned(id, memberId, lock).orElseThrow(() -> notFound("예약을 찾을 수 없습니다."));
    }

    private ReservationResponse response(Reservation reservation) {
        return ReservationResponse.of(reservation, reservationRooms.findByReservation(reservation.reservationId()));
    }

    private void change(Reservation r, String next) {
        if (reservations.changeStatus(r.reservationId(), r.status(), next) != 1) throw conflict("예약 상태가 변경되었습니다.");
    }

    private void validate(ReservationRequest r) {
        if (r == null || r.hotelId() == null || r.hotelId() <= 0 || r.checkIn() == null || r.checkOut() == null
                || r.checkIn().isBefore(today()) || !r.checkOut().isAfter(r.checkIn())
                || r.checkOut().isAfter(today().plusYears(1))) throw bad("호텔과 숙박 날짜를 확인해 주세요. 예약은 오늘부터 1년 이내입니다.");
        if ((r.options() != null && r.options().size() > 100) || (r.facilityUsages() != null && r.facilityUsages().size() > 100)) throw bad("옵션 및 시설 이용은 각각 100개 항목 이하여야 합니다.");
        if (r.rooms() == null || r.rooms().isEmpty()) throw bad("객실을 선택해 주세요.");
        var types = new HashSet<Integer>();
        long count = 0;
        for (var item : r.rooms()) {
            if (item == null || item.roomTypeId() == null || item.roomTypeId() <= 0 || item.guests() == null
                    || item.guests() <= 0 || item.quantity() == null || item.quantity() <= 0
                    || !types.add(item.roomTypeId())) throw bad("객실 타입, 인원, 수량을 확인해 주세요. 같은 타입은 한 항목으로 입력해 주세요.");
            count += item.quantity();
            if (count > 100) throw bad("한 예약의 객실 수는 100개 이하여야 합니다.");
        }
    }

    private LocalDate today() { return LocalDate.now(ZoneId.of("Asia/Seoul")); }
    private static ResponseStatusException bad(String message) { return new ResponseStatusException(HttpStatus.BAD_REQUEST, message); }
    private static ResponseStatusException conflict(String message) { return new ResponseStatusException(HttpStatus.CONFLICT, message); }
    private static ResponseStatusException notFound(String message) { return new ResponseStatusException(HttpStatus.NOT_FOUND, message); }
}
