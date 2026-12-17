// DB/API use single-letter codes; UI uses Korean labels.
const reservationLabels = Object.freeze({P:'결제대기', R:'예약확정', I:'이용중', F:'이용완료', C:'예약취소'});
const paymentLabels = Object.freeze({P:'결제대기', S:'결제완료', F:'결제실패', R:'환불완료'});
export const reservationLabel = code => reservationLabels[code] ?? String(code ?? '—');
export const paymentLabel = code => paymentLabels[code] ?? String(code ?? '—');
