package com.hotel.hotel.entity;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

public record Reservation(int reservationId, int memberId, int hotelId,
    LocalDate checkInDate, LocalDate checkOutDate, BigDecimal totalAmount, String status,
    LocalDateTime cancelDate, BigDecimal refundAmount, String cancelReason) {}
