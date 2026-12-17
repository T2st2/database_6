import {reservationLabel} from './status-labels.js';
import {api, formatPrice as won} from './stay.js';
import {adminShell} from './admin-shell.js';

const hotel = await adminShell();
if (hotel) {
    const q = s => document.querySelector(s);
    const form = q('#reservationFilter'), rows = q('#rows'), message = q('#adminMessage');
    const prev = q('#prevPage'), next = q('#nextPage'), panel = q('#reservationDetail');
    const base = `/api/manager/hotels/${hotel.hotelId}/reservations`;
    let page = 1, filters = {keyword:'', status:''}, loading = false, hasNext = false, completing = false;
    let detailVersion = 0;
    const cell = (tr, value) => {
        const td = tr.insertCell();
        if (value instanceof Node) td.append(value); else td.textContent = value ?? '—';
    };
    const button = (label, action, secondary = false) => {
        const b = document.createElement('button');
        b.type = 'button'; b.textContent = label;
        if (secondary) b.className = 'secondary';
        b.onclick = action; return b;
    };
    const empty = text => {
        rows.replaceChildren(); const td = rows.insertRow().insertCell();
        td.colSpan = 8; td.textContent = text;
    };
    const close = () => { detailVersion++; panel.hidden = true; q('#detailContent').replaceChildren(); };
    q('#closeDetail').onclick = close;
    function controls() {
        for (const el of form.elements) el.disabled = loading || completing;
        prev.disabled = loading || completing || page <= 1;
        next.disabled = loading || completing || !hasNext;
        q('#pageNumber').textContent = `${page} 페이지`;
    }
    function badge(status) {
        const span = document.createElement('span');
        span.className = 'reservation-badge'; span.dataset.status = status; span.textContent = reservationLabel(status);
        return span;
    }
    async function detail(id) {
        const version = ++detailVersion;
        panel.hidden = false; q('#detailContent').textContent = '불러오는 중입니다.';
        try {
            const r = await api(`${base}/${id}`);
            if (version !== detailVersion) return;
            const content = q('#detailContent'); content.replaceChildren();
            const info = document.createElement('dl'); info.className = 'reservation-info';
            for (const [label,value] of [['예약번호',r.reservationId],['회원번호',r.memberId],['상태',reservationLabel(r.status)],
                ['체크인',r.checkIn],['체크아웃',r.checkOut],['예약금액',won(r.totalAmount)],
                ['취소일시',r.cancelDate],['환불금액',r.refundAmount == null ? null : won(r.refundAmount)],['취소 사유',r.cancelReason]]) {
                const dt = document.createElement('dt'), dd = document.createElement('dd');
                dt.textContent = label; dd.textContent = value ?? '—'; info.append(dt,dd);
            }
            const title = document.createElement('h3'); title.textContent = '배정 객실';
            const table = document.createElement('table'), head = table.createTHead().insertRow();
            for (const label of ['예약객실번호','객실번호','투숙인원','적용단가','객실금액']) {
                const th = document.createElement('th'); th.textContent = label; head.append(th);
            }
            const body = table.createTBody();
            for (const room of r.rooms) {
                const tr = body.insertRow();
                for (const value of [room.reservationRoomId,room.roomId,room.guestCount,won(room.unitPrice),won(room.roomAmount)]) cell(tr,value);
            }
            const wrap = document.createElement('div'); wrap.className = 'table-scroll'; wrap.append(table);
            content.append(info,title,wrap); panel.scrollIntoView({block:'nearest'});
        } catch(e) { if(version === detailVersion) q('#detailContent').textContent = e.message; }
    }
    async function complete(id, b) {
        if (loading || completing || !confirm(`예약 #${id}을 이용 완료 처리하시겠습니까?`)) return;
        b.disabled = true; completing = true; controls();
        try {
            const r = await api(`${base}/${id}/complete`,'POST',{});
            completing = false; close(); await load(`예약 #${r.reservationId} · ${reservationLabel(r.status)}`);
        } catch(e) { message.textContent = e.message; b.disabled = false; }
        finally { completing = false; controls(); }
    }
    async function load(notice = '') {
        if (loading) return;
        loading = true; hasNext = false; controls(); message.textContent = notice; empty('불러오는 중입니다.');
        try {
            const query = new URLSearchParams({...filters,page:String(page)});
            const data = await api(`${base}?${query}`);
            hasNext = data.hasNext;
            if (!data.items.length) { empty('조건에 맞는 예약이 없습니다.'); return; }
            rows.replaceChildren();
            for (const r of data.items) {
                const tr = rows.insertRow(), actions = document.createElement('div'); actions.className = 'inline-actions';
                actions.append(button('상세',()=>detail(r.reservationId),true));
                if (r.canComplete) {const b = button('이용 완료',()=>complete(r.reservationId,b)); actions.append(b);}
                for (const value of [r.reservationId,`${r.memberName} (#${r.memberId})`,r.checkIn,r.checkOut,r.roomCount,won(r.totalAmount),badge(r.status),actions]) cell(tr,value);
            }
        } catch(e) { empty('예약을 불러올 수 없습니다.'); message.textContent = e.message; }
        finally { loading = false; controls(); }
    }
    form.onsubmit = e => {e.preventDefault(); if(loading || completing)return; filters=Object.fromEntries(new FormData(form)); page=1; close(); load();};
    form.onreset = e => {if(loading || completing){e.preventDefault();return;} filters={keyword:'',status:''}; page=1; close(); load();};
    prev.onclick = () => {if(!loading && !completing && page>1){page--;close();load();}};
    next.onclick = () => {if(!loading && !completing && hasNext){page++;close();load();}};
    await load();
}
