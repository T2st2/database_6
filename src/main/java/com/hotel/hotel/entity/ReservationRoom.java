package com.hotel.hotel.entity;
import java.math.BigDecimal;

public record ReservationRoom(int reservationRoomId, int reservationId, int roomId,
    int guestCount, BigDecimal unitPrice, BigDecimal roomAmount) {}
