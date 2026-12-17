# 예약·결제 상태 코드 통일

4번 담당자의 OptionFacilityService와 연동하기 위해 DB와 API의 상태를 영문 코드로 통일했다. 웹의 표시 문구는 한글을 유지한다.

| 예약 | 코드 | 결제 | 코드 |
|---|---|---|---|
| 결제대기(예약대기) | P | 결제대기 | P |
| 예약확정 | R | 결제완료 | S |
| 이용중 | I | 결제실패 | F |
| 이용완료 | F | 환불완료 | R |
| 예약취소 | C | | |

기존 흐름 P→R→F, P/R→C는 유지한다. I 상태 조회, 필터, 통계 및 체크아웃 이후 완료 처리를 지원하지만 새 체크인 API는 만들지 않았다. 결제 전(P)만 옵션·시설 변경을 허용하며, S/R 결제 존재 시 차단한다. 리뷰는 F 예약만 허용한다. 실제 옵션·시설 웹 및 예약 생성과의 연동은 다음 단계이다.

## 기존 DB 적용 (MySQL Workbench)

1. 서버를 Ctrl+C로 종료한다. 프로젝트 및 staygrid_test DB를 백업한다. 다른 DB 접속 이름을 사용하면 마이그레이션 SQL의 USE를 변경한다.
2. 변경 ZIP을 프로젝트 루트에 덮어쓴다. 다른 팀원의 파일, DB 접속 설정 및 기존 초기 데이터는 유지한다. 별도 설정으로 staygrid.reservation.completed-status 또는 cancelled-status를 지정했다면 각각 F/C로 설정한다.
3. database/migrate_status_codes.sql을 새 SQL 탭으로 열고 전체 실행한다. 마지막 결과에서 migration_result=OK, unknown_reservation=0, unknown_payment=0인지 확인한다. STOP이면 변환하지 않은 것이므로 상태별 조회 결과를 확인하고 다음 단계로 넘어가지 않는다. 오류 발생 시 중단하고 백업 및 실제 변경 상태를 확인한다. 새 DB 생성용 SQL을 재실행하지 않는다.
4. 두 테이블 상태가 모두 위 영문 코드인지 확인하고 database/enforce_status_codes.sql을 1회 실행한다. status가 char(1)인지 확인한다. 이미 CHAR(1)과 동일 CHECK 제약이 적용된 DB에서는 이 단계 생략. 일부 ALTER만 성공했다면 성공한 ALTER는 다시 실행하지 않는다. DDL은 롤백되지 않는다.
5. 새 DB는 수정된 database/init.sql(기존 파일)을 통해 테이블을 생성하면 된다. 기존 데이터 마이그레이션 파일은 새 DB에 실행할 필요가 없다.

## 실행 및 확인

```powershell
$env:DB_PASSWORD = "본인의 DB 비밀번호"
.\mvnw.cmd clean test
.\mvnw.cmd spring-boot:run
```

실제 DB 연동 테스트를 별도로 실행하려면 STAYGRID_DB_TEST=true 환경변수를 설정한 뒤 ManagedReservationDatabaseTest를 실행한다. 기존 테스트는 API가 영문 코드를 반환하는 것을 기대한다. 웹은 Ctrl+F5로 갱신한다.

- 기존 예약 내역과 결제 이력이 유지되고 한글 상태가 화면에 표시되는지 확인
- 새 예약의 reservation.status=P, 결제 성공 시 reservation.status=R 및 payment.status=S 확인
- 결제 실패 F 및 재시도, 취소 C 및 환불 R 확인
- 이용 완료 F 이후 리뷰 작성 가능 여부 확인
- 관리자 예약 상태 필터, 통계 및 이용 완료 확인
- 결제 전 옵션 API 호출 가능, 결제 후 옵션/시설 변경은 409 확인

기준 소스는 StayGrid_admin_reservation_full.zip 및 database_6-feature-options.zip이다. 회원 상세 정보 표시 영역이 없는 정리 버전도 customer-extra.js에서 오류가 나지 않도록 처리했다. 로컬에서 별도로 수정한 파일은 덮어쓰기 전 비교한다. 이 패치는 상태 코드 호환성만 다루며 미사용 객실 CRUD 제거 등 별도 정리 작업은 포함하지 않는다.
