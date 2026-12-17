import { api, formatPrice, hotelName } from './stay.js';

// 기존 API의 수량 조건은 타입별로 적용된다. 혼합 선택 시 같은 호텔 안에서만 재고를 합친다.
export async function findRooms(params) {
    const requested = Number(params.get('roomCount'));
    const query = new URLSearchParams(params);
    query.set('roomCount', 1);
    const rooms = await api('/api/rooms/search?' + query);
    const stock = new Map();
    for (const room of rooms) {
        stock.set(room.hotelId, (stock.get(room.hotelId) || 0) + room.availableRooms);
    }
    return rooms.filter(room => stock.get(room.hotelId) >= requested);
}

const summary = document.querySelector('#bookingSummary');
const items = document.querySelector('#selectedTypes');
const notice = document.querySelector('#selectionNotice');
const reserve = document.querySelector('#reserveRooms');

export function clearSelection() {
    summary.hidden = true;
    items.replaceChildren();
    notice.textContent = '';
    reserve.disabled = true;
    reserve.onclick = null;
}

export function enableSelection(params, rooms, container) {
    const checkIn = params.get('checkIn');
    const checkOut = params.get('checkOut');
    const guests = Number(params.get('guests'));
    const requested = Number(params.get('roomCount'));
    const nights = (Date.parse(checkOut) - Date.parse(checkIn)) / 86400000;
    const selected = new Map();
    const cards = [...container.children];
    const count = () => [...selected.values()].reduce((sum, line) => sum + line.quantity, 0);
    const selectedHotel = () => selected.values().next().value?.room.hotelId;

    function change(room, quantity) {
        const previous = selected.get(room.roomTypeId)?.quantity || 0;
        if (selected.size && selectedHotel() !== room.hotelId) return;
        if (quantity < 0 || quantity > room.availableRooms || count() - previous + quantity > requested) return;
        if (quantity) selected.set(room.roomTypeId, {room, quantity});
        else selected.delete(room.roomTypeId);
        refresh();
    }

    function addRow({room, quantity}, remaining) {
        const row = document.createElement('li');
        const label = document.createElement('span');
        label.className = 'type-name';
        const subtotal = document.createElement('span');
        subtotal.textContent = formatPrice(room.totalRoomPrice * quantity);
        label.append(room.typeName + ' · ', subtotal);
        row.append(label);
        function control(text, action, next, disabled = false) {
            const button = document.createElement('button');
            button.type = 'button';
            button.textContent = text;
            button.setAttribute('aria-label', room.typeName + ' ' + action);
            button.disabled = disabled;
            button.onclick = () => change(room, next);
            row.append(button);
        }
        control('−', '수량 줄이기', quantity - 1, quantity === 1);
        row.append(quantity + '개');
        control('+', '수량 늘리기', quantity + 1, !remaining || quantity >= room.availableRooms);
        control('×', '선택 취소', 0);
        items.append(row);
    }

    function refresh() {
        const remaining = requested - count();
        const hotelId = selectedHotel();
        rooms.forEach((room, index) => {
            const card = cards[index];
            const button = card.querySelector('.detail-button');
            const chosen = selected.has(room.roomTypeId);
            const otherHotel = selected.size && room.hotelId !== hotelId;
            card.classList.toggle('is-selected', chosen);
            button.setAttribute('aria-pressed', String(chosen));
            button.disabled = !chosen && (otherHotel || !remaining);
            button.textContent = chosen ? '✓ 선택 완료 · 취소'
                : otherHotel ? '다른 호텔' : !remaining ? '수량 선택 완료' : '객실 선택';
            const quantity = selected.get(room.roomTypeId)?.quantity ?? Math.min(remaining, room.availableRooms);
            card.querySelector('.total-price').textContent = quantity
                ? `${nights}박 · 객실 ${quantity}개 총 ${formatPrice(room.totalRoomPrice * quantity)}`
                : `${nights}박 · 객실 1개 총 ${formatPrice(room.totalRoomPrice)}`;
        });

        items.replaceChildren();
        summary.hidden = !selected.size;
        reserve.disabled = remaining !== 0;
        if (!selected.size) return;
        document.querySelector('#selectedHotel').textContent = hotelName(hotelId);
        document.querySelector('#selectedStay').textContent =
            `${checkIn} → ${checkOut} · ${nights}박 · 객실당 ${guests}명`;
        let total = 0;
        for (const line of selected.values()) {
            total += line.room.totalRoomPrice * line.quantity;
            addRow(line, remaining);
        }
        document.querySelector('#selectedCount').textContent = `객실 ${count()} / ${requested}개 선택`;
        document.querySelector('#selectedTotal').textContent = '총 ' + formatPrice(total);
        notice.textContent = remaining
            ? `수량을 늘리거나 같은 호텔에서 ${remaining}개 더 선택해 주세요.`
            : '호텔을 바꾸려면 선택을 취소해 주세요.';
    }

    rooms.forEach((room, index) => {
        cards[index].querySelector('.detail-button').onclick = () =>
            change(room, selected.has(room.roomTypeId) ? 0 : 1);
    });
    refresh();

    reserve.onclick = async () => {
        if (reserve.disabled || count() !== requested) return;
        const hotelId = selectedHotel();
        const query = new URLSearchParams({hotelId, checkIn, checkOut, guests, roomCount: requested});
        for (const {room} of selected.values()) query.append('roomTypeId', room.roomTypeId);

        // 예약 화면 이동 직전에 최신 요금과 잔여 수량을 다시 확인한다.
        const main = summary.closest('main');
        main.inert = true;
        reserve.disabled = true;
        notice.textContent = '예약 가능 객실을 확인하고 있습니다.';
        try {
            const latest = await api('/api/rooms/search?' + new URLSearchParams({
                hotelId, checkIn, checkOut, guests, roomCount: 1
            }));
            const lines = [];
            for (const {room, quantity} of selected.values()) {
                const current = latest.find(r => r.hotelId === hotelId && r.roomTypeId === room.roomTypeId);
                if (!current || current.availableRooms < quantity || current.basePrice !== room.basePrice) {
                    notice.textContent = '예약 가능 수량이나 요금이 변경되었습니다. 다시 검색해 주세요.';
                    return;
                }
                // hotel.js와 같은 구조. 각 항목의 roomCount와 quantity는 해당 타입 수량이다.
                lines.push({
                    hotelId, roomTypeId: current.roomTypeId, checkIn, checkOut, guests, roomCount: quantity,
                    name: current.typeName, quantity, price: current.basePrice,
                    totalRoomPrice: current.totalRoomPrice * quantity
                });
            }
            try {
                sessionStorage.setItem('selectedRooms', JSON.stringify(lines));
            } catch {
                notice.textContent = '선택 정보를 저장할 수 없습니다. 브라우저 설정을 확인해 주세요.';
                return;
            }
            notice.textContent = '';
            location.href = '/booking.html?' + query;
        } catch (error) {
            notice.textContent = error.message || '객실을 확인하지 못했습니다. 다시 시도해 주세요.';
        } finally {
            main.inert = false;
            reserve.disabled = false;
        }
    };
}
