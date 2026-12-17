-- 기존 DB 전용. 서버를 종료하고 DB를 백업한 후 Workbench에서 전체 실행.
-- 예약/결제 행이나 금액은 삭제하지 않는다. 이미 변환한 값은 유지한다.
USE staygrid_test;
SET @saved_safe_updates = @@SESSION.sql_safe_updates;
SET SESSION sql_safe_updates = 0;

START TRANSACTION;
-- 예상하지 못한 값이 하나라도 있으면 두 UPDATE 모두 건너뛴다.
SELECT COUNT(*) INTO @unknown_reservation
FROM reservation
WHERE BINARY status NOT IN ('결제대기','예약대기','예약확정','이용중','이용완료','예약취소','P','R','I','F','C');
SELECT COUNT(*) INTO @unknown_payment
FROM payment
WHERE BINARY status NOT IN ('결제대기','결제완료','결제실패','환불완료','P','S','F','R');
SET @can_migrate = (@unknown_reservation = 0 AND @unknown_payment = 0);

UPDATE reservation SET status = CASE BINARY status
    WHEN '결제대기' THEN 'P' WHEN '예약대기' THEN 'P'
    WHEN '예약확정' THEN 'R' WHEN '이용중' THEN 'I'
    WHEN '이용완료' THEN 'F' WHEN '예약취소' THEN 'C'
    ELSE status END
WHERE @can_migrate = 1 AND BINARY status IN ('결제대기','예약대기','예약확정','이용중','이용완료','예약취소');
SET @reservation_changed = ROW_COUNT();

UPDATE payment SET status = CASE BINARY status
    WHEN '결제대기' THEN 'P' WHEN '결제완료' THEN 'S'
    WHEN '결제실패' THEN 'F' WHEN '환불완료' THEN 'R'
    ELSE status END
WHERE @can_migrate = 1 AND BINARY status IN ('결제대기','결제완료','결제실패','환불완료');
SET @payment_changed = ROW_COUNT();

COMMIT;
SET SESSION sql_safe_updates = @saved_safe_updates;
SELECT IF(@can_migrate, 'OK', 'STOP: unknown status') AS migration_result,
       @unknown_reservation AS unknown_reservation, @unknown_payment AS unknown_payment,
       @reservation_changed AS reservation_changed, @payment_changed AS payment_changed;
SELECT status, COUNT(*) AS row_count FROM reservation GROUP BY status;
SELECT status, COUNT(*) AS row_count FROM payment GROUP BY status;
