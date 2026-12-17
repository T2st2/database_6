# 옵션·부대시설 통합 (예약/결제/웹)

## 적용
상태 코드 마이그레이션 완료 DB를 그대로 사용한다. 테이블 구조 변경은 없다. `init.sql`, 마이그레이션, `seed.sql`을 다시 실행하지 않는다. 서버를 종료하고 변경 파일을 덮어쓴 뒤 다음 명령으로 실행한다.

```powershell
$env:DB_PASSWORD = "본인의 DB 비밀번호"
.\mvnw.cmd "-Dtest=ReservationServiceTest,PaymentServiceTest,ManagedReservationServiceTest" test
.\mvnw.cmd spring-boot:run
```

## 연동 규칙
- 예약 생성 JSON에 `options: [{optionId,quantity}]`, `facilityUsages: [{facilityId,usageDatetime,quantity}]`를 추가한다. 생략 또는 빈 배열은 기존 객실 전용 예약과 동일하다. 시설 일시는 `yyyy-MM-ddTHH:mm:ss` 형식이다.
- 예약 생성은 객실 배정/날짜 점유/옵션/시설 저장을 동일한 Spring 트랜잭션에서 처리한다. 실패는 예외로 전달한다. 팀원 서비스가 실제 DB 가격을 적용해 총액을 갱신하므로 예약 서비스가 다시 더하지 않는다.
- 결제 화면은 이미 저장된 `reservation.total_amount`를 조회한다. 결제 중 또는 결제 완료 후 옵션과 시설의 변경은 막는다. 결제 실패 상태의 재시도는 기존 결제 서비스에서 최신 금액을 사용한다.
- 옵션 전체 변경은 현재 가격으로 재계산한다. 옵션·시설 가격 변경 자체는 이미 저장된 적용단가를 바꾸지 않는다.
- 시설 이용일시는 체크인~체크아웃 날짜(당일 포함)로 제한한다. 운영시간은 안내용 텍스트이며 시간대별 수용량, 운영시간 자동 검증, 결제 후 별도 추가결제는 구현 범위 밖이다.
- 취소 예약의 옵션 및 시설 행은 이력으로 남으며 관리자 조회는 예약 상태도 표시한다. 이미 사용된 옵션/시설의 삭제는 외래키 정책에 따라 거부한다.

## 시연
1. 관리자 로그인 후 추가옵션 관리에서 조식 15,000원, 부대시설 관리에서 수영장 10,000원(09:00~20:00)을 등록한다. 기존 항목이 있다면 재등록할 필요 없다.
2. 고객 로그인 후 스탠다드룸 2박(200,000원), 조식 2개, 수영장 이용 2개를 선택한다. 시설 일시는 숙박 기간 내로 설정한다.
3. 예약 신청 화면 예상 총액 250,000원 및 결제 화면의 서버 확정금액을 확인한다. 결제 전 예약 상세에서 옵션 변경, 시설 이용 신청/취소 가능 여부를 확인한다.
4. 결제 후 예약 상세의 옵션/시설 내역과 관리자 화면의 예약별 옵션 및 시설 이용 목록을 확인한다. 결제 후에는 변경할 수 없다.
5. 필요 시 취소 후 환불과 예약 상태 C를 확인한다.

```sql
USE staygrid_test;
SELECT * FROM extra_option;
SELECT * FROM facility;
SELECT * FROM reservation_extra_option;
SELECT * FROM facility_usage;
SELECT reservation_id, total_amount, status FROM reservation;
SELECT reservation_id, payment_amount, status FROM payment;
```

## 검증
추가 단위 테스트와 선택 MySQL 연동 테스트 `ReservationExtrasDatabaseTest`를 포함했다. 실제 DB 테스트는 별도 테스트 DB에서만 `$env:STAYGRID_DB_TEST = "true"` 설정 후 ` .\mvnw.cmd "-Dtest=ReservationExtrasDatabaseTest" test`로 실행한다(테스트의 데이터 변경은 롤백). JavaScript 구문 및 HTML 내부 링크 검사는 통과했다. Maven 배포 파일 다운로드와 브라우저 접근이 제한되어 실제 Java 컴파일, Spring Boot/MySQL 통합 테스트, 브라우저 클릭 테스트는 미완료다. 기존 회원 프로필/객실 관리 정리 패치는 이번 변경 범위에 포함하지 않았다.
