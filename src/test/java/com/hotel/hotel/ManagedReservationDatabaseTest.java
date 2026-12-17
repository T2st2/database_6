package com.hotel.hotel;

import com.hotel.hotel.repository.ReservationRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

// 실제 MySQL에서 SQL을 검증하는 선택 테스트. 테스트 데이터는 롤백한다.
@SpringBootTest
@Transactional
@EnabledIfEnvironmentVariable(named = "STAYGRID_DB_TEST", matches = "true")
class ManagedReservationDatabaseTest {
    @Autowired JdbcTemplate db;
    @Autowired ReservationRepository repo;

    @Test void listDetailAndSummaryAreScopedToManagedHotel() {
        String tag = UUID.randomUUID().toString();
        LocalDate today = LocalDate.now(ZoneId.of("Asia/Seoul"));
        db.update("INSERT INTO manager(name, login_id, password) VALUES (?,?,?)", "테스트", tag, "not-a-login-hash");
        int manager = db.queryForObject("SELECT manager_id FROM manager WHERE login_id=?", Integer.class, tag);
        db.update("INSERT INTO manager(name, login_id, password) VALUES (?,?,?)", "다른 관리자", tag+"-b", "not-a-login-hash");
        int other = db.queryForObject("SELECT manager_id FROM manager WHERE login_id=?", Integer.class, tag+"-b");
        db.update("INSERT INTO hotel(manager_id,hotel_name,region,address) VALUES (?,?,?,?)", manager, tag, "서울", "테스트 주소");
        int hotel = db.queryForObject("SELECT hotel_id FROM hotel WHERE manager_id=?", Integer.class, manager);
        db.update("INSERT INTO member(name,phone,email,password) VALUES (?,?,?,?)", "예약 테스트", "01000000000", tag+"@example.com", "not-a-login-hash");
        int member = db.queryForObject("SELECT member_id FROM member WHERE email=?", Integer.class, tag+"@example.com");
        int paid = repo.insert(member, hotel, today, today.plusDays(2), BigDecimal.valueOf(200000));
        int refunded = repo.insert(member, hotel, today.plusDays(3), today.plusDays(4), BigDecimal.valueOf(100000));
        int pending = repo.insert(member, hotel, today.plusDays(4), today.plusDays(5), BigDecimal.valueOf(50000));
        repo.changeStatus(paid, "P", "R");
        repo.cancel(refunded, "P", BigDecimal.valueOf(100000), "테스트");
        db.update("INSERT INTO payment(reservation_id,payment_amount,payment_method,status) VALUES (?,200000,'카드','S'), (?,100000,'카드','R')", paid, refunded);
        db.update("INSERT INTO room_type(hotel_id,type_name,area,base_capacity,max_capacity,bed_type,base_price,description) VALUES (?,'테스트',20,1,2,'싱글',100000,'테스트')", hotel);
        int type = db.queryForObject("SELECT room_type_id FROM room_type WHERE hotel_id=?", Integer.class, hotel);
        db.update("INSERT INTO room(room_type_id,room_number) VALUES (?,'101'),(?,'102')", type,type);
        int room = db.queryForObject("SELECT room_id FROM room WHERE room_type_id=? AND room_number='101'", Integer.class, type);
        db.update("INSERT INTO reservation_room(reservation_id,room_id,guest_count,unit_price,room_amount) VALUES (?,?,1,100000,200000)", paid,room);
        int rr = db.queryForObject("SELECT reservation_room_id FROM reservation_room WHERE reservation_id=?", Integer.class, paid);
        db.update("INSERT INTO room_date(stay_date,room_id,reservation_room_id) VALUES (?,?,?)", today,room,rr);
        assertTrue(repo.managesHotel(manager, hotel)); assertFalse(repo.managesHotel(other, hotel));
        assertEquals(3, repo.findManagedReservations(manager,hotel,"","예약 테스트",20,0,today).size());
        var rows=repo.findManagedReservations(manager,hotel,"R",String.valueOf(paid),20,0,today);
        assertEquals(1,rows.size()); assertEquals(1,rows.get(0).roomCount()); assertFalse(rows.get(0).canComplete());
        assertEquals(pending,repo.findManagedReservations(manager,hotel,"","",1,0,today).get(0).reservationId());
        assertTrue(repo.findManagedReservations(other,hotel,"","",20,0,today).isEmpty());
        assertTrue(repo.findManagedInHotel(paid,other,hotel,false).isEmpty());
        assertTrue(repo.findManagedInHotel(paid,manager,hotel,false).isPresent());
        var summary=repo.managedSummary(manager,hotel,today);
        assertEquals(3,summary.totalReservations()); assertEquals(1,summary.pending()); assertEquals(1,summary.confirmed()); assertEquals(1,summary.cancelled());
        assertEquals(1,summary.todayCheckIns()); assertEquals(2,summary.totalRooms()); assertEquals(1,summary.occupiedRooms());
        assertEquals(0,BigDecimal.valueOf(300000).compareTo(summary.grossPaid()));
        assertEquals(0,BigDecimal.valueOf(100000).compareTo(summary.refunds()));
        assertEquals(0,BigDecimal.valueOf(200000).compareTo(summary.netPaid()));
    }
}
