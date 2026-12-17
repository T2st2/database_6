# 예약 백엔드 연동 (3번 담당)

## 적용 방법

원본 StayGrid를 기준으로 Java 8개 파일을 추가하고 PaymentController.java와 RoomPaymentErrors.java를 수정했다. database/init.sql의 SOURCE 경로 3개도 수정했다. 기존 테이블 정의와 RoomService, PaymentService, HTML/CSS/JS는 변경하지 않았다. 예약과 객실·결제 서비스를 동일 DataSource의 트랜잭션으로 통합한다.

- 전체 ZIP은 별도 폴더에 풀어서 실행하거나, 변경분 ZIP의 내용을 기존 프로젝트 루트에 덮어쓴다. 팀원 작업과 충돌하면 Git diff로 먼저 확인한다.
- 새 DB에만 MySQL 명령줄로 프로젝트 루트에서 `mysql --default-character-set=utf8mb4 -u root -p < database/init.sql` 실행. PowerShell은 `<`를 지원하지 않으므로 CMD 또는 MySQL 클라이언트의 `SOURCE database/init.sql` 사용. 이미 존재하는 DB는 재생성하지 말고 `SHOW TABLES` 및 `SHOW CREATE TABLE reservation_room`으로 FK 확인.
- 기존 DB 설정과 README를 참고하고 관리자, 호텔, 객실타입, 실제 객실을 준비한다. 객실 날짜는 기존 스케줄러가 생성한다.

```powershell
$env:DB_PASSWORD = '본인의 DB 비밀번호'
.\mvnw.cmd -Dtest=ReservationServiceTest,PaymentServiceTest test
.\mvnw.cmd spring-boot:run
```

## API

| Method | Path | 권한 및 본문 |
|---|---|---|
| POST | /api/reservations | 회원 세션, hotelId, checkIn, checkOut, rooms 배열 |
| GET | /api/reservations | 회원 본인 목록 |
| GET | /api/reservations/{id} | 회원 본인 상세 |
| POST | /api/reservations/{id}/cancel | 회원 본인, reason |
| POST | /api/manager/reservations/{id}/complete | 해당 호텔 관리자, 체크아웃 날짜 이후 |
| GET | /api/payments/{id}/amount | 회원 본인 결제대기 예약 |
| POST | /api/payments | 회원 본인 결제대기 예약, 기존 결제 요청과 동일 |
| GET | /api/payments/{id} | 회원 본인 결제 내역 |
| GET | /api/payments | 관리자 본인 호텔의 결제 목록 |

예약 생성 JSON 예시 (ID는 실제 DB 값, 날짜는 실행 시점 기준 미래 날짜로 교체):

```json
{
  "hotelId": 1,
  "checkIn": "2026-12-20",
  "checkOut": "2026-12-22",
  "rooms": [
    { "roomTypeId": 1, "guests": 2, "quantity": 1 }
  ]
}
```

회원 ID는 기존 로그인 세션에서 가져온다. 동일 객실타입은 하나의 항목으로 수량을 합친다. guests는 객실당 인원이다. 객실 ID는 서버가 자동 배정한다. 가격은 room_type.base_price × 숙박일수 × 수량으로 산출하며 체크아웃은 점유 대상에서 제외한다. 여러 타입의 합계는 reservation.total_amount에 저장된다. 성공 응답은 201이며 reservationId, status, totalAmount, rooms 등의 필드를 반환한다. 비로그인 401, 타 회원의 예약 404, 잘못된 입력 400, 객실 부족/상태 충돌 409.

## Windows PowerShell API 확인 예시

서버를 실행한 상태에서 별도 PowerShell을 열어 실행한다. 아래는 데이터가 이미 존재한다는 가정이며 신규 이메일, hotelId, roomTypeId를 자신의 DB에 맞춘다. 금액은 예약 결과로부터 얻는다.

