package com.hotel.hotel;

import com.hotel.hotel.dto.ReservationRequest;
import com.hotel.hotel.service.ReservationService;
import com.hotel.hotel.service.OptionFacilityService;
import com.hotel.hotel.service.OptionFacilityService.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
@EnabledIfEnvironmentVariable(named = "STAYGRID_DB_TEST", matches = "true")
class ReservationExtrasDatabaseTest {
    @Autowired JdbcTemplate db;
    @Autowired ReservationService reservations;
    @Autowired OptionFacilityService extras;

    @Test void roomOptionAndFacilityAmountsAreStoredTogether() {
        String tag = UUID.randomUUID().toString();
        var in = LocalDate.now(ZoneId.of("Asia/Seoul")).plusDays(2);
        var out = in.plusDays(2);
        db.update("INSERT INTO manager(name,login_id,password) VALUES (?,?,?)", "테스트",tag,"not-a-login-hash");
        int manager = db.queryForObject("SELECT manager_id FROM manager WHERE login_id=?",Integer.class,tag);
        db.update("INSERT INTO hotel(manager_id,hotel_name,region,address) VALUES (?,?,?,?)",manager,tag,"서울","테스트 주소");
        int hotel = db.queryForObject("SELECT hotel_id FROM hotel WHERE manager_id=?",Integer.class,manager);
        db.update("INSERT INTO member(name,phone,email,password) VALUES (?,?,?,?)","테스트","01000000000",tag+"@example.com","not-a-login-hash");
        int member = db.queryForObject("SELECT member_id FROM member WHERE email=?",Integer.class,tag+"@example.com");
        db.update("INSERT INTO room_type(hotel_id,type_name,area,base_capacity,max_capacity,bed_type,base_price,description) VALUES (?,'테스트',20,1,2,'싱글',100000,'테스트')",hotel);
        int type = db.queryForObject("SELECT room_type_id FROM room_type WHERE hotel_id=?",Integer.class,hotel);
        db.update("INSERT INTO room(room_type_id,room_number) VALUES (?,'101')",type);
        int room = db.queryForObject("SELECT room_id FROM room WHERE room_type_id=?",Integer.class,type);
        db.update("INSERT INTO room_date(stay_date,room_id) VALUES (?,?),(?,?)",in,room,in.plusDays(1),room);
        extras.createOption(manager,hotel,new OptionInput("조식",BigDecimal.valueOf(15000),"테스트"));
        extras.createFacility(manager,hotel,new FacilityInput("수영장",BigDecimal.valueOf(10000),"09:00~20:00"));
        int option = extras.options(hotel).get(0).optionId();
        int facility = extras.facilities(hotel).get(0).facilityId();
        var req = new ReservationRequest(hotel,in,out,List.of(new ReservationRequest.RoomSelection(type,2,1)),
            List.of(new OptionChoice(option,2)),List.of(new FacilityUsageInput(facility,in.atTime(12,0),2)));
        var r = reservations.create(member,req);
        int id = r.reservationId();
        assertEquals(0,BigDecimal.valueOf(250000).compareTo(r.totalAmount()));
        assertEquals(0,BigDecimal.valueOf(250000).compareTo(reservations.paymentAmount(member,id)));
        assertEquals(1,extras.optionsOfMember(member,id).size());
        var usages = extras.usagesOfMember(member,id);
        assertEquals(1,usages.size());
        assertEquals(2,db.queryForObject("SELECT COUNT(*) FROM room_date WHERE room_id=? AND reservation_room_id IS NOT NULL",Integer.class,room));
        extras.removeFacilityUsageByMember(member,id,usages.get(0).usageId());
        assertEquals(0,BigDecimal.valueOf(230000).compareTo(reservations.paymentAmount(member,id)));
        extras.changeOptionsByMember(member,id,List.of());
        assertEquals(0,BigDecimal.valueOf(200000).compareTo(reservations.paymentAmount(member,id)));
        // 취소 후에는 옵션 추가를 허용하지 않는다.
        reservations.cancel(member,id,"테스트");
        assertThrows(ResponseStatusException.class,()->extras.changeOptionsByMember(member,id,List.of(new OptionChoice(option,1))));
    }
}
