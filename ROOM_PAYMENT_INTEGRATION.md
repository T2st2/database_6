# StayGrid 객실·결제 연동

## 실행과 검증

- 프로젝트 루트에서 DB_PASSWORD를 환경변수로 제공하고 Maven Wrapper로 실행한다. 비밀번호를 설정 파일이나 커밋에 넣지 않는다.
- 로컬 MySQL의 staygrid_test 전용이다. 기존 서버가 있으면 재시작해야 수정한 Java 클래스가 반영된다.
- PowerShell에서 아래 명령은 통합 테스트까지 실행한다. 동시성 테스트는 테스트 DB에 같은 호텔의 객실타입과 예약객실 ID 2개가 있는 상태를 전제로 한다. 임의 이름의 호실을 등록하고 정리하므로 자동 증가 번호에 공백이 생길 수 있다. 시작 스케줄러는 기존 점유를 유지하면서 오늘부터 1년간 빠진 날짜를 채운다.

```powershell
$env:STAYGRID_DB_TEST = 'true'
.\mvnw.cmd test
.\mvnw.cmd spring-boot:run
```

## 검색과 상세

- GET /api/rooms/search?checkIn=2026-12-20&checkOut=2026-12-23&guests=2&roomCount=1
- 체크아웃 날짜는 제외한다. guests는 객실당 인원이다. availableRooms는 전 기간에 걸쳐 같은 호실을 이용할 수 있는 수량이다. basePrice는 객실 1개 1박, totalRoomPrice는 객실 1개 전 기간 금액이다. 화면은 여기에 roomCount를 한 번 곱한다.
- 검색은 모든 호텔을 대상으로 한다. 100만 원 끝에서는 maxPrice를 보내지 않는다. 상세에서는 호텔·날짜·인원·수량으로 재조회해 다른 가격과 침대 구성도 선택할 수 있다. 호텔 상세에서는 한 타입을 여러 개 선택한다. 검색 화면에서는 객실 수를 전체 요청 수량으로 보고 같은 호텔 내 여러 타입을 조합한다. 이때 검색 API로 타입별 1개 이상 가용한 결과를 가져와 호텔별 합계가 부족한 곳은 제외한다.
- 1번 담당자가 호텔 정보를 제공하면 js/stay.js의 hotelName과 photo를 교체한다. 현재 이름과 예시 이미지만 임시다. index.html의 날짜·인원·객실 수 별칭도 받는다. 호텔 ID 없이 hotel.html로 들어오면 검색으로 이동한다.

## 3번 담당자와 예약 연결

1. booking.html에서 URLSearchParams로 hotelId, roomTypeId, checkIn, checkOut, guests, roomCount를 읽는다. sessionStorage의 selectedRooms는 이 필드들과 name, quantity, price(1박), totalRoomPrice(수량 포함)를 가진 객체의 배열이다. 검색 화면에서 여러 타입을 선택하면 URL의 roomCount는 전체 수량이고 roomTypeId는 타입마다 반복된다. URLSearchParams.getAll("roomTypeId")로 읽는다. selectedRooms 배열의 각 항목은 해당 타입의 roomCount와 quantity가 같고, totalRoomPrice는 해당 타입의 수량을 포함한 전 기간 소계다. 합계는 소계를 더한다. 기존 정적 예시를 이 값으로 표시하는 작업은 예약 담당자 영역이다.
2. 예약 서비스의 public 메서드에 Spring @Transactional을 적용한다. 동일한 DataSource에서 타입, 호텔, 수용인원, 가용 수량을 다시 확인하고 서버의 요금과 옵션으로 총액을 계산한다. URL과 저장소의 금액은 표시용이다.
3. 예약과 예약객실을 생성한 뒤 각 실제 roomId를 고유한 reservationRoomId에 매핑해 RoomService.occupyRooms(map, checkIn, checkOut)을 호출한다. 예약 서비스에서 map 크기가 요청 수량과 일치하는지 확인한다. 중복 점유나 일부 날짜 누락 시 예외를 삼키지 않아야 예약 전체가 롤백된다. 사전 가용성 조회만으로는 예약이 확정되지 않는다.
4. 취소 시 같은 트랜잭션에서 예약 행을 먼저 잠그고 소유권과 상태를 검증한다. 결제완료 건은 PaymentService.refundPayment(reservationId)를 호출하고 각 예약객실에 RoomService.releaseRoomDates(reservationRoomId)를 호출한다. 마지막으로 예약 담당자가 취소 상태를 저장한다. 예약객실 이력은 유지한다. 현재 reservation_room에는 PK만 있어 해제 후 과거 이력은 식별할 수 없다. 통합 시 room_id가 존재하면 삭제 검사에 자동 포함한다. 다른 키 구조라면 RoomRepository.existsRoomReservation을 합의한 경로로 교체한다.
5. 결제 진입 주소는 /payment.html?reservationId=예약번호 이다. 예약 상태 변경은 이 프로젝트의 객실·결제 코드가 수행하지 않는다.

## 결제와 접근 제어

- GET /api/payments/{reservationId}는 기존 내역, GET /api/payments/{reservationId}/amount는 예정 금액을 반환한다. POST /api/payments는 reservationId, paymentAmount, paymentMethod(카드, 간편결제, 계좌이체)를 받는다.
- 현재 reservation에는 PK만 있다. ReservationAmountReader는 연동 후보인 reservation.total_amount가 없으면 503으로 결제를 차단한다. 이 이름은 확정된 ERD가 아니다. 3번 담당자와 실제 컬럼명 및 결제 가능 상태를 확정한 후 이 조회부에 상태 검사를 추가해야 한다. 결제 시 SELECT FOR UPDATE로 읽은 총액과 다르면 409를 응답한다.
- 결제 상태를 예약 상태와 함께 저장하려면 예약 담당 서비스가 동일 트랜잭션 안에서 processPayment를 호출하고 반환 상태가 결제완료일 때만 예약을 확정하도록 진입점을 통합한다. 직접 POST 경로에서도 이 절차가 생략되지 않도록 연결한다.
- 가상 승인기는 기본 성공이다. 승인 거절은 결제실패로 저장하고 재조회 후 재시도한다. 실패 응답의 status도 확인한다. DB 예외는 트랜잭션을 롤백한다. 처리 결과가 불분명하면 내역부터 재조회한다. 완료·환불 건은 다시 결제할 수 없다. 환불은 내부 서비스 전용이다.
- 1번 담당자의 인증 연결 전에는 외부에 공개하지 않는다. 전체 결제 목록은 관리자만, 개별 결제는 예약 소유자만 접근하도록 제한한다. 객실 변경과 호실·날짜 조회는 관리자 담당 호텔 범위로 제한한다. 타입 ID는 RoomService.getRoomTypeById, 호실 ID는 getRoomById 이후 타입 조회로 소속 호텔을 구한다. 요청 본문의 호텔 번호를 권한 근거로 사용하지 않는다.
- GET /api/rooms/{roomId}/dates?from=YYYY-MM-DD&until=YYYY-MM-DD는 종료일 제외 최대 1년의 stayDate, reserved만 제공한다. 누락된 날짜는 예약 가능으로 간주하지 않는다. 호실 번호 중복 방지는 같은 호텔 행을 잠그는 서비스 경로에서 적용되므로 직접 SQL 쓰기에는 적용되지 않는다.
