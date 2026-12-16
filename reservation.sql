USE staygrid_test;

-- 1. 예약 테이블
CREATE TABLE reservation (
    reservation_id INT AUTO_INCREMENT PRIMARY KEY,
    member_id INT NOT NULL,
    hotel_id INT NOT NULL,
    check_in_date DATE NOT NULL,
    check_out_date DATE NOT NULL,
    total_amount DECIMAL(12,0) NOT NULL,
    status CHAR(1) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    cancel_date DATETIME NULL,
    refund_amount DECIMAL(12,0) NULL,
    cancel_reason VARCHAR(200) NULL,

    CONSTRAINT fk_reservation_member FOREIGN KEY (member_id) REFERENCES member(member_id),
    CONSTRAINT fk_reservation_hotel FOREIGN KEY (hotel_id) REFERENCES hotel(hotel_id),

    CONSTRAINT chk_reservation_status CHECK (status IN ('P', 'R', 'I', 'F', 'C')),

    CONSTRAINT chk_reservation_dates
        CHECK (check_out_date > check_in_date),

    CONSTRAINT chk_reservation_total_amount
        CHECK (total_amount >= 0),

    CONSTRAINT chk_reservation_refund_amount
        CHECK (refund_amount >= 0),

    INDEX idx_reservation_member_check_in (member_id, check_in_date),
    INDEX idx_reservation_hotel_check_in (hotel_id, check_in_date)
);

-- 2. 예약객실 테이블
CREATE TABLE reservation_room (
    reservation_room_id INT AUTO_INCREMENT PRIMARY KEY,
    reservation_id INT NOT NULL,
    room_id INT NOT NULL,
    guest_count INT NOT NULL,
    unit_price DECIMAL(10,0) NOT NULL,
    room_amount DECIMAL(12,0) NOT NULL,

    CONSTRAINT fk_reservation_room_reservation
        FOREIGN KEY (reservation_id)
        REFERENCES reservation(reservation_id),

    CONSTRAINT chk_reservation_room_guest_count
        CHECK (guest_count >= 1),

    CONSTRAINT chk_reservation_room_unit_price
        CHECK (unit_price >= 0),

    CONSTRAINT chk_reservation_room_amount
        CHECK (room_amount >= 0),

    INDEX idx_reservation_room_search (reservation_id, room_id)
);
