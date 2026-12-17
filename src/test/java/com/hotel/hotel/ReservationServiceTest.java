package com.hotel.hotel;

import com.hotel.hotel.dto.PaymentRequest;
import com.hotel.hotel.dto.PaymentResponse;
import com.hotel.hotel.dto.ReservationRequest;
import com.hotel.hotel.entity.Reservation;
import com.hotel.hotel.entity.ReservationRoom;
import com.hotel.hotel.entity.Room;
import com.hotel.hotel.repository.ReservationRepository;
import com.hotel.hotel.repository.ReservationRoomRepository;
import com.hotel.hotel.service.PaymentService;
import com.hotel.hotel.service.ReservationService;
import com.hotel.hotel.service.RoomService;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static com.hotel.hotel.service.ReservationService.*;

class ReservationServiceTest {
    private final ReservationRepository repo = mock(ReservationRepository.class);
    private final ReservationRoomRepository details = mock(ReservationRoomRepository.class);
    private final RoomService rooms = mock(RoomService.class);
    private final PaymentService payments = mock(PaymentService.class);
    private final com.hotel.hotel.service.OptionFacilityService extras = mock(com.hotel.hotel.service.OptionFacilityService.class);
    private final ReservationService service = new ReservationService(repo, details, rooms, payments, extras);
    private final LocalDate in = LocalDate.now(ZoneId.of("Asia/Seoul")).plusDays(1);
    private final LocalDate out = in.plusDays(2);
    private final BigDecimal price = BigDecimal.valueOf(100000);
    private final BigDecimal roomTotal = BigDecimal.valueOf(200000);
    private final BigDecimal total = BigDecimal.valueOf(400000);

    private Reservation reservation(String status) {
        return new Reservation(10, 1, 3, in, out, total, status, null, null, null);
    }

    private Room room(int id) {
        var room = new Room();
        room.setRoomId(id);
        return room;
    }

    private ReservationRequest request(int guests, int quantity) {
        return new ReservationRequest(3, in, out, List.of(new ReservationRequest.RoomSelection(4, guests, quantity)));
    }

    private void rates() {
        when(repo.lockHotel(3)).thenReturn(true);
        when(details.lockRoomRate(4)).thenReturn(Optional.of(new ReservationRoomRepository.RoomRate(3, 3, price)));
    }

    @Test
    void createCalculatesPriceAndOccupiesDistinctRooms() {
        rates();
        when(rooms.getRoomsByRoomTypeId(4)).thenReturn(List.of(room(9), room(7), room(8)));
        when(rooms.isRoomAvailable(7, in, out)).thenReturn(true);
        when(rooms.isRoomAvailable(9, in, out)).thenReturn(true);
        when(repo.insert(1, 3, in, out, total)).thenReturn(10);
        when(details.insert(10, 7, 2, price, roomTotal)).thenReturn(101);
        when(details.insert(10, 9, 2, price, roomTotal)).thenReturn(102);
        when(repo.findOwned(10, 1, false)).thenReturn(Optional.of(reservation(PENDING)));
        when(details.findByReservation(10)).thenReturn(List.of(
            new ReservationRoom(101, 10, 7, 2, price, roomTotal),
            new ReservationRoom(102, 10, 9, 2, price, roomTotal)));
        var response = service.create(1, request(2, 2));
        assertEquals(total, response.totalAmount());
        assertEquals(2, response.rooms().size());
        assertEquals(PENDING, response.status());
        verify(rooms).occupyRooms(Map.of(7, 101, 9, 102), in, out);
    }

    @Test
    void createWithExtrasUsesUpdatedTotalAndCallsServicesInOrder() {
        rates();
        when(rooms.getRoomsByRoomTypeId(4)).thenReturn(List.of(room(7)));
        when(rooms.isRoomAvailable(7, in, out)).thenReturn(true);
        when(repo.insert(1, 3, in, out, roomTotal)).thenReturn(10);
        when(details.insert(10, 7, 2, price, roomTotal)).thenReturn(101);
        var option = new com.hotel.hotel.service.OptionFacilityService.OptionChoice(5, 2);
        var usage = new com.hotel.hotel.service.OptionFacilityService.FacilityUsageInput(6, in.atTime(10,0), 1);
        var updated = new Reservation(10, 1, 3, in, out, BigDecimal.valueOf(250000), PENDING, null, null, null);
        when(repo.findOwned(10, 1, false)).thenReturn(Optional.of(updated));
        when(details.findByReservation(10)).thenReturn(List.of(new ReservationRoom(101, 10, 7, 2, price, roomTotal)));
        var req = new ReservationRequest(3, in, out, request(2, 1).rooms(), List.of(option), List.of(usage));
        assertEquals(updated.totalAmount(), service.create(1, req).totalAmount());
        var order = inOrder(rooms, extras);
        order.verify(rooms).occupyRooms(Map.of(7, 101), in, out);
        order.verify(extras).applyOptions(10, List.of(option));
        order.verify(extras).applyFacilityUsage(10, usage);
        doThrow(new ResponseStatusException(org.springframework.http.HttpStatus.BAD_REQUEST, "invalid option"))
            .when(extras).applyOptions(10, List.of(option));
        assertThrows(ResponseStatusException.class, () -> service.create(1, req));
        verify(extras, times(1)).applyFacilityUsage(10, usage);
    }

