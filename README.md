# StayGrid 호텔 예약 및 객실 관리 시스템

데이터베이스설계 6조의 통합 개발 브랜치는 `develop`이다. Java 17 이상과 MySQL 8.0을 사용한다.

## 새 개발 환경에서 실행하기

1. 기존 데이터가 없는 별도 MySQL 인스턴스를 준비한다. 프로젝트 루트에서 아래 PowerShell 명령으로 서버 위치를 확인한다. 포트 43861은 예시이며 실제 테스트 포트로 바꾼다.

   ```powershell
   $port = 43861
   mysql --no-defaults -h 127.0.0.1 -P $port -u root -p -e "SELECT @@port, @@datadir; SHOW DATABASES;"
   ```

2. `staygrid_test`가 없는 것을 확인한 뒤 아래 명령을 한 번 실행한다. MySQL 클라이언트가 PATH에 있어야 한다. 오류가 나면 중단하고 원인을 확인한다. 기존 스키마에 재실행하거나 `--force`를 사용하지 않는다.

   ```powershell
   Get-Content -Raw database/init.sql | mysql --no-defaults --default-character-set=utf8mb4 -h 127.0.0.1 -P $port -u root -p
   ```

   [init.sql](database/init.sql)은 회원·호텔 → 예약 → 객실·결제 → 예약객실의 객실 외래키 → 옵션·시설 → 리뷰 순으로 15개 테이블을 만든다. 초기 데이터는 포함하지 않는다.

3. 해당 서버에서 로컬 접속용 `staygrid_user` 계정을 준비하고 `staygrid_test.*`에 SELECT, INSERT, UPDATE, DELETE 권한을 준다. 현재 터미널에 `DB_PASSWORD`를 환경변수로 설정한다. 비밀번호는 저장소에 기록하지 않는다.

4. 아래 명령으로 실행하고 [첫 화면](http://127.0.0.1:8080/)을 연다. Windows에서는 Maven Wrapper를 사용한다.

   ```powershell
   $env:SPRING_DATASOURCE_URL = "jdbc:mysql://127.0.0.1:${port}/staygrid_test?serverTimezone=Asia/Seoul&characterEncoding=UTF-8"
   .\mvnw.cmd spring-boot:run "-Dspring-boot.run.arguments=--server.address=127.0.0.1"
   ```

## 팀 연동 현황

- [회원·호텔·관리자·공지·리뷰 API와 초기 관리자 설정](MEMBER_HOTEL_INTEGRATION.md)
- [객실 검색·점유·가상 결제 API](ROOM_PAYMENT_INTEGRATION.md)
- [고객 예약 API](RESERVATION_INTEGRATION.md)
- [고객 웹 연동](WEB_INTEGRATION.md) 및 [웹 화면 확장](WEB_UI_PHASE2.md)
- [관리자 예약 관리·검색·통계 및 테스트](ADMIN_RESERVATION_INTEGRATION.md) (최신 관리자 예약 연동 설명)
- 고객 예약 생성·조회·결제·취소, 관리자 예약 목록·상세·이용완료, 호텔별 운영 통계 코드가 포함되어 있다.
- [추가옵션·부대시설 API](OPTION_FACILITY_INTEGRATION.md) 및 [예약·결제·웹 최종 연동](OPTION_FACILITY_WEB_INTEGRATION.md): 관리자 등록·수정·삭제, 고객 선택·변경·조회, 금액 반영 코드가 포함되어 있다. 결제 전까지만 변경할 수 있다. 회원 프로필 수정과 객실 변경 기능은 이번 연동 범위에서 제외한다.
- 객실 관리 API의 서버 측 권한 검증 완료 전에는 로컬 테스트용으로만 실행한다. 웹에서 변경 버튼은 비활성화되어 있지만 서버의 권한 검사를 대체하지 않는다.

## 로컬 시연 (기존 3306 포트의 DB를 이용하는 경우)

이미 `staygrid_test`와 `staygrid_user`가 설정되어 있다면 SQL을 다시 실행하지 않는다. 새 DB에 시연 데이터를 추가하려면 `database/seed.sql`을 선택적으로 실행한다. 샘플 계정은 테스트 전용이다. 고객 계정은 회원가입 화면에서 생성하거나 기존 테스트 계정을 이용한다.

```powershell
$env:DB_PASSWORD = "본인의 DB 비밀번호"
.\mvnw.cmd "-Dtest=ReservationServiceTest,PaymentServiceTest,ManagedReservationServiceTest" test
.\mvnw.cmd spring-boot:run
```

- 고객: http://localhost:8080/
- 관리자: http://localhost:8080/admin-login.html
- 실제 MySQL 테스트는 별도의 테스트 DB에서 `ADMIN_RESERVATION_INTEGRATION.md`의 절차에 따라 실행한다.
- `target/`은 Maven 빌드 결과물이므로 Git에 올리지 않는다. `.gitignore`에 이미 등록되어 있다.

새 관리자 기능 및 옵션·시설 통합은 로컬 빌드와 실제 DB 검증이 필요하다.

## 예약·결제 상태 코드

DB/API는 예약 P/R/I/F/C, 결제 P/S/F/R을 사용한다. 기존 한글 상태 DB의 변환 방법은 [STATUS_COMPATIBILITY.md](STATUS_COMPATIBILITY.md)를 참고한다.
