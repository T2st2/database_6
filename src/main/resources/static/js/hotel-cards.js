import { api } from './stay.js';

const form = document.querySelector('.search-box');
const cards = [...document.querySelectorAll('.hotel-card')].map(card => {
    const link = card.querySelector('.card-button');
    const hotelId = Number(new URL(link.href).searchParams.get('hotelId'));
    return {card, link, hotelId};
});

function updateLinks() {
    const { checkin, checkout, guests, rooms } = form.elements;
    for (const {link, hotelId} of cards) {
        const params = new URLSearchParams({hotelId});
        if (checkin.value) params.set('checkIn', checkin.value);
        if (checkout.value) params.set('checkOut', checkout.value);
        if (checkin.value || checkout.value || guests.value !== '2' || rooms.value !== '1') {
            params.set('guests', guests.value);
            params.set('roomCount', rooms.value);
        }
        link.href = '/hotel.html?' + params;
    }
}

form.addEventListener('input', updateLinks);
form.addEventListener('change', updateLinks);
window.addEventListener('pageshow', updateLinks);
updateLinks();

// 날짜를 지정하기 전에도 호텔별 최저 기본요금과 해당 객실 정보를 함께 표시한다.
async function loadRates() {
    const types = await api('/api/rooms/types');
    for (const {card, hotelId} of cards) {
        const cheapest = types.filter(t => t.hotelId === hotelId)
            .sort((a, b) => a.basePrice - b.basePrice)[0];
        card.querySelector('.room-summary').textContent = cheapest
            ? `${cheapest.typeName} · ${cheapest.area}㎡ · 최대 ${cheapest.maxCapacity}명`
            : '등록된 객실이 없습니다.';
        card.querySelector('.hotel-bottom strong').textContent = cheapest
            ? '₩' + cheapest.basePrice.toLocaleString('ko-KR') + ' ~' : '요금 미정';
    }
}

loadRates().catch(() => {
    for (const {card} of cards) {
        card.querySelector('.room-summary').textContent = '객실 정보를 불러오지 못했습니다.';
        card.querySelector('.hotel-bottom strong').textContent = '요금 확인 불가';
    }
});
