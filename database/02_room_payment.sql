USE staygrid_test;

-- 1. 객실타입 테이블
CREATE TABLE room_type (
    room_type_id INT AUTO_INCREMENT PRIMARY KEY,
    hotel_id INT NOT NULL,
    type_name VARCHAR(100) NOT NULL,
    area DECIMAL(5,1) NOT NULL,
    base_capacity INT NOT NULL,
    max_capacity INT NOT NULL,
    bed_type VARCHAR(100) NOT NULL,
    base_price DECIMAL(10,0) NOT NULL,
    description VARCHAR(500) NOT NULL,

    CONSTRAINT fk_room_type_hotel
        FOREIGN KEY (hotel_id)
        REFERENCES hotel(hotel_id),

    CONSTRAINT chk_room_type_capacity
        CHECK (max_capacity >= base_capacity),

    INDEX idx_room_type_search (max_capacity, base_price)
);

-- 2. 객실 테이블
CREATE TABLE room (
    room_id INT AUTO_INCREMENT PRIMARY KEY,
    room_type_id INT NOT NULL,
    room_number VARCHAR(20) NOT NULL,

    CONSTRAINT fk_room_room_type
        FOREIGN KEY (room_type_id)
        REFERENCES room_type(room_type_id),

    INDEX idx_room_type (room_type_id),
    INDEX idx_room_type_number (room_type_id, room_number)
);

-- 3. 객실날짜 테이블
CREATE TABLE room_date (
    stay_date DATE NOT NULL,
    room_id INT NOT NULL,
    reservation_room_id INT NULL,

    PRIMARY KEY (stay_date, room_id),

    CONSTRAINT fk_room_date_room
        FOREIGN KEY (room_id)
        REFERENCES room(room_id),

    CONSTRAINT fk_room_date_reservation_room
        FOREIGN KEY (reservation_room_id)
        REFERENCES reservation_room(reservation_room_id)
);

-- 4. 결제 테이블
CREATE TABLE payment (
    reservation_id INT PRIMARY KEY,
    payment_amount DECIMAL(12,0) NOT NULL,
    payment_method CHAR(1) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    payment_date DATETIME NULL,
    status CHAR(1) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,

    CONSTRAINT fk_payment_reservation
        FOREIGN KEY (reservation_id)
        REFERENCES reservation(reservation_id),

    CONSTRAINT chk_payment_method CHECK (payment_method IN ('C', 'E', 'T')),
    CONSTRAINT chk_payment_status CHECK (status IN ('P', 'S', 'F', 'R')),

    CONSTRAINT chk_payment_amount
        CHECK (payment_amount >= 0)
);