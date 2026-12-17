package com.hotel.hotel.dto;
import com.hotel.hotel.entity.Reservation;
import com.hotel.hotel.entity.ReservationRoom;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public record ReservationResponse(int reservationId, int memberId, int hotelId,
    LocalDate checkIn, LocalDate checkOut, BigDecimal totalAmount, String status,
    LocalDateTime cancelDate, BigDecimal refundAmount, String cancelReason, List<ReservationRoom> rooms) {
    public static ReservationResponse of(Reservation r, List<ReservationRoom> rooms) {
        return new ReservationResponse(r.reservationId(), r.memberId(), r.hotelId(),
            r.checkInDate(), r.checkOutDate(), r.totalAmount(), r.status(), r.cancelDate(),
            r.refundAmount(), r.cancelReason(), List.copyOf(rooms));
    }
}
