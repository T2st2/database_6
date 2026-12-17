# 추가옵션·예약추가옵션·부대시설·부대시설이용 연동

## 구성

- 테이블: [04_extra_options.sql](database/04_extra_options.sql) (`extra_option`, `reservation_extra_option`, `facility`, `facility_usage`)
- 서비스: `service/OptionFacilityService.java`
- API: `controller/OptionFacilityController.java`

다른 API와 같이 `JdbcTemplate`, 세션의 `memberId`·`managerId`, `AccountController`의 공통 검사(`requireAccount`, `required`)를 사용한다.

## API

| 메서드 | 경로 | 요청 JSON 또는 세션 |
| --- | --- | --- |
| GET | /api/hotels/{hotelId}/options | 공개 |
| GET | /api/hotels/{hotelId}/facilities | 공개 |
| POST | /api/manager/hotels/{hotelId}/options | 관리자 세션, optionName, optionPrice, 선택 description |
| PUT | /api/manager/hotels/{hotelId}/options/{optionId} | 관리자 세션, optionName, optionPrice, 선택 description |
| DELETE | /api/manager/hotels/{hotelId}/options/{optionId} | 관리자 세션 |
| POST | /api/manager/hotels/{hotelId}/facilities | 관리자 세션, facilityName, usageFee, operatingHours |
| PUT | /api/manager/hotels/{hotelId}/facilities/{facilityId} | 관리자 세션, facilityName, usageFee, operatingHours |
| DELETE | /api/manager/hotels/{hotelId}/facilities/{facilityId} | 관리자 세션 |
| GET | /api/manager/hotels/{hotelId}/reservation-options | 관리자 세션, 담당 호텔의 예약별 옵션 현황 |
| GET | /api/manager/hotels/{hotelId}/facility-usages | 관리자 세션, 담당 호텔의 시설 이용 현황 |
| GET | /api/reservations/{reservationId}/options | 회원 세션, 본인 예약 |
| PUT | /api/reservations/{reservationId}/options | 회원 세션, `[{"optionId":1,"quantity":2}]` 형태의 배열 |
| GET | /api/reservations/{reservationId}/facility-usages | 회원 세션, 본인 예약 |
| POST | /api/reservations/{reservationId}/facility-usages | 회원 세션, facilityId, usageDatetime(`2026-12-21T10:00:00`), quantity |
| DELETE | /api/reservations/{reservationId}/facility-usages/{usageId} | 회원 세션 |

등록은 201, 수정·삭제는 204를 반환한다. 옵션 선택 PUT은 바뀐 뒤의 옵션 목록, 시설 이용 POST는 바뀐 뒤의 이용 목록을 JSON으로 반환한다. 금액(optionPrice, usageFee)은 0 이상의 정수이며 0원은 무료다.

## 금액 계산 규칙

- 적용단가(`unit_price`)는 선택 시점의 옵션가격·이용요금을 복사한다. 나중에 관리자가 가격을 바꿔도 이미 저장된 예약 금액은 바뀌지 않는다.
- 옵션금액·이용금액 = 수량 × 적용단가. 클라이언트가 보낸 금액은 쓰지 않고 서버가 DB 가격으로 계산한다.
- 예약 총금액(`reservation.total_amount`) = 객실 금액 + 옵션 금액 합계 + 부대시설 이용 금액 합계. 옵션·시설이 바뀌면 같은 트랜잭션에서 총금액을 함께 고친다.
- 옵션 PUT은 선택 목록 전체를 바꾼다. 빈 배열 `[]`이면 옵션을 모두 취소한다. 같은 옵션을 두 번 보내면 400이다.

## 3번(예약) 담당자와 연결

예약 서비스의 `@Transactional` 예약 생성 메서드 안에서 아래 순서로 호출하면 된다.

1. `reservation`을 객실 금액 합계로 INSERT하고 예약객실을 저장한다.
2. `optionFacilityService.applyOptions(reservationId, List.of(new OptionChoice(optionId, quantity), ...))`
3. 예약 화면에서 시설 이용을 함께 고른 경우 `optionFacilityService.applyFacilityUsage(reservationId, new FacilityUsageInput(facilityId, usageDatetime, quantity))`
4. 2·3번이 `reservation.total_amount`를 직접 늘리므로 예약 서비스에서 옵션 금액을 따로 더하지 않는다. 결제 화면은 이 총금액을 그대로 사용한다.

두 메서드는 예약 행을 `SELECT ... FOR UPDATE`로 잠그고, 예약한 호텔의 옵션·시설만 저장한다. 회원 권한과 예약 상태 확인은 호출한 쪽 책임이다. 예외가 나면 삼키지 말고 그대로 던져야 예약 전체가 롤백된다.

## 변경 제한

| 상황 | 실제 HTTP 응답 |
| --- | --- |
| 로그인 없음 | 401 |
| 다른 관리자의 호텔·옵션·시설, 다른 회원의 예약 | 404 |
| 가격 음수·소수, 이름 누락, 수량 1~99 범위 밖, 다른 호텔의 옵션·시설, 숙박 기간 밖 이용일시 | 400 |
| 예약 status가 P(예약대기)가 아니거나, 결제 status가 P(결제대기)·S(결제완료)·R(환불완료)인 예약의 옵션·시설 변경 | 409 |
| 예약에서 쓰인 옵션, 이용 내역이 있는 시설 삭제 | 409 (삭제 대신 수정) |

결제가 끝난 뒤 금액이 바뀌면 결제 금액과 총금액이 어긋나므로 회원 API에서는 결제 전까지만 변경을 허용한다. 상태값은 테이블 정의서의 CHAR(1) 코드를 따른다. 예약은 P(예약대기)·R(예약확정)·I(이용중)·F(이용완료)·C(예약취소), 결제는 P(결제대기)·S(결제완료)·F(결제실패)·R(환불완료)다. 예약 코드는 애플리케이션 속성 `staygrid.reservation.cancelled-status`(기본 `C`)와 `staygrid.reservation.completed-status`(기본 `F`)로 바꿀 수 있다. `HotelInfoController`도 `completed-status` 속성을 쓰므로, 통합본은 기본값을 F/C로 맞췄다. 별도 설정이 있다면 F/C로 통일한다. 시설 이용일시는 체크인일부터 체크아웃일(당일 포함) 사이만 허용한다.

## 화면 연결 (booking.html)

booking.html의 옵션·부대시설은 통합본에서 실제 API와 연결한다. `GET /api/hotels/{hotelId}/options`, `GET /api/hotels/{hotelId}/facilities`로 목록을 그리고, `data-price` 대신 응답의 optionId를 select에 담아 예약 생성 요청에 함께 보낸다. 화면의 합계는 표시용이며 실제 금액은 서버가 계산한다.

## 검증 범위 (2026-12-16)

Maven 저장소에 접근할 수 없는 환경이라 Spring Boot 빌드는 하지 못했다. 새 클래스는 Spring·Jakarta 타입을 대신하는 최소 클래스와 함께 javac로 컴파일했고, `database/init.sql`로 만든 15개 테이블(MariaDB)에 실제 JDBC로 34개 시나리오를 실행해 모두 통과했다. 옵션 선택·변경·전체 취소 후 총금액, 시설 이용 등록·취소 후 총금액, 다른 호텔·다른 회원·취소·결제완료 예약 차단, 사용 중인 옵션·시설 삭제 차단, 실패 시 롤백을 확인했다. 통합 후 `.\mvnw.cmd compile`과 실제 HTTP 호출로 한 번 더 확인한다.
