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

## 최종 테이블 정의서 적용 안내

예약 상태, 결제 상태, 결제 수단은 대문자 한 글자로 저장한다. 기존 한글 값이 있는 DB에는 초기화 SQL을 다시 실행하지 않는다. 백업 후 별도 복사본에서 값 변환과 컬럼 변경을 검증한 뒤 새 버전을 연결한다.

| 항목 | 허용 코드 |
| --- | --- |
| reservation.status | P 대기 · R 확정 · I 이용중 · F 이용완료 · C 취소 |
| payment.status | P 대기 · S 결제완료 · F 결제실패 · R 환불완료 |
| payment.payment_method | C 카드 · E 간편결제 · T 계좌이체 |

## 팀 연동 현황

- [회원·호텔·관리자·공지·리뷰 API와 초기 관리자 설정](MEMBER_HOTEL_INTEGRATION.md)
- [객실 검색·점유·가상 결제 API](ROOM_PAYMENT_INTEGRATION.md)
- 예약 및 옵션·시설은 테이블만 포함한다. 예약 생성·완료 처리, 옵션 및 시설 API, 웹 로그인·공지·리뷰 연동이 남아 있다. 객실 관리와 결제 API의 세션 권한 연결 전에는 로컬에서만 실행한다.
- 별도 포트에서 테스트할 때는 3306번을 직접 사용하는 `RoomDatabaseTest`를 제외한다. 위와 같은 DB 환경에서 `.\mvnw.cmd "-Dtest=HotelApplicationTests,RoomSearchSqlTest,PaymentServiceTest" package`를 실행한다.
