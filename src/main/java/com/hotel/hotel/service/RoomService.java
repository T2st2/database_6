package com.hotel.hotel.service;

import com.hotel.hotel.entity.Room;
import com.hotel.hotel.entity.RoomType;
import com.hotel.hotel.dto.RoomSearchRequest;
import com.hotel.hotel.dto.RoomSearchResponse;
import com.hotel.hotel.repository.RoomRepository;

import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.math.BigDecimal;
import java.util.List;

@Service
public class RoomService {

    private final RoomRepository roomRepository;

    public RoomService(RoomRepository roomRepository) {
        this.roomRepository = roomRepository;
    }

    // 1. 전체 객실타입 조회
    public List<RoomType> getAllRoomTypes() {
        return roomRepository.findAllRoomTypes();
    }

    // 2. 호텔별 객실타입 조회
    public List<RoomType> getRoomTypesByHotelId(int hotelId) {

        if (hotelId <= 0) {
            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "올바르지 않은 호텔번호입니다."
            );
        }

        return roomRepository.findRoomTypesByHotelId(hotelId);
    }

    // 3. 객실타입별 실제 객실 조회
    public List<Room> getRoomsByRoomTypeId(int roomTypeId) {

        if (roomTypeId <= 0) {
            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "올바르지 않은 객실타입번호입니다."
            );
        }

        return roomRepository.findRoomsByRoomTypeId(roomTypeId);
    }

    // 4. 조건별 예약 가능 객실 검색
    public List<RoomSearchResponse> searchRooms(
            RoomSearchRequest request) {

        validateSearchRequest(request);

        return roomRepository.searchRooms(request);
    }

    // 5. 검색 조건 유효성 검사
    private void validateSearchRequest(
            RoomSearchRequest request) {

        // 체크인, 체크아웃 필수 입력
        if (request.getCheckIn() == null
                || request.getCheckOut() == null) {

            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "체크인과 체크아웃 날짜를 입력해주세요."
            );
        }

        // 과거 날짜 예약 방지
        if (request.getCheckIn().isBefore(LocalDate.now(java.time.ZoneId.of("Asia/Seoul")))) {

            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "체크인 날짜는 오늘 이후여야 합니다."
            );
        }

        // 체크아웃은 체크인 이후
        if (!request.getCheckOut()
                .isAfter(request.getCheckIn())) {

            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "체크아웃 날짜는 체크인 날짜보다 늦어야 합니다."
            );
        }

        // 호텔번호 검사
        if (request.getHotelId() != null
                && request.getHotelId() <= 0) {

            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "올바르지 않은 호텔번호입니다."
            );
        }

        // 투숙 인원 검사
        if (request.getGuests() != null
                && request.getGuests() <= 0) {

            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "투숙 인원은 1명 이상이어야 합니다."
            );
        }

        // 객실 수 기본값 설정
        if (request.getRoomCount() == null) {
            request.setRoomCount(1);
        }

        // 객실 수 검사
        if (request.getRoomCount() <= 0) {

            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "객실 수는 1개 이상이어야 합니다."
            );
        }

        // 면적 검사
        if (request.getMinArea() != null
                && request.getMinArea()
                    .compareTo(BigDecimal.ZERO) < 0) {

            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "객실 면적은 음수일 수 없습니다."
            );
        }

        // 최소 가격 검사
        if (request.getMinPrice() != null
                && request.getMinPrice()
                    .compareTo(BigDecimal.ZERO) < 0) {

            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "최소 가격은 음수일 수 없습니다."
            );
        }

        // 최대 가격 검사
        if (request.getMaxPrice() != null
                && request.getMaxPrice()
                    .compareTo(BigDecimal.ZERO) < 0) {

            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "최대 가격은 음수일 수 없습니다."
            );
        }

        // 가격 범위 검사
        if (request.getMinPrice() != null
                && request.getMaxPrice() != null
                && request.getMinPrice()
                    .compareTo(request.getMaxPrice()) > 0) {

            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "최소 가격은 최대 가격보다 클 수 없습니다."
            );
        }
    }

        // 6. 객실타입 상세 조회
    public RoomType getRoomTypeById(int roomTypeId) {

        return roomRepository.findRoomTypeById(roomTypeId)
            .orElseThrow(() ->
                new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "객실타입을 찾을 수 없습니다."
                )
            );
    }

    // 7. 객실타입 등록
    public String createRoomType(RoomType roomType) {

        validateRoomType(roomType);

        if (roomType.getHotelId() <= 0) {
            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "올바르지 않은 호텔번호입니다."
            );
        }

        roomRepository.insertRoomType(roomType);

        return "객실타입이 등록되었습니다.";
    }

    // 8. 객실타입 수정
    public String updateRoomType(
            int roomTypeId, RoomType roomType) {

        getRoomTypeById(roomTypeId);

        validateRoomType(roomType);

        roomRepository.updateRoomType(
            roomTypeId, roomType
        );

        return "객실타입이 수정되었습니다.";
    }

    // 9. 객실타입 삭제
    public String deleteRoomType(int roomTypeId) {

        getRoomTypeById(roomTypeId);

        int roomCount =
            roomRepository.countRoomsByRoomTypeId(
                roomTypeId
            );

        if (roomCount > 0) {
            throw new ResponseStatusException(
                HttpStatus.CONFLICT,
                "등록된 객실이 존재하여 삭제할 수 없습니다."
            );
        }

        roomRepository.deleteRoomType(roomTypeId);

        return "객실타입이 삭제되었습니다.";
    }

    // 10. 객실타입 입력값 유효성 검사
    private void validateRoomType(RoomType roomType) {

        if (roomType == null) {
            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "객실타입 정보가 없습니다."
            );
        }

        // 객실타입명 검사
        if (roomType.getTypeName() == null
                || roomType.getTypeName().isBlank()
                || roomType.getTypeName().length() > 100) {

            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "객실타입명을 100자 이내로 입력해주세요."
            );
        }

        // 면적 검사
        if (roomType.getArea() == null
                || roomType.getArea()
                    .compareTo(BigDecimal.ZERO) <= 0
                || roomType.getArea()
                    .compareTo(new BigDecimal("9999.9")) > 0
                || roomType.getArea()
                    .stripTrailingZeros().scale() > 1) {

            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "올바른 객실 면적을 입력해주세요."
            );
        }

        // 기준인원 검사
        if (roomType.getBaseCapacity() <= 0) {

            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "기준인원은 1명 이상이어야 합니다."
            );
        }

        // 최대인원 검사
        if (roomType.getMaxCapacity()
                < roomType.getBaseCapacity()) {

            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "최대인원은 기준인원 이상이어야 합니다."
            );
        }

        // 침대 구성 검사
        if (roomType.getBedType() == null
                || roomType.getBedType().isBlank()
                || roomType.getBedType().length() > 100) {

            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "침대 구성을 100자 이내로 입력해주세요."
            );
        }

        // 기본가격 검사
        if (roomType.getBasePrice() == null
                || roomType.getBasePrice()
                    .compareTo(BigDecimal.ZERO) < 0
                || roomType.getBasePrice()
                    .compareTo(new BigDecimal("9999999999")) > 0
                || roomType.getBasePrice()
                    .stripTrailingZeros().scale() > 0) {

            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "올바른 객실 가격을 입력해주세요."
            );
        }

        // 객실 설명 검사
        if (roomType.getDescription() == null
                || roomType.getDescription().isBlank()
                || roomType.getDescription().length() > 500) {

            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "객실 설명을 500자 이내로 입력해주세요."
            );
        }
    }

        // 11. 전체 객실 조회
    public List<Room> getAllRooms() {

        return roomRepository.findAllRooms();
    }

    // 12. 특정 객실 상세 조회
    public Room getRoomById(int roomId) {

        return roomRepository.findRoomById(roomId)
            .orElseThrow(() ->
                new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "객실을 찾을 수 없습니다."
                )
            );
    }

        // 13. 객실 등록 및 객실날짜 자동 생성
    @Transactional
    public String createRoom(Room room) {

        validateRoom(room);

        // 객실타입 존재 여부 확인
        RoomType roomType =
            getRoomTypeById(room.getRoomTypeId());

        room.setRoomNumber(
            room.getRoomNumber().trim()
        );

        // 동일 호텔 내 호실 중복 확인
        roomRepository.lockHotel(roomType.getHotelId());
        if (roomRepository.existsRoomNumber(
                roomType.getHotelId(),
                room.getRoomNumber(),
                0)) {

            throw new ResponseStatusException(
                HttpStatus.CONFLICT,
                "해당 호텔에 동일한 호실이 존재합니다."
            );
        }

        // 객실 등록 및 생성된 ID 가져오기
        int roomId = roomRepository.insertRoom(room);

        // 예약 가능 날짜 설정
        LocalDate startDate = LocalDate.now(java.time.ZoneId.of("Asia/Seoul"));
        LocalDate endDate = startDate.plusYears(1);

        // 객실날짜 자동 생성
        roomRepository.createRoomDates(
            roomId,
            startDate,
            endDate
        );

        return "객실 및 예약 가능 날짜가 등록되었습니다.";
    }

    // 14. 객실 수정
    @Transactional
    public String updateRoom(int roomId, Room room) {

        Room existingRoom = getRoomById(roomId);

        validateRoom(room);

        RoomType roomType =
            getRoomTypeById(existingRoom.getRoomTypeId());

        room.setRoomNumber(
            room.getRoomNumber().trim()
        );

        // 현재 수정 중인 객실은 중복 검사에서 제외
        roomRepository.lockHotel(roomType.getHotelId());
        if (roomRepository.existsRoomNumber(
                roomType.getHotelId(),
                room.getRoomNumber(),
                roomId)) {

            throw new ResponseStatusException(
                HttpStatus.CONFLICT,
                "해당 호텔에 동일한 호실이 존재합니다."
            );
        }

        if (roomRepository.updateRoom(roomId, room) != 1) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "객실을 찾을 수 없습니다.");
        }

        return "객실이 수정되었습니다.";
    }

    // 15. 객실 삭제
    @Transactional
    public String deleteRoom(int roomId) {

        Room room = getRoomById(roomId);
        roomRepository.lockHotel(getRoomTypeById(room.getRoomTypeId()).getHotelId());
        // 예약 기록이 존재하면 삭제 불가
        if (roomRepository.existsRoomReservation(roomId)) {

            throw new ResponseStatusException(
                HttpStatus.CONFLICT,
                "예약 기록이 존재하여 객실을 삭제할 수 없습니다."
            );
        }

        // 연결된 미예약 객실날짜 삭제
        roomRepository.deleteAvailableRoomDates(roomId);

        // 실제 객실 삭제
        roomRepository.deleteRoom(roomId);

        return "객실이 삭제되었습니다.";
    }

    public List<RoomRepository.DateStatus> dates(int roomId, LocalDate from, LocalDate until) {
        getRoomById(roomId);
        if (!until.isAfter(from) || until.isAfter(from.plusYears(1)) || from.getYear() < 1000
                || until.getYear() > 9999) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "조회 기간은 1년 이내로 지정해 주세요.");
        }
        return roomRepository.dates(roomId, from, until);
    }

    // 16. 객실 입력값 유효성 검사
    private void validateRoom(Room room) {

        if (room == null) {

            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "객실 정보가 없습니다."
            );
        }

        if (room.getRoomNumber() == null
                || room.getRoomNumber().isBlank()
                || room.getRoomNumber().trim().length() > 20) {

            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "호실을 20자 이내로 입력해주세요."
            );
        }
    }

        // 17. 전체 객실의 예약 가능 날짜 연장
    @Transactional
    public void extendAllRoomDates() {

        LocalDate startDate = LocalDate.now(java.time.ZoneId.of("Asia/Seoul"));
        LocalDate endDate = startDate.plusYears(1);

        List<Room> rooms = roomRepository.findAllRooms();

        for (Room room : rooms) {

            roomRepository.createRoomDates(
                room.getRoomId(),
                startDate,
                endDate
            );
        }
    }

        // 18. 특정 객실의 예약 가능 여부 확인
    public boolean isRoomAvailable(
            int roomId,
            LocalDate checkIn,
            LocalDate checkOut) {

        validateStayDates(checkIn, checkOut);

        getRoomById(roomId);

        long nights = ChronoUnit.DAYS.between(
            checkIn, checkOut
        );

        int availableDates =
            roomRepository.countAvailableRoomDates(
                roomId,
                checkIn,
                checkOut
            );

        return availableDates == nights;
    }

    // 19. 객실 점유 및 중복 예약 방지
    @Transactional
    public void occupyRoomDates(
            int roomId,
            int reservationRoomId,
            LocalDate checkIn,
            LocalDate checkOut) {

        validateStayDates(checkIn, checkOut);

        getRoomById(roomId);

        if (reservationRoomId <= 0) {
            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "올바르지 않은 예약객실 번호입니다."
            );
        }

        // 전체 숙박일수 계산
        long nights = ChronoUnit.DAYS.between(
            checkIn, checkOut
        );

        // 예약 가능한 날짜만 점유
        int updatedRows =
            roomRepository.occupyRoomDates(
                roomId,
                reservationRoomId,
                checkIn,
                checkOut
            );

        // 모든 숙박일을 확보하지 못하면 롤백
        if (updatedRows != nights) {

            throw new ResponseStatusException(
                HttpStatus.CONFLICT,
                "해당 기간에 예약할 수 없는 객실입니다."
            );
        }
    }

    // 예약 서비스의 외부 트랜잭션에 참여한다. 객실번호 순서로 잠가 교착 가능성을 줄인다.
    @Transactional
    public void occupyRooms(java.util.Map<Integer, Integer> reservationRoomByRoom,
                            LocalDate checkIn, LocalDate checkOut) {
        if (reservationRoomByRoom == null || reservationRoomByRoom.isEmpty()
                || new java.util.HashSet<>(reservationRoomByRoom.values()).size() != reservationRoomByRoom.size()
                || reservationRoomByRoom.entrySet().stream().anyMatch(e -> e.getKey() == null || e.getValue() == null)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "객실별 예약객실 번호를 확인해 주세요.");
        }
        new java.util.TreeMap<>(reservationRoomByRoom).forEach((roomId, reservationRoomId) ->
            occupyRoomDates(roomId, reservationRoomId, checkIn, checkOut));
    }

    // 20. 예약 취소 시 객실 점유 해제
    @Transactional
    public int releaseRoomDates(int reservationRoomId) {

        if (reservationRoomId <= 0) {

            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "올바르지 않은 예약객실 번호입니다."
            );
        }

        return roomRepository.releaseRoomDates(
            reservationRoomId
        );
    }

    // 21. 숙박 날짜 유효성 검사
    private void validateStayDates(
            LocalDate checkIn,
            LocalDate checkOut) {

        if (checkIn == null || checkOut == null) {

            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "체크인과 체크아웃 날짜를 입력해주세요."
            );
        }

        if (checkIn.isBefore(LocalDate.now(java.time.ZoneId.of("Asia/Seoul")))) {

            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "과거 날짜는 예약할 수 없습니다."
            );
        }

        if (checkOut.getYear() > 9999 || !checkOut.isAfter(checkIn)) {

            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "체크아웃 날짜는 체크인 날짜보다 이후여야 합니다."
            );
        }
    }
}