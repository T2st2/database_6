package com.hotel.hotel.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

// 예약 및 결제 집계는 전체 기간, 체크인/점유 집계는 기준일(한국 시간).
public record ManagedReservationSummary(LocalDate date, long totalReservations, long pending,
    long confirmed, long inProgress, long completed, long cancelled, long todayCheckIns,
    BigDecimal grossPaid, BigDecimal refunds, BigDecimal netPaid,
    long totalRooms, long occupiedRooms) {}
