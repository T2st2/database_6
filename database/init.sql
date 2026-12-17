-- Run once from the project root in a fresh MySQL instance, in batch mode without --force.
CREATE DATABASE staygrid_test CHARACTER SET utf8mb4;
USE staygrid_test;
SOURCE database/01_member_hotel_admin_notice.sql
SOURCE database/03_reservation.sql
SOURCE database/02_room_payment.sql
ALTER TABLE reservation_room
    ADD CONSTRAINT fk_reservation_room_room FOREIGN KEY (room_id) REFERENCES room(room_id);
SOURCE database/04_extra_options.sql
SOURCE database/01_review.sql
SHOW TABLES;
