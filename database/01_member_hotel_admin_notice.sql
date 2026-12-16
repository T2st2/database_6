-- Run before the reservation and room scripts.
USE staygrid_test;

CREATE TABLE member (
    member_id INT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(50) NOT NULL,
    phone VARCHAR(20) NOT NULL,
    email VARCHAR(100) NOT NULL,
    password VARCHAR(255) NOT NULL,
    joined_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_member_email UNIQUE (email)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE manager (
    manager_id INT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(50) NOT NULL,
    login_id VARCHAR(50) NOT NULL,
    password VARCHAR(255) NOT NULL,
    CONSTRAINT uq_manager_login_id UNIQUE (login_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE hotel (
    hotel_id INT AUTO_INCREMENT PRIMARY KEY,
    manager_id INT NOT NULL,
    hotel_name VARCHAR(100) NOT NULL,
    region VARCHAR(50) NOT NULL,
    address VARCHAR(200) NOT NULL,
    INDEX idx_hotel_manager (manager_id),
    INDEX idx_hotel_region (region),
    CONSTRAINT fk_hotel_manager FOREIGN KEY (manager_id) REFERENCES manager (manager_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE notice (
    notice_id INT AUTO_INCREMENT PRIMARY KEY,
    hotel_id INT NOT NULL,
    title VARCHAR(200) NOT NULL,
    content TEXT NOT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_notice_hotel (hotel_id),
    CONSTRAINT fk_notice_hotel FOREIGN KEY (hotel_id) REFERENCES hotel (hotel_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
