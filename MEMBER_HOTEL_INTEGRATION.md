# 회원·호텔·관리자·공지사항·리뷰 연동

## MySQL 테이블 생성 순서

각 SQL이 `USE staygrid_test`를 실행한다. 기존 DB와 분리한 새 MySQL 인스턴스에서 `CREATE DATABASE staygrid_test CHARACTER SET utf8mb4;`를 실행한 뒤 아래 순서로 적용한다. 클라이언트에서 다른 스키마를 선택해도 SQL이 대상 스키마를 다시 지정하므로 접속 포트와 `SELECT @@datadir, @@port;` 결과를 먼저 확인한다.

1. `database/01_member_hotel_admin_notice.sql`
2. 예약 담당 브랜치의 `reservation.sql`
3. `database/02_room_payment.sql` 및 옵션·부대시설 담당 SQL
4. `database/04_review.sql`은 예약 테이블 생성 이후 실행 가능

객실날짜 스케줄러는 서버 시작 시 실행된다. `room_date`가 `reservation_room`을 참조하므로 예약 SQL의 두 테이블을 모두 만든 뒤 객실 SQL을 실행한다. 옵션·부대시설 SQL 없이도 이 문서의 API를 실행할 수 있다.

기존 스키마에 같은 이름의 테이블이 있으면 먼저 `SHOW CREATE TABLE`로 확인하고 팀에서 마이그레이션을 합의한다. 예약 브랜치의 현재 SQL은 `reservation.member_id`와 `reservation.hotel_id`를 컬럼으로 선언한다. 최종 통합 시 각각 `member(member_id)`, `hotel(hotel_id)`를 참조하는 FK를 예약 담당 SQL에 연결한다.

## API

| 메서드 | 경로 | 요청 JSON 또는 세션 |
| --- | --- | --- |
| POST | /api/auth/members/signup | name, phone, email, password |
| POST | /api/auth/members/login | email, password |
| POST | /api/auth/managers/login | loginId, password |
| POST | /api/auth/logout | JSON 빈 객체 |
| GET | /api/hotels | 공개 |
| GET | /api/hotels/{hotelId} | 공개 |
| GET | /api/manager/hotels | 관리자 세션 |
| PUT | /api/manager/hotels/{hotelId} | 관리자 세션, hotelName, region, address |
| GET | /api/hotels/{hotelId}/notices | 공개 |
| POST | /api/manager/hotels/{hotelId}/notices | 관리자 세션, title, content |
| PUT | /api/manager/hotels/{hotelId}/notices/{noticeId} | 관리자 세션, title, content |
| DELETE | /api/manager/hotels/{hotelId}/notices/{noticeId} | 관리자 세션 |
| GET | /api/hotels/{hotelId}/reviews | 공개 |
| POST | /api/reservations/{reservationId}/review | 회원 세션, rating, 선택 content |

로그인은 `id`, `name`을 반환하고 후속 요청은 같은 세션 쿠키를 사용한다. 회원 번호와 관리자 번호는 각각 세션의 `memberId`, `managerId` 속성에 저장된다. 새 로그인 시 세션을 교체한다. 생성은 201, 수정·삭제·로그아웃은 204를 반환한다.

### 웹 연결 시 확인할 응답

Spring Boot가 제공하는 같은 출처의 화면에서는 상대 경로로 호출하면 브라우저가 `JSESSIONID` 쿠키를 관리한다. 회원·관리자 번호를 요청 본문에 보내지 않는다. POST와 PUT에는 `Content-Type: application/json`을 지정한다. 로그아웃에도 `{}`를 보낸다. 201과 204에는 응답 본문이 없으므로 `response.json()`을 호출하지 않는다.

| 상황 | 실제 HTTP 응답 |
| --- | --- |
| 회원·관리자 로그인 성공 | 200 및 `{"id":1,"name":"테스트"}` 형태의 JSON |
| 이메일 중복 / 비밀번호 불일치 | 409 / 401 |
| 다른 관리자 호텔 수정 또는 해당 호텔의 공지 등록·수정·삭제 | 404 |
| 세션 없이 또는 로그아웃 후 리뷰 작성 | 401 |
| 별점 범위 초과 / 타인 예약 또는 미완료 예약 / 중복 리뷰 | 400 / 403 / 409 |

공지 등록 후 목록을 다시 조회해 `noticeId`를 가져온다. 수정·삭제에는 `hotelId`와 `noticeId`가 모두 필요하다.

리뷰는 로그인한 회원의 이용 완료 예약으로 제한한다. 기본 예약 상태 문자열은 `이용완료`이며, 예약 담당 브랜치와 실제 상태명을 맞출 때 애플리케이션 속성 `staygrid.reservation.completed-status`로 변경할 수 있다. 예약 한 건에는 리뷰 한 건을 저장할 수 있다.

관리자와 호텔을 등록할 때는 SQL로 초기 데이터를 만든다. 빌드한 뒤 터미널에서 `java -cp target/classes com.hotel.hotel.service.AccountPasswords`를 실행하면 콘솔에서 비밀번호를 입력받아 저장용 해시를 출력한다. 해시는 `manager.password`에 저장하고 생성된 `manager_id`로 호텔을 연결한다.

### 검증 범위 (2026-12-16)

Spring Boot 4.1.2와 별도 MySQL 8.0.46에서 회원 2명, 관리자 2명, 호텔 2개, 예약 3건으로 HTTP 요청 29건을 검증했다. 객실 1개에 대해 시작 시 객실날짜 365행이 생성됐다. 공지 삭제 후 타 호텔 공지 1건만 남고 리뷰는 본인의 완료 예약에만 1건 저장된 것을 SQL로 확인했다.

`reservation` 브랜치의 `3e1076d`에는 README와 SQL만 있다. 검증용 예약 상태는 직접 입력한 `이용완료`와 `예약확정`이다. 예약 서비스가 실제로 완료 상태를 기록하는 시점과 문자열은 통합 시 확인한다.

테스트용 접속 정보는 프로세스 환경변수 `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, `SPRING_DATASOURCE_PASSWORD`로 지정했다. `RoomDatabaseTest`는 3306번 URL을 직접 지정하므로 별도 포트로 검증할 때 실행 대상에서 제외한다.
