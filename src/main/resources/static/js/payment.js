import {paymentLabel} from './status-labels.js';
import {api, formatPrice} from './stay.js';
import {requireMember,loginUrl} from './auth.js';

const lookup = document.querySelector('#lookup');
const number = lookup.elements.id;
const pay = document.querySelector('#pay');
const submit = pay.querySelector('button');
const message = document.querySelector('#message');
const amount = document.querySelector('#amount');
const history = document.querySelector('#history');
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
    history.textContent = [paymentLabel(payment.status), payment.paymentMethod, formatPrice(payment.paymentAmount),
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
            amount.textContent = paymentLabel(payment.status);
            return;
        }
        if (payment?.status === 'P') pay.elements.method.value = payment.paymentMethod;
        const paymentAmount = await api(url + '/amount');
        quote = {reservationId, paymentAmount};
        amount.textContent = formatPrice(paymentAmount);
    } catch (error) {
        if(error.status===401){location.href=loginUrl();return;}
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
        if(result.status==='S'){location.replace('/reservation-complete.html?reservationId='+request.reservationId);return;}
        amount.textContent = paymentLabel(result.status);
        message.textContent = result.message + (result.status === 'F' ? ' 재시도하려면 다시 조회해 주세요.' : '');
    } catch (error) {
        if(error.status===401){location.href=loginUrl();return;}
        message.textContent = error.message + ' 결제 내역을 다시 조회해 주세요.';
    } finally { busy(false); }
};

number.value = new URLSearchParams(location.search).get('reservationId') || '';
lookup.querySelector('button').disabled=true;
requireMember().then(r=>{if(r===null)return;lookup.querySelector('button').disabled=false;if(number.validity.valid)lookup.requestSubmit();}).catch(e=>message.textContent=e.message);
