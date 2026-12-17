import { api, escapeHtml as esc, formatPrice as won, photo, formatDate } from './stay.js';

const query = new URLSearchParams(location.search);
const hotelId = Number(query.get('hotelId'));
const typeId = Number(query.get('roomTypeId'));
const message = document.querySelector('#searchMessage');
const list = document.querySelector('#rooms');
const button = document.querySelector('#reserve');
const back = new URLSearchParams(query);
back.delete('hotelId');
back.delete('roomTypeId');
const form = document.querySelector('#stayForm');
const fields = form.elements;
const today = formatDate(new Date());
fields.hotelId.value = hotelId;
fields.checkIn.min = today;
fields.checkIn.value = query.get('checkIn') || query.get('checkin') || today;
if (!fields.checkIn.value || fields.checkIn.value < today) fields.checkIn.value = today;
fields.checkOut.value = query.get('checkOut') || query.get('checkout') || '';
fields.guests.value = query.get('guests') || 2;
fields.roomCount.value = query.get('roomCount') || query.get('rooms') || 1;

function updateCheckout() {
    if (!fields.checkIn.value) return;
    const next = new Date(fields.checkIn.value + 'T00:00:00');
    next.setDate(next.getDate() + 1);
    fields.checkOut.min = formatDate(next);
    if (fields.checkOut.value < fields.checkOut.min) fields.checkOut.value = fields.checkOut.min;
}

updateCheckout();
fields.checkIn.addEventListener('change', updateCheckout);
form.addEventListener('input', () => {
    // 변경 전의 가격이나 날짜로 예약하는 것을 막는다.
    list.replaceChildren();
    button.disabled = true;
    button.onclick = null;
    document.querySelector('#selection').textContent = '객실을 선택해 주세요.';
    document.querySelector('#stay').textContent = '';
    message.textContent = '변경한 조건으로 객실 조회를 눌러 주세요.';
});

async function load() {
    if (!Number.isInteger(hotelId) || hotelId <= 0) {
        location.replace('/search.html?' + back);
        return;
    }
    const hotel = await api('/api/hotels/' + hotelId);
    const name = hotel.hotelName;
    document.querySelector('#hotelLocation').textContent = [hotel.region, hotel.address].join(" · ");
    const {checkIn, checkOut, guests, roomCount} = Object.fromEntries(new FormData(form));
    const count = Number(roomCount);
    const nights = (Date.parse(checkOut) - Date.parse(checkIn)) / 86400000;
    const backLink = document.querySelector('#back');
    if (typeId) {
        backLink.href = '/search.html?' + back;
    } else {
        backLink.href = '/index.html';
        backLink.textContent = '← 호텔 목록으로';
    }
    document.title = name + ' | StayGrid';
    document.querySelector('h1').textContent = name;
    document.querySelector('#cover').src = photo(hotelId, 'hotel');
    document.querySelector('#stay').textContent =
        checkIn + ' → ' + checkOut + '　·　' + nights + '박　·　객실당 ' + guests + '명　·　객실 ' + count + '개';

    const params = new URLSearchParams({hotelId, checkIn, checkOut, guests, roomCount});
    const rooms = await api('/api/rooms/search?' + params);
    if (params.toString() !== new URLSearchParams(new FormData(form)).toString()) return;
    const selected = rooms.find(r => r.roomTypeId === typeId);
    message.textContent = !rooms.length ? '예약 가능한 객실이 없습니다. 날짜나 인원을 변경해 주세요.'
        : typeId && !selected ? '선택한 객실은 현재 예약할 수 없습니다. 다른 객실을 선택해 주세요.' : '';

    function choose(room) {
        for (const item of list.children) {
            item.querySelector('button').setAttribute('aria-pressed', item.id === 'type-' + room.roomTypeId);
        }
        document.querySelector('#selection').textContent = room.typeName + ' · ' + count + '개 · ' + won(room.totalRoomPrice * count);
        button.disabled = false;
        button.onclick = () => {
            const stay = {hotelId, roomTypeId:room.roomTypeId, checkIn, checkOut, guests:Number(guests), roomCount:count};
            try {
                sessionStorage.setItem('selectedRooms', JSON.stringify([{
                    ...stay, name:room.typeName, quantity:count, price:room.basePrice, totalRoomPrice:room.totalRoomPrice * count
                }]));
                location.href = '/booking.html?' + new URLSearchParams(stay);
            } catch {
                message.textContent = '선택 정보를 저장할 수 없습니다. 브라우저 저장소 설정을 확인해 주세요.';
            }
        };
    }

    for (const r of rooms) {
        const card = document.createElement('article');
        card.className = 'room-card';
        card.id = 'type-' + r.roomTypeId;
        card.innerHTML = `
            <img class="room-image" src="${photo(r.roomTypeId)}" alt="${esc(r.typeName)}">
            <div class="room-info">
                <h3>${esc(r.typeName)}</h3>
                <p class="room-detail">${r.area}㎡ · 기준 ${r.baseCapacity}인 / 최대 ${r.maxCapacity}인</p>
                <p class="room-detail">${esc(r.bedType)}</p>
                <p class="room-description">${esc(r.description)}</p>
                <p class="available-count">예약 가능 객실 ${r.availableRooms}개</p>
            </div>
            <div class="room-price-section">
                <span class="price-label">1박 · 객실 1개</span>
                <strong class="room-price">${won(r.basePrice)}</strong>
                <p class="total-price">${nights}박 · ${count}개 총 ${won(r.totalRoomPrice * count)}</p>
                <button class="detail-button" aria-pressed="false">객실 선택</button>
            </div>`;
        card.querySelector('button').onclick = () => choose(r);
        list.append(card);
    }
    if (selected) {
        list.prepend(document.getElementById('type-' + typeId));
        choose(selected);
    }
}

load().catch(error => message.textContent = error.message);
