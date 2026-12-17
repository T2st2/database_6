package com.hotel.hotel.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

// 관리자 목록용: 회원의 이름과 예약 요약만 반환한다.
public record ManagedReservationRow(int reservationId, int memberId, String memberName,
    LocalDate checkIn, LocalDate checkOut, BigDecimal totalAmount, String status,
    int roomCount, boolean canComplete) {}
