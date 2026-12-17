package com.hotel.hotel;

import com.hotel.hotel.dto.RoomSearchRequest;
import com.hotel.hotel.repository.RoomRepository;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class RoomSearchSqlTest {
    static class Capture extends JdbcTemplate {
        String sql;
        Object[] params;

        @Override
        public <T> List<T> query(String sql, RowMapper<T> mapper, Object... args) {
            this.sql = sql.replaceAll("\\s+", " ");
            params = args;
            return List.of();
        }
    }

    @Test
    void searchBindsDatesThenFiltersAndHaving() {
        var db = new Capture();
        var repository = new RoomRepository(db);
        var request = new RoomSearchRequest();
        var in = LocalDate.of(2026, 12, 20);
        var out = in.plusDays(3);
        request.setCheckIn(in);
        request.setCheckOut(out);
        request.setGuests(2);
        request.setRoomCount(1);
        repository.searchRooms(request);
        assertTrue(db.sql.contains("rt.max_capacity >= ? GROUP BY"), db.sql);
        assertArrayEquals(new Object[]{out,in,in,out,out,in,2,1}, db.params);

        request.setHotelId(3);
        request.setBedType("킹");
        request.setMinPrice(BigDecimal.ONE);
        request.setMaxPrice(BigDecimal.TEN);
        repository.searchRooms(request);
        assertTrue(db.sql.contains("rt.base_price <= ? GROUP BY"), db.sql);
        assertArrayEquals(new Object[]{out,in,in,out,out,in,3,2,"%킹%",
                BigDecimal.ONE,BigDecimal.TEN,1}, db.params);
    }
}
