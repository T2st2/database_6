import {api, formatPrice} from './stay.js';

const lookup = document.querySelector('#lookup');
const number = lookup.elements.id;
const pay = document.querySelector('#pay');
const submit = pay.querySelector('button');
const message = document.querySelector('#message');
const amount = document.querySelector('#amount');
const history = document.querySelector('#history');
const statusLabels = {P: '결제대기', S: '결제완료', F: '결제실패', R: '환불완료'};
const methodLabels = {C: '카드', E: '간편결제', T: '계좌이체'};
let quote;

function reset() {
    submit.disabled = true;
    quote = null;
    amount.textContent = '예약번호를 조회해 주세요.';
    message.textContent = history.textContent = '';
}
function busy(value) {
    number.disabled = lookup.querySelector('button').disabled = value;
    pay.querySelector('fieldset').disabled = value;
    submit.disabled = value || !quote;
}
function show(payment) {
    history.textContent = [statusLabels[payment.status], methodLabels[payment.paymentMethod], formatPrice(payment.paymentAmount),
        payment.paymentDate?.replace('T',' ')].filter(Boolean).join(' · ');
}
number.oninput = reset;
lookup.onsubmit = async event => {
    event.preventDefault();
    reset();
    const reservationId = number.valueAsNumber;
    const url = '/api/payments/' + reservationId;
    busy(true);
    amount.textContent = '조회 중…';
    try {
        const payment = await api(url).catch(error => {
            if (error.status !== 404) throw error;
        });
        if (payment) show(payment);
        else history.textContent = '결제 내역이 없습니다.';
        if (['S','R'].includes(payment?.status)) {
            amount.textContent = statusLabels[payment.status];
            return;
        }
        if (payment?.status === 'P') pay.elements.method.value = payment.paymentMethod;
        const paymentAmount = await api(url + '/amount');
        quote = {reservationId, paymentAmount};
        amount.textContent = formatPrice(paymentAmount);
    } catch (error) {
        amount.textContent = '조회 불가';
        message.textContent = error.message;
    } finally { busy(false); }
};

pay.onsubmit = async event => {
    event.preventDefault();
    if (!quote || submit.disabled) return;
    const request = {...quote, paymentMethod:pay.elements.method.value};
    quote = null;
    busy(true);
    message.textContent = '결제 처리 중…';
    try {
        const result = await api('/api/payments', 'POST', request);
        show(result);
        amount.textContent = statusLabels[result.status];
        message.textContent = result.message + (result.status === 'F' ? ' 재시도하려면 다시 조회해 주세요.' : '');
    } catch (error) {
        message.textContent = error.message + ' 결제 내역을 다시 조회해 주세요.';
    } finally { busy(false); }
};

number.value = new URLSearchParams(location.search).get('reservationId') || '';
if (number.validity.valid) lookup.requestSubmit();