```powershell
$base = 'http://localhost:8080'
$body = @{name='예약테스트';phone='01000000000';email='reservation-test@example.com';password='Test1234!'}
Invoke-RestMethod "$base/api/auth/members/signup" -Method Post -ContentType 'application/json' -Body ($body | ConvertTo-Json)
Invoke-RestMethod "$base/api/auth/members/login" -Method Post -ContentType 'application/json' -Body (@{email=$body.email;password=$body.password} | ConvertTo-Json) -SessionVariable session
$in = (Get-Date).AddDays(2).ToString('yyyy-MM-dd')
$out = (Get-Date).AddDays(4).ToString('yyyy-MM-dd')
$r = Invoke-RestMethod "$base/api/reservations" -WebSession $session -Method Post -ContentType 'application/json' -Body (@{hotelId=1;checkIn=$in;checkOut=$out;rooms=@(@{roomTypeId=1;guests=2;quantity=1})} | ConvertTo-Json -Depth 5)
$r | ConvertTo-Json -Depth 5
$id = $r.reservationId
Invoke-RestMethod "$base/api/payments" -WebSession $session -Method Post -ContentType 'application/json' -Body (@{reservationId=$id;paymentAmount=$r.totalAmount;paymentMethod='카드'} | ConvertTo-Json)
Invoke-RestMethod "$base/api/reservations/$id" -WebSession $session
Invoke-RestMethod "$base/api/reservations/$id/cancel" -WebSession $session -Method Post -ContentType 'application/json' -Body (@{reason='일정 변경'} | ConvertTo-Json)
Invoke-RestMethod "$base/api/payments/$id" -WebSession $session
```

DB 확인 (id를 실제 예약번호로 교체):

```sql
USE staygrid_test;
SELECT * FROM reservation;
SELECT * FROM reservation_room;
SELECT * FROM payment;
SELECT * FROM room_date WHERE reservation_room_id IS NOT NULL;
```

예약 직후에는 reservation/예약객실이 저장되고 room_date가 점유된다. 결제 성공 후 예약확정, 취소 후 예약취소/환불완료 및 해당 날짜 점유 해제가 기대 결과다. 결제 실패는 결제대기를 유지한다. 회원을 달리하여 상세 조회/결제/취소가 거부되는지, 한 객실에 동시 예약 시 하나만 성공하는지 실제 DB에서 추가로 검증해야 한다.

## 이번 구현의 정책 및 남은 사항

- 과제용 임시 정책: 체크인 당일까지 확정 예약 취소 가능, 결제 완료 시 전액 환불, 미결제 취소는 0원. 과거 체크인의 미결제 예약도 수동 취소 가능. 실제 팀 환불 정책은 별도 합의 필요.
- 예약 가능 기간: 서울 기준 오늘부터 1년 이내, 최대 객실 100개. 같은 타입은 한 항목으로 수량을 합친다.
- 이용완료는 자동 전환하지 않고 해당 호텔 관리자가 체크아웃 날짜부터 API로 처리한다. 리뷰 코드의 완료 상태 F(이용완료)와 일치한다.
- 결제대기 예약은 취소 전까지 점유 유지. 자동 만료/중복 요청 방지 키는 아직 없으며 이후 생성시각 컬럼 등으로 개선 권장.
- 추가옵션/부대시설 가격과 저장 로직, 로그인/예약 웹 연동, 관리자 예약 목록 UI, 시연용 초기 데이터는 이번 변경 범위 밖이다. 결제 API에 세션 권한을 적용했으므로 기존 결제 화면도 먼저 로그인 세션이 필요하다. 다른 객실 관리 API의 관리자 접근 제어는 이번 변경에서 다루지 않았다.
- 기존 DB는 STATUS_COMPATIBILITY.md의 마이그레이션 절차를 먼저 실행한다.
- ReservationServiceTest는 Mockito 단위 테스트 7개를 추가했다. 작업 환경에서는 Maven Wrapper 배포 파일 다운로드 실패로 컴파일/테스트 및 MySQL 실행 검증을 완료하지 못했다. 실제 동시성 및 트랜잭션 롤백 테스트는 별도로 필요하다.
