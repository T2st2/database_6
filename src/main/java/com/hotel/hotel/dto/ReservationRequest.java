package com.hotel.hotel.dto;
import java.time.LocalDate;
import java.util.List;
import com.hotel.hotel.service.OptionFacilityService.OptionChoice;
import com.hotel.hotel.service.OptionFacilityService.FacilityUsageInput;

// 회원 번호는 세션에서, 금액은 서버에서 결정한다.
public record ReservationRequest(Integer hotelId, LocalDate checkIn, LocalDate checkOut,
    List<RoomSelection> rooms, List<OptionChoice> options, List<FacilityUsageInput> facilityUsages) {
    public ReservationRequest(Integer hotelId, LocalDate checkIn, LocalDate checkOut, List<RoomSelection> rooms) {
        this(hotelId, checkIn, checkOut, rooms, List.of(), List.of());
    }
    // guests는 객실 한 개당 인원, quantity는 같은 타입의 객실 수
    public record RoomSelection(Integer roomTypeId, Integer guests, Integer quantity) {}
}