    @Test
    void insufficientRoomsRejectedBeforeInsert() {
        rates();
        when(rooms.getRoomsByRoomTypeId(4)).thenReturn(List.of(room(7)));
        when(rooms.isRoomAvailable(7, in, out)).thenReturn(true);
        assertEquals(409, assertThrows(ResponseStatusException.class,
            () -> service.create(1, request(2, 2))).getStatusCode().value());
        verify(repo, never()).insert(anyInt(), anyInt(), any(), any(), any());
    }

    @Test
    void tooManyGuestsRejected() {
        rates();
        assertEquals(400, assertThrows(ResponseStatusException.class,
            () -> service.create(1, request(4, 1))).getStatusCode().value());
        verifyNoInteractions(rooms);
    }

    @Test
    void anotherMembersReservationCannotBeReadOrPaid() {
        when(repo.findOwned(10, 2, false)).thenReturn(Optional.empty());
        when(repo.findOwned(10, 2, true)).thenReturn(Optional.empty());
        assertEquals(404, assertThrows(ResponseStatusException.class,
            () -> service.get(2, 10)).getStatusCode().value());
        var req = new PaymentRequest(); req.setReservationId(10);
        assertEquals(404, assertThrows(ResponseStatusException.class,
            () -> service.pay(2, req)).getStatusCode().value());
        verifyNoInteractions(payments);
    }

    @Test
    void onlySuccessfulPaymentConfirmsReservation() {
        when(repo.findOwned(10, 1, true)).thenReturn(Optional.of(reservation(PENDING)));
        var req = new PaymentRequest(); req.setReservationId(10);
        var declined = new PaymentResponse(); declined.setStatus("F");
        var paid = new PaymentResponse(); paid.setStatus("S");
        when(payments.processPayment(req)).thenReturn(declined, paid);
        when(repo.changeStatus(10, PENDING, CONFIRMED)).thenReturn(1);
        assertEquals("F", service.pay(1, req).getStatus());
        verify(repo, never()).changeStatus(anyInt(), anyString(), anyString());
        assertEquals("S", service.pay(1, req).getStatus());
        verify(repo).changeStatus(10, PENDING, CONFIRMED);
    }

    @Test
    void cancellationRefundsAndReleasesDates() {
        when(repo.findOwned(10, 1, true)).thenReturn(Optional.of(reservation(CONFIRMED)));
        when(repo.findOwned(10, 1, false)).thenReturn(Optional.of(reservation(CANCELLED)));
        when(details.findByReservation(10)).thenReturn(List.of(new ReservationRoom(101, 10, 7, 2, price, roomTotal)));
        when(repo.cancel(10, CONFIRMED, total, "일정 변경")).thenReturn(1);
        assertEquals(CANCELLED, service.cancel(1, 10, "일정 변경").status());
        verify(payments).refundPayment(10);
        verify(rooms).releaseRoomDates(101);
    }

    @Test
    void pendingCancellationDoesNotRefund() {
        when(repo.findOwned(10, 1, true)).thenReturn(Optional.of(reservation(PENDING)));
        when(repo.findOwned(10, 1, false)).thenReturn(Optional.of(reservation(CANCELLED)));
        when(details.findByReservation(10)).thenReturn(List.of(new ReservationRoom(101, 10, 7, 2, price, roomTotal)));
        when(repo.cancel(10, PENDING, BigDecimal.ZERO, "일정 변경")).thenReturn(1);
        assertEquals(CANCELLED, service.cancel(1, 10, "일정 변경").status());
        verifyNoInteractions(payments);
        verify(rooms).releaseRoomDates(101);
    }
}
