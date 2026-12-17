import {api, hotelName, formatDate, formatPrice} from './stay.js';

const $ = id => document.getElementById(id);
const base = '/api/rooms';
const types = $('types'), rooms = $('rooms');
const typeEdit = $('typeEdit'), roomEdit = $('roomEdit');
// 시연용 화면 범위. 통합 시 로그인한 관리자의 담당 호텔 ID를 서버에서 받는다.
// 조회 및 변경 권한은 서버에서 타입·호실의 실제 소속 호텔과 대조해야 한다.
import {adminShell} from './admin-shell.js';
const hotel = await adminShell();
if (!hotel) throw new Error('관리자 인증 필요');
const managedHotelId = hotel.hotelId;
$('managedHotel').textContent = hotel.hotelName;
const period = $('period');
const today = new Date(), end = new Date();
end.setDate(today.getDate() + 30);
period.elements.from.value = formatDate(today);
period.elements.until.value = formatDate(end);
let catalog = [], inventory = [];

async function run(action) {
    $('notice').textContent = '';
    $('room-admin').inert = true;
    try {
        await action();
    } catch (error) {
        $('notice').textContent = error.message;
    } finally {
        $('room-admin').inert = false;
    }
}

async function loadTypes(preferred) {
    catalog = await api(base + '/hotels/' + managedHotelId + '/types');
    types.replaceChildren(new Option('새 객실타입 등록', ''));
    for (const t of catalog) {
        types.add(new Option(t.typeName + ' · ' + formatPrice(t.basePrice), t.roomTypeId));
    }
    types.value = preferred ?? catalog[0]?.roomTypeId ?? '';
    await selectType();
}

async function selectType(preferredRoom) {
    const type = catalog.find(t => t.roomTypeId === Number(types.value));
    typeEdit.reset();
    if (type) {
        for (const field of typeEdit.elements) {
            if (field.name) field.value = type[field.name];
        }
    }
    typeEdit.querySelector('button').textContent = type ? '타입 수정' : '타입 등록';
    $('deleteType').hidden = !type;
    $('inventory').hidden = $('calendar').hidden = true;
    if (!type) return;
    inventory = await api(base + '/types/' + type.roomTypeId + '/rooms');
    rooms.replaceChildren(new Option('새 호실 등록', ''));
    for (const room of inventory) rooms.add(new Option(room.roomNumber + '호', room.roomId));
    rooms.value = preferredRoom ?? inventory[0]?.roomId ?? '';
    $('inventory').hidden = false;
    await selectRoom();
}

async function selectRoom() {
    const room = inventory.find(r => r.roomId === Number(rooms.value));
    roomEdit.elements.roomNumber.value = room?.roomNumber ?? '';
    roomEdit.querySelector('button').textContent = room ? '호실 수정' : '호실 등록';
    $('deleteRoom').hidden = $('calendar').hidden = !room;
    $('dates').replaceChildren();
    $('summary').textContent = '';
    if (room && period.checkValidity()) await dates();
}

async function dates() {
    $('dates').replaceChildren();
    $('summary').textContent = '';
    const rows = await api(base + '/' + rooms.value + '/dates?' + new URLSearchParams(new FormData(period)));
    $('summary').textContent = '등록 ' + rows.length + '일 · 예약 ' + rows.filter(r => r.reserved).length + '일';
    for (const row of rows) {
        const p = document.createElement('p');
        const status = document.createElement('strong');
        status.textContent = row.reserved ? '예약됨' : '미예약';
        p.append(row.stayDate, status);
        $('dates').append(p);
    }
}

function submit(form, action) {
    form.onsubmit = event => { event.preventDefault(); run(action); };
}
$('newType').onclick = () => { types.value = ''; run(selectType); };
types.onchange = () => run(selectType);
rooms.onchange = () => run(selectRoom);
submit(period, dates);

submit(typeEdit, async () => {
    const data = Object.fromEntries(new FormData(typeEdit));
    for (const input of typeEdit.querySelectorAll('[type=number]')) data[input.name] = input.valueAsNumber;
    data.hotelId = managedHotelId;
    const id = types.value;
    const result = await api(base + '/types' + (id ? '/' + id : ''), id ? 'PUT' : 'POST', data);
    await loadTypes(id || undefined);
    $('notice').textContent = result;
});
submit(roomEdit, async () => {
    const id = rooms.value;
    const result = await api(base + (id ? '/' + id : ''), id ? 'PUT' : 'POST', {
        roomTypeId:Number(types.value), roomNumber:roomEdit.elements.roomNumber.value
    });
    await selectType(id || undefined);
    $('notice').textContent = result;
});
$('deleteType').onclick = () => run(async () => {
    if (!types.value || !confirm('선택한 객실타입을 삭제하시겠습니까?')) return;
    const result = await api(base + '/types/' + types.value, 'DELETE');
    await loadTypes();
    $('notice').textContent = result;
});
$('deleteRoom').onclick = () => run(async () => {
    if (!rooms.value || !confirm('선택한 호실과 미예약 날짜를 삭제하시겠습니까?')) return;
    const result = await api(base + '/' + rooms.value, 'DELETE');
    await selectType();
    $('notice').textContent = result;
});
for(const form of [typeEdit,roomEdit]) {form.querySelectorAll('button').forEach(b=>b.disabled=true);form.onsubmit=e=>e.preventDefault();}
$('newType').disabled=true; $('deleteType').onclick=null; $('deleteRoom').onclick=null;
run(loadTypes);
