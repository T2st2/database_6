package com.hotel.hotel;

import com.hotel.hotel.controller.ReservationController;
import com.hotel.hotel.dto.ManagedReservationRow;
import com.hotel.hotel.dto.ManagedReservationSummary;
import com.hotel.hotel.entity.Reservation;
import com.hotel.hotel.repository.ReservationRepository;
import com.hotel.hotel.repository.ReservationRoomRepository;
import com.hotel.hotel.service.PaymentService;
import com.hotel.hotel.service.ReservationService;
import com.hotel.hotel.service.RoomService;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.server.ResponseStatusException;
import static com.hotel.hotel.service.ReservationService.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ManagedReservationServiceTest {
    private final ReservationRepository repo = mock(ReservationRepository.class);
    private final ReservationRoomRepository details = mock(ReservationRoomRepository.class);
    private final ReservationService service = new ReservationService(repo, details, mock(RoomService.class), mock(PaymentService.class), mock(com.hotel.hotel.service.OptionFacilityService.class));
    private final LocalDate today = LocalDate.now(ZoneId.of("Asia/Seoul"));
    private final BigDecimal amount = BigDecimal.valueOf(200000);

    private Reservation reservation(String status, LocalDate checkout) {
        return new Reservation(10, 1, 3, checkout.minusDays(2), checkout, amount, status, null, null, null);
    }

    @Test void managerSessionRequired() {
        var controller = new ReservationController(service);
        var request = new MockHttpServletRequest();
        assertEquals(401, assertThrows(ResponseStatusException.class,
            () -> controller.managedList(3, "", "", 1, request)).getStatusCode().value());
        request.getSession().setAttribute("memberId", 2);
        assertEquals(401, assertThrows(ResponseStatusException.class,
            () -> controller.managedSummary(3, request)).getStatusCode().value());
        verifyNoInteractions(repo);
    }

    @Test void rejectsOtherManagersHotel() {
        assertEquals(404, assertThrows(ResponseStatusException.class,
            () -> service.managedList(9, 3, "", "", 1)).getStatusCode().value());
        assertEquals(404, assertThrows(ResponseStatusException.class,
            () -> service.managedSummary(9, 3)).getStatusCode().value());
        assertEquals(404, assertThrows(ResponseStatusException.class,
            () -> service.managedDetail(9, 3, 10)).getStatusCode().value());
        assertEquals(404, assertThrows(ResponseStatusException.class,
            () -> service.completeInHotel(9, 3, 10)).getStatusCode().value());
        verify(repo, never()).changeStatus(anyInt(), anyString(), anyString());
        verifyNoInteractions(details);
    }

    @Test void filterAndPageArePassedToRepository() {
        when(repo.managesHotel(2, 3)).thenReturn(true);
        var row = new ManagedReservationRow(10, 1, "테스트", today.minusDays(2), today,
            amount, CONFIRMED, 1, true);
        when(repo.findManagedReservations(eq(2), eq(3), eq(CONFIRMED), eq("테스트"), eq(21), eq(20), any(LocalDate.class)))
            .thenReturn(Collections.nCopies(21, row));
        var result = service.managedList(2, 3, CONFIRMED, " 테스트 ", 2);
        assertEquals(20, result.items().size()); assertEquals(2, result.page()); assertTrue(result.hasNext());
    }

    @Test void invalidFilterOrPageRejected() {
        when(repo.managesHotel(2, 3)).thenReturn(true);
        assertEquals(400, assertThrows(ResponseStatusException.class,
            () -> service.managedList(2, 3, "잘못된 상태", "", 1)).getStatusCode().value());
        assertEquals(400, assertThrows(ResponseStatusException.class,
            () -> service.managedList(2, 3, "", "", 0)).getStatusCode().value());
        verify(repo, never()).findManagedReservations(anyInt(), anyInt(), anyString(), anyString(), anyInt(), anyInt(), any());
    }

    @Test void summaryUsesSessionManagerAndSelectedHotel() {
        when(repo.managesHotel(2, 3)).thenReturn(true);
        var summary = new ManagedReservationSummary(today, 2, 0, 1, 0, 0, 1, 0, amount.multiply(BigDecimal.valueOf(2)), amount, amount, 5, 1);
        when(repo.managedSummary(eq(2), eq(3), any(LocalDate.class))).thenReturn(summary);
        assertEquals(summary, service.managedSummary(2, 3));
    }

    @Test void completedStayCanBeMarkedComplete() {
        when(repo.findManagedInHotel(10, 2, 3, true)).thenReturn(Optional.of(reservation(CONFIRMED, today)));
        when(repo.findManagedInHotel(10, 2, 3, false)).thenReturn(Optional.of(reservation(COMPLETED, today)));
        when(repo.changeStatus(10, CONFIRMED, COMPLETED)).thenReturn(1);
        when(details.findByReservation(10)).thenReturn(List.of());
        assertEquals(COMPLETED, service.completeInHotel(2, 3, 10).status());
    }

    @Test void inProgressStayCanBeMarkedComplete() {
        when(repo.findManagedInHotel(10, 2, 3, true)).thenReturn(Optional.of(reservation(IN_PROGRESS, today)));
        when(repo.findManagedInHotel(10, 2, 3, false)).thenReturn(Optional.of(reservation(COMPLETED, today)));
        when(repo.changeStatus(10, IN_PROGRESS, COMPLETED)).thenReturn(1);
        when(details.findByReservation(10)).thenReturn(List.of());
        assertEquals("F", service.completeInHotel(2, 3, 10).status());
    }

    @Test void futureCheckoutCannotBeCompleted() {
        when(repo.findManagedInHotel(10, 2, 3, true)).thenReturn(Optional.of(reservation(CONFIRMED, today.plusDays(1))));
        assertEquals(409, assertThrows(ResponseStatusException.class,
            () -> service.completeInHotel(2, 3, 10)).getStatusCode().value());
        verify(repo, never()).changeStatus(anyInt(), anyString(), anyString());
    }
}
