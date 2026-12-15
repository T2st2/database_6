package com.hotel.hotel.controller;

import com.hotel.hotel.entity.Room;
import com.hotel.hotel.entity.RoomType;
import com.hotel.hotel.dto.RoomSearchRequest;
import com.hotel.hotel.dto.RoomSearchResponse;
import com.hotel.hotel.service.RoomService;

import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/rooms")
public class RoomController {

    private final RoomService roomService;

    public RoomController(RoomService roomService) {
        this.roomService = roomService;
    }

    // 1. 전체 객실타입 조회
    @GetMapping("/types")
    public List<RoomType> getAllRoomTypes() {
        return roomService.getAllRoomTypes();
    }

    // 2. 호텔별 객실타입 조회
    @GetMapping("/hotels/{hotelId}/types")
    public List<RoomType> getRoomTypesByHotelId(
            @PathVariable("hotelId") int hotelId) {

        return roomService.getRoomTypesByHotelId(hotelId);
    }

    // 3. 객실타입별 실제 객실 조회
    @GetMapping("/types/{roomTypeId}/rooms")
    public List<Room> getRoomsByRoomTypeId(
            @PathVariable("roomTypeId") int roomTypeId) {

        return roomService.getRoomsByRoomTypeId(roomTypeId);
    }

    // 4. 조건별 예약 가능 객실 검색
    @GetMapping("/search")
    public List<RoomSearchResponse> searchRooms(
            @ModelAttribute RoomSearchRequest request) {

        return roomService.searchRooms(request);
    }

        // 5. 객실타입 상세 조회
    @GetMapping("/types/{roomTypeId}")
    public RoomType getRoomTypeById(
            @PathVariable("roomTypeId") int roomTypeId) {

        return roomService.getRoomTypeById(roomTypeId);
    }

    // 6. 객실타입 등록
    @PostMapping("/types")
    public String createRoomType(
            @RequestBody RoomType roomType) {

        return roomService.createRoomType(roomType);
    }

    // 7. 객실타입 수정
    @PutMapping("/types/{roomTypeId}")
    public String updateRoomType(
            @PathVariable("roomTypeId") int roomTypeId,
            @RequestBody RoomType roomType) {

        return roomService.updateRoomType(
            roomTypeId, roomType
        );
    }

    // 8. 객실타입 삭제
    @DeleteMapping("/types/{roomTypeId}")
    public String deleteRoomType(
            @PathVariable("roomTypeId") int roomTypeId) {

        return roomService.deleteRoomType(roomTypeId);
    }

        // 9. 전체 객실 조회
    @GetMapping
    public List<Room> getAllRooms() {

        return roomService.getAllRooms();
    }

    // 10. 특정 객실 상세 조회
    @GetMapping("/{roomId}")
    public Room getRoomById(
            @PathVariable("roomId") int roomId) {

        return roomService.getRoomById(roomId);
    }

    @GetMapping("/{roomId}/dates")
    public List<com.hotel.hotel.repository.RoomRepository.DateStatus> dates(
            @PathVariable("roomId") int id,
            @RequestParam("from") @org.springframework.format.annotation.DateTimeFormat(iso = org.springframework.format.annotation.DateTimeFormat.ISO.DATE) java.time.LocalDate from,
            @RequestParam("until") @org.springframework.format.annotation.DateTimeFormat(iso = org.springframework.format.annotation.DateTimeFormat.ISO.DATE) java.time.LocalDate until) {
        return roomService.dates(id, from, until);
    }

    // 11. 객실 등록
    @PostMapping
    public String createRoom(
            @RequestBody Room room) {

        return roomService.createRoom(room);
    }

    // 12. 객실 수정
    @PutMapping("/{roomId}")
    public String updateRoom(
            @PathVariable("roomId") int roomId,
            @RequestBody Room room) {

        return roomService.updateRoom(roomId, room);
    }

    // 13. 객실 삭제
    @DeleteMapping("/{roomId}")
    public String deleteRoom(
            @PathVariable("roomId") int roomId) {

        return roomService.deleteRoom(roomId);
    }
}