package com.hotel.hotel.controller;

import static com.hotel.hotel.controller.AccountController.*;

import com.hotel.hotel.service.OptionFacilityService;
import com.hotel.hotel.service.OptionFacilityService.*;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

/** 추가옵션 · 예약추가옵션 · 부대시설 · 부대시설이용 API (4번 담당) */
@RestController
@RequestMapping("/api")
public class OptionFacilityController {
    private final OptionFacilityService service;

    public OptionFacilityController(OptionFacilityService service) {
        this.service = service;
    }

    // ----- 공개 조회: 호텔이 제공하는 옵션 · 부대시설 -----

    @GetMapping("/hotels/{hotelId}/options")
    public List<ExtraOption> options(@PathVariable int hotelId) {
        return service.options(hotelId);
    }

    @GetMapping("/hotels/{hotelId}/facilities")
    public List<Facility> facilities(@PathVariable int hotelId) {
        return service.facilities(hotelId);
    }

    // ----- 관리자: 추가옵션 관리 -----

    @PostMapping(path = "/manager/hotels/{hotelId}/options", consumes = "application/json")
    @ResponseStatus(HttpStatus.CREATED)
    public void createOption(@PathVariable int hotelId, @RequestBody OptionInput input,
                             HttpServletRequest request) {
        service.createOption(requireAccount(request, MANAGER_ID), hotelId, input);
    }

    @PutMapping(path = "/manager/hotels/{hotelId}/options/{optionId}", consumes = "application/json")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void updateOption(@PathVariable int hotelId, @PathVariable int optionId,
                             @RequestBody OptionInput input, HttpServletRequest request) {
        service.updateOption(requireAccount(request, MANAGER_ID), hotelId, optionId, input);
    }

    @DeleteMapping("/manager/hotels/{hotelId}/options/{optionId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteOption(@PathVariable int hotelId, @PathVariable int optionId,
                             HttpServletRequest request) {
        service.deleteOption(requireAccount(request, MANAGER_ID), hotelId, optionId);
    }

    // ----- 관리자: 부대시설 관리 -----

    @PostMapping(path = "/manager/hotels/{hotelId}/facilities", consumes = "application/json")
    @ResponseStatus(HttpStatus.CREATED)
    public void createFacility(@PathVariable int hotelId, @RequestBody FacilityInput input,
                               HttpServletRequest request) {
        service.createFacility(requireAccount(request, MANAGER_ID), hotelId, input);
    }

    @PutMapping(path = "/manager/hotels/{hotelId}/facilities/{facilityId}", consumes = "application/json")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void updateFacility(@PathVariable int hotelId, @PathVariable int facilityId,
                               @RequestBody FacilityInput input, HttpServletRequest request) {
        service.updateFacility(requireAccount(request, MANAGER_ID), hotelId, facilityId, input);
    }

    @DeleteMapping("/manager/hotels/{hotelId}/facilities/{facilityId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteFacility(@PathVariable int hotelId, @PathVariable int facilityId,
                               HttpServletRequest request) {
        service.deleteFacility(requireAccount(request, MANAGER_ID), hotelId, facilityId);
    }

    // ----- 관리자: 담당 호텔의 예약별 옵션 · 시설 이용 현황 -----

    @GetMapping("/manager/hotels/{hotelId}/reservation-options")
    public List<HotelReservedOption> hotelReservedOptions(@PathVariable int hotelId, HttpServletRequest request) {
        return service.hotelReservedOptions(requireAccount(request, MANAGER_ID), hotelId);
    }

    @GetMapping("/manager/hotels/{hotelId}/facility-usages")
    public List<HotelFacilityUsage> hotelFacilityUsages(@PathVariable int hotelId, HttpServletRequest request) {
        return service.hotelFacilityUsages(requireAccount(request, MANAGER_ID), hotelId);
    }

    // ----- 회원: 내 예약의 옵션 선택 -----

    @GetMapping("/reservations/{reservationId}/options")
    public List<ReservedOption> reservationOptions(@PathVariable int reservationId, HttpServletRequest request) {
        return service.optionsOfMember(requireAccount(request, MEMBER_ID), reservationId);
    }

    /** 선택 목록 전체를 보낸다. 빈 배열 [] 은 옵션 전체 취소. */
    @PutMapping(path = "/reservations/{reservationId}/options", consumes = "application/json")
    public List<ReservedOption> changeReservationOptions(@PathVariable int reservationId,
                                                         @RequestBody List<OptionChoice> choices,
                                                         HttpServletRequest request) {
        return service.changeOptionsByMember(requireAccount(request, MEMBER_ID), reservationId, choices);
    }

    // ----- 회원: 내 예약의 부대시설 이용 -----

    @GetMapping("/reservations/{reservationId}/facility-usages")
    public List<FacilityUsage> facilityUsages(@PathVariable int reservationId, HttpServletRequest request) {
        return service.usagesOfMember(requireAccount(request, MEMBER_ID), reservationId);
    }

    @PostMapping(path = "/reservations/{reservationId}/facility-usages", consumes = "application/json")
    @ResponseStatus(HttpStatus.CREATED)
    public List<FacilityUsage> addFacilityUsage(@PathVariable int reservationId,
                                                @RequestBody FacilityUsageInput input,
                                                HttpServletRequest request) {
        return service.addFacilityUsageByMember(requireAccount(request, MEMBER_ID), reservationId, input);
    }

    @DeleteMapping("/reservations/{reservationId}/facility-usages/{usageId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removeFacilityUsage(@PathVariable int reservationId, @PathVariable int usageId,
                                    HttpServletRequest request) {
        service.removeFacilityUsageByMember(requireAccount(request, MEMBER_ID), reservationId, usageId);
    }
}
