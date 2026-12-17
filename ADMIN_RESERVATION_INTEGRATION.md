# 관리자 예약 관리 및 운영 통계

기준: `StayGrid(1).zip`. 기존 고객 예약·결제 API, SQL 테이블, 다른 팀원 담당 Java 파일은 유지한다.

## 적용 / 실행

변경 ZIP은 `pom.xml`이 있는 기존 프로젝트 폴더에 덮어쓴다. DB 재생성, seed 재실행은 필요 없다. PowerShell에서 기존 DB 비밀번호 환경변수를 설정하고 실행한다.

```powershell
$env:DB_PASSWORD = "본인이 설정한 DB 비밀번호"
.\mvnw.cmd "-Dtest=ReservationServiceTest,PaymentServiceTest,ManagedReservationServiceTest" test
.\mvnw.cmd spring-boot:run
```

- 고객: http://localhost:8080/
- 관리자: http://localhost:8080/admin-login.html
- 예약 관리: http://localhost:8080/admin-reservation.html
- 대시보드: http://localhost:8080/admin.html

## API (관리자 세션 필수)

기본 경로: `/api/manager/hotels/{hotelId}`. 관리자가 담당하지 않는 호텔/예약은 404, 미로그인 또는 일반 회원 세션은 401.

| 방식 | 하위 경로 | 설명 |
|---|---|---|
| GET | `/reservations?status=&keyword=&page=1` | 20개씩 조회. 상태 코드(P/R/I/F/C) 필터, 예약번호 정확 일치 또는 회원명 부분 검색. `items`, `page`, `hasNext` 반환. |
| GET | `/reservations/{reservationId}` | 예약, 배정 객실 및 취소/환불 정보 상세 조회. 기존 ReservationResponse 반환. |
| POST | `/reservations/{reservationId}/complete` | 체크아웃일이 오늘 이전 또는 오늘인 확정 예약만 이용완료로 변경. |
| GET | `/reservation-summary` | 전체 기간 예약/결제 통계 및 한국 시간 기준 당일 운영 현황. |

이전 `/api/manager/reservations/{reservationId}/complete`도 호환성을 위해 유지한다.

## 통계 정의

- 전체 기간: 해당 호텔 예약 전체 및 다섯 가지 상태별 건수.
- 누적 결제액: payment.status가 S(결제완료)/R(환불완료)인 payment_amount 합계. 실패/대기는 제외.
- 누적 환불액: 환불완료 결제에 해당하는 reservation.refund_amount 합계.
- 순결제액: 누적 결제액 - 누적 환불액. 실제 회계상 매출 인식이 아닌 과제용 가상 결제 집계.
- 오늘 체크인 예정·완료: 체크인일이 기준일인 예약확정/이용완료 건수.
- 오늘 객실 점유율: 오늘 room_date에서 reservation_room_id가 있는 객실 수 / 해당 호텔 전체 room 수. 결제대기 점유도 포함하며 실제 투숙 여부는 아니다.

## 로컬 검증 절차

1. 고객으로 로그인해 새 예약을 만들고 결제한다. 관리자 로그인은 별도 브라우저 창/프로필에서 진행한다.
2. 대시보드에서 결제대기/확정 건수 및 결제액 변화 확인. 예약 관리 목록에서 예약번호 또는 회원명 검색, 상태 필터, 상세보기 확인.
3. 미래 체크아웃 예약은 이용 완료 버튼이 나타나지 않고, API 직접 호출도 409인지 확인한다. 이미 종료된 확정 예약이 있다면 완료 버튼을 눌러 상태가 변경되는지 확인한다. 기존 예약 날짜를 DB에서 강제로 변경하지 않는다.
4. 고객의 취소 및 환불 후 관리자 통계의 환불액/순결제액 변화를 확인한다.
5. 관리자 로그아웃 후 일반 회원 세션에서 관리자 API 호출이 401인지, 다른 관리자 담당 호텔이 404인지 확인한다.
6. 별도 테스트 DB에서 아래 선택 테스트를 실행한다. 테스트는 고유 테스트 레코드를 만들고 트랜잭션 롤백하지만 AUTO_INCREMENT 번호는 소비될 수 있다.

```powershell
$env:STAYGRID_DB_TEST = "true"
.\mvnw.cmd "-Dtest=ManagedReservationDatabaseTest" test
Remove-Item Env:STAYGRID_DB_TEST
```

## 팀 연동 체크리스트

- [ ] 1번: 회원 프로필 조회/수정 API 연동 필요 여부 확정.
- [ ] 2번: 객실 관리 API 서버 측 관리자 세션 및 담당 호텔 검사 적용, 웹 변경 버튼 활성화. 현재 UI 잠금만으로 서버가 보호되지는 않음.
- [ ] 4번: 추가옵션/부대시설 목록·관리·신청 API 및 예약 연동 계약 공유.
- [ ] 3번: 예약 추가옵션 금액을 서버에서 산정해 예약 총액/결제와 일치시키고, 예약 취소 시 옵션·시설 이용 기록 처리 정책 합의. 옵션·시설 화면과 실제 API 연결.
- [ ] 공통: 미결제 예약 만료 및 환불/이용완료 정책 확정, 오류 및 중복 예약 테스트, 전체 시연, README 최종 갱신, develop 통합 후 main 병합.

현재 추가 작업은 JavaScript 구문 검사와 정적 링크 검사를 통과했다. 브라우저 탐색이 환경 정책에 의해 차단되어 실제 화면 클릭 테스트는 수행하지 못했다. 작업 환경에서 Maven Wrapper 배포 다운로드가 실패하여 새 Java 단위 테스트와 실제 MySQL 테스트는 아직 실행하지 못했다. 원본에 포함된 기존 테스트 결과(예약 7건, 결제 2건 성공)는 이전 실행 기록이며 이번 변경을 검증하지 않는다.
