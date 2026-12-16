SET NAMES utf8mb4;

-- 다시 실행할 때를 위해 자식 테이블부터 삭제
DROP TABLE IF EXISTS facility_usage;
DROP TABLE IF EXISTS facility;
DROP TABLE IF EXISTS reservation_extra_option;
DROP TABLE IF EXISTS extra_option;

-- 11. 추가옵션 (extra_option)
CREATE TABLE extra_option (
    option_id      INT            NOT NULL AUTO_INCREMENT  COMMENT '옵션번호 : 추가옵션 일련번호',
    hotel_id       INT            NOT NULL                 COMMENT '호텔번호 : 옵션을 제공하는 호텔 번호',
    option_name    VARCHAR(100)   NOT NULL                 COMMENT '옵션명 : 추가옵션 이름',
    option_price   DECIMAL(10,0)  NOT NULL                 COMMENT '옵션가격 : 추가옵션 기본 가격(원)',
    description    VARCHAR(500)   NULL                     COMMENT '설명 : 추가옵션에 대한 설명',

    CONSTRAINT pk_extra_option        PRIMARY KEY (option_id),
    CONSTRAINT fk_extra_option_hotel  FOREIGN KEY (hotel_id)
                                      REFERENCES hotel (hotel_id),
    CONSTRAINT ck_extra_option_price  CHECK (option_price >= 0),
    INDEX idx_extra_option_hotel (hotel_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '추가옵션';


-- 12. 예약추가옵션 (reservation_extra_option)
CREATE TABLE reservation_extra_option (
    reservation_option_id  INT            NOT NULL AUTO_INCREMENT  COMMENT '예약옵션번호 : 예약옵션 일련번호',
    reservation_id         INT            NOT NULL                 COMMENT '예약번호 : 예약 일련번호',
    option_id              INT            NOT NULL                 COMMENT '옵션번호 : 옵션 일련번호',
    quantity               INT            NOT NULL                 COMMENT '수량 : 선택한 개수',
    unit_price             DECIMAL(10,0)  NOT NULL                 COMMENT '적용단가 : 각 옵션의 적용 단가',
    option_amount          DECIMAL(12,0)  NOT NULL                 COMMENT '옵션금액 : 각 옵션의 금액',

    CONSTRAINT pk_reservation_extra_option   PRIMARY KEY (reservation_option_id),
    CONSTRAINT fk_res_option_reservation     FOREIGN KEY (reservation_id)
                                             REFERENCES reservation (reservation_id),
    CONSTRAINT fk_res_option_extra_option    FOREIGN KEY (option_id)
                                             REFERENCES extra_option (option_id),
    CONSTRAINT ck_res_option_quantity    CHECK (quantity >= 1),
    CONSTRAINT ck_res_option_unit_price  CHECK (unit_price >= 0),
    CONSTRAINT ck_res_option_amount      CHECK (option_amount >= 0),
    INDEX idx_res_option_reservation (reservation_id),
    INDEX idx_res_option_option      (option_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '예약추가옵션';


-- 14. 부대시설 (facility)
CREATE TABLE facility (
    facility_id      INT            NOT NULL AUTO_INCREMENT  COMMENT '시설번호 : 부대시설 일련번호',
    hotel_id         INT            NOT NULL                 COMMENT '호텔번호 : 시설이 속한 호텔 일련번호',
    facility_name    VARCHAR(100)   NOT NULL                 COMMENT '시설명 : 부대시설 이름',
    usage_fee        DECIMAL(10,0)  NOT NULL                 COMMENT '이용요금 : 0원은 무료 이용',
    operating_hours  VARCHAR(100)   NOT NULL                 COMMENT '운영시간 : "09:00~22:00" 형식',

    CONSTRAINT pk_facility        PRIMARY KEY (facility_id),
    CONSTRAINT fk_facility_hotel  FOREIGN KEY (hotel_id)
                                  REFERENCES hotel (hotel_id),
    CONSTRAINT ck_facility_fee    CHECK (usage_fee >= 0),
    INDEX idx_facility_hotel (hotel_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '부대시설';


-- 15. 부대시설이용 (facility_usage)
CREATE TABLE facility_usage (
    usage_id          INT            NOT NULL AUTO_INCREMENT  COMMENT '이용번호 : 부대시설 이용내역 일련번호',
    reservation_id    INT            NOT NULL                 COMMENT '예약번호 : 이용한 회원의 예약번호',
    facility_id       INT            NOT NULL                 COMMENT '시설번호 : 이용한 부대시설 번호',
    usage_datetime    DATETIME       NOT NULL                 COMMENT '이용일시 : 부대시설 이용 일시',
    quantity          INT            NOT NULL                 COMMENT '수량 : 부대시설 이용 수량',
    unit_price        DECIMAL(10,0)  NOT NULL                 COMMENT '적용단가 : 이용 시점에 적용된 단가',
    usage_amount      DECIMAL(12,0)  NOT NULL                 COMMENT '이용금액 : 부대시설 이용 총금액',

    CONSTRAINT pk_facility_usage              PRIMARY KEY (usage_id),
    CONSTRAINT fk_facility_usage_reservation  FOREIGN KEY (reservation_id)
                                              REFERENCES reservation (reservation_id),
    CONSTRAINT fk_facility_usage_facility     FOREIGN KEY (facility_id)
                                              REFERENCES facility (facility_id),
    CONSTRAINT ck_facility_usage_quantity     CHECK (quantity >= 1),
    CONSTRAINT ck_facility_usage_unit_price   CHECK (unit_price >= 0),
    CONSTRAINT ck_facility_usage_amount       CHECK (usage_amount >= 0),
    INDEX idx_facility_usage_reservation (reservation_id),
    INDEX idx_facility_usage_facility    (facility_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '부대시설이용';
