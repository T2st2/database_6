package com.hotel.hotel;

import com.hotel.hotel.entity.Room;
import com.hotel.hotel.repository.RoomRepository;
import com.hotel.hotel.service.RoomService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.IntConsumer;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(properties = "spring.datasource.url=jdbc:mysql://localhost:3306/staygrid_test?serverTimezone=Asia/Seoul&characterEncoding=UTF-8")
@EnabledIfEnvironmentVariable(named = "STAYGRID_DB_TEST", matches = "true")
class RoomDatabaseTest {
    @Autowired JdbcTemplate db;
    @Autowired RoomService service;
    @Autowired RoomRepository repo;
    @Autowired TransactionTemplate tx;

    private void race(IntConsumer action) throws Exception {
        var pool = Executors.newFixedThreadPool(2);
        var start = new CyclicBarrier(2);
        try {
            var results = new ArrayList<Future<Integer>>();
            for (int i = 0; i < 2; i++) {
                int index = i;
                results.add(pool.submit(() -> {
                    start.await(10, TimeUnit.SECONDS);
                    try {
                        action.accept(index);
                        return 200;
                    } catch (ResponseStatusException ex) {
                        return ex.getStatusCode().value();
                    }
                }));
            }
            var codes = new ArrayList<Integer>();
            for (var result : results) codes.add(result.get(60, TimeUnit.SECONDS));
            Collections.sort(codes);
            assertEquals(List.of(200, 409), codes);
        } finally {
            pool.shutdownNow();
            pool.awaitTermination(30, TimeUnit.SECONDS);
        }
    }

    @Test
    void concurrentRoomWritesAndOccupancy() throws Exception {
        assertEquals("staygrid_test", db.queryForObject("SELECT DATABASE()", String.class));
        var ids = db.queryForList("SELECT reservation_room_id FROM reservation_room LIMIT 2", Integer.class);
        assertEquals(2, ids.size());
        var types = service.getAllRoomTypes();
        var sameHotel = types.stream().filter(t -> t.getHotelId() == types.get(0).getHotelId()).toList();
        String number = "SG-" + UUID.randomUUID().toString().substring(0, 16);
        LocalDate day = LocalDate.now(ZoneId.of("Asia/Seoul"));
        assertTrue(testRooms(number).isEmpty());
        try {
            race(i -> {
                Room room = new Room();
                room.setRoomTypeId(sameHotel.get(i % sameHotel.size()).getRoomTypeId());
                room.setRoomNumber(number);
                service.createRoom(room);
            });
            var created = testRooms(number);
            assertEquals(1, created.size());
            int id = created.get(0);
            assertEquals(ChronoUnit.DAYS.between(day, day.plusYears(1)),
                service.dates(id, day, day.plusYears(1)).size());
            race(i -> service.occupyRoomDates(id, ids.get(i), day.plusDays(1), day.plusDays(2)));
            assertThrows(ResponseStatusException.class,
                () -> service.occupyRoomDates(id, ids.get(0), day, day.plusDays(3)));
            assertTrue(service.isRoomAvailable(id, day, day.plusDays(1)));
            assertTrue(service.isRoomAvailable(id, day.plusDays(2), day.plusDays(3)));
            repo.createRoomDates(id, day, day.plusDays(3));
            assertFalse(service.isRoomAvailable(id, day.plusDays(1), day.plusDays(2)));
            assertThrows(ResponseStatusException.class, () -> service.deleteRoom(id));
            assertThrows(ResponseStatusException.class, () ->
                service.occupyRooms(Map.of(id, ids.get(0), Integer.MAX_VALUE, ids.get(1)), day, day.plusDays(1)));
            assertTrue(service.isRoomAvailable(id, day, day.plusDays(1)));
        } finally {
            for (int id : testRooms(number)) {
                tx.executeWithoutResult(status -> {
                    db.update("UPDATE room_date SET reservation_room_id = NULL WHERE room_id = ? AND stay_date = ? AND reservation_room_id IN (?, ?)",
                        id, day.plusDays(1), ids.get(0), ids.get(1));
                    service.deleteRoom(id);
                });
            }
        }
        assertTrue(testRooms(number).isEmpty());
    }

    private List<Integer> testRooms(String number) {
        return db.queryForList("SELECT room_id FROM room WHERE room_number = ?", Integer.class, number);
    }
}
