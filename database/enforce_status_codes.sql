-- 기존 DB 전용. migrate_status_codes.sql 결과가 OK이고 모든 값이 영문 코드일 때만 1회 실행.
-- MySQL 8.0.16+ 기준. ALTER TABLE은 암묵적 COMMIT을 수행하므로 먼저 백업.
USE staygrid_test;
ALTER TABLE reservation
    MODIFY COLUMN status CHAR(1) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    ADD CONSTRAINT chk_reservation_status CHECK (status IN ('P','R','I','F','C'));
ALTER TABLE payment
    MODIFY COLUMN status CHAR(1) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    ADD CONSTRAINT chk_payment_status CHECK (status IN ('P','S','F','R'));
SHOW COLUMNS FROM reservation LIKE 'status';
SHOW COLUMNS FROM payment LIKE 'status';
