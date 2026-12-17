-- StayGrid local development only. Run after all 15 tables exist.
-- Demo manager: staygrid_demo_manager / StayGridTest123! (never use in production)
-- Existing rows are preserved; sequential re-runs avoid duplicate seed rows.
USE staygrid_test;
SET NAMES utf8mb4;
START TRANSACTION;

INSERT INTO manager (name, login_id, password)
SELECT '테스트 관리자', 'staygrid_demo_manager', '23uBdlL1OBHhoBOv8rBzoQ==$hMrsdC88Xw0o6kAPD/AWdQfV0iutqxtL/6gymjs7PwQ='
WHERE NOT EXISTS (SELECT 1 FROM manager WHERE login_id = 'staygrid_demo_manager');
SET @demo_manager = (SELECT manager_id FROM manager WHERE login_id = 'staygrid_demo_manager');

INSERT INTO hotel (manager_id, hotel_name, region, address)
SELECT @demo_manager, '스테이그리드 서울 호텔', '서울', '서울특별시 중구 (테스트용 가상 주소)'
WHERE NOT EXISTS (SELECT 1 FROM hotel WHERE manager_id = @demo_manager AND hotel_name = '스테이그리드 서울 호텔');
SET @demo_hotel = (SELECT MIN(hotel_id) FROM hotel WHERE manager_id = @demo_manager AND hotel_name = '스테이그리드 서울 호텔');

INSERT INTO room_type (hotel_id, type_name, area, base_capacity, max_capacity, bed_type, base_price, description)
SELECT @demo_hotel, '스탠다드룸', 25.0, 2, 2, '더블', 100000, '예약 테스트용 스탠다드룸'
WHERE NOT EXISTS (SELECT 1 FROM room_type WHERE hotel_id = @demo_hotel AND type_name = '스탠다드룸');
INSERT INTO room_type (hotel_id, type_name, area, base_capacity, max_capacity, bed_type, base_price, description)
SELECT @demo_hotel, '디럭스룸', 35.0, 2, 3, '퀸', 150000, '예약 테스트용 디럭스룸'
WHERE NOT EXISTS (SELECT 1 FROM room_type WHERE hotel_id = @demo_hotel AND type_name = '디럭스룸');
SET @demo_standard = (SELECT MIN(room_type_id) FROM room_type WHERE hotel_id = @demo_hotel AND type_name = '스탠다드룸');
SET @demo_deluxe = (SELECT MIN(room_type_id) FROM room_type WHERE hotel_id = @demo_hotel AND type_name = '디럭스룸');

INSERT INTO room (room_type_id, room_number)
SELECT @demo_standard, n.room_number FROM (SELECT '101' AS room_number UNION ALL SELECT '102' UNION ALL SELECT '103') n
WHERE NOT EXISTS (SELECT 1 FROM room r WHERE r.room_type_id = @demo_standard AND r.room_number = n.room_number);
INSERT INTO room (room_type_id, room_number)
SELECT @demo_deluxe, n.room_number FROM (SELECT '201' AS room_number UNION ALL SELECT '202') n
WHERE NOT EXISTS (SELECT 1 FROM room r WHERE r.room_type_id = @demo_deluxe AND r.room_number = n.room_number);
COMMIT;

-- Actual IDs (do not assume they are 1).
SELECT @demo_hotel AS hotel_id, @demo_standard AS standard_room_type_id, @demo_deluxe AS deluxe_room_type_id;
SELECT r.room_id, r.room_number, t.type_name, t.base_price
FROM room r JOIN room_type t ON r.room_type_id = t.room_type_id
WHERE t.hotel_id = @demo_hotel ORDER BY r.room_number;
-- Restart Spring Boot to let RoomDateScheduler populate room_date.
