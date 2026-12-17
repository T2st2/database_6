import {api,escapeHtml as esc,formatPrice as won,photo} from './stay.js';
import {requireMember,loginUrl} from './auth.js';
const msg=document.querySelector('#message'), button=document.querySelector('#book'), q=new URLSearchParams(location.search);
let request, roomTotal=0, options=[], facilities=[];
const qel=s=>document.querySelector(s);
const qty=(input)=>input.valueAsNumber;
function totals(){
    const sum=(items,kind,price)=>items.reduce((n,r)=>{const v=qty(qel(`#${kind}-${r[`${kind}Id`]}`));return n+(Number.isInteger(v)&&v>=0&&v<=99?v*Number(r[price]):0);},0);
    const op=sum(options,'option','optionPrice'),fa=sum(facilities,'facility','usageFee');
    qel('#optionAmount').textContent=won(op);qel('#facilityAmount').textContent=won(fa);qel('#grandAmount').textContent=won(roomTotal+op+fa);
}
function selections(){
    const quantity=(kind,id)=>{const input=qel(`#${kind}-${id}`),v=qty(input);if(!input.checkValidity()||!Number.isInteger(v))throw new Error('수량은 0~99 사이 정수로 입력해 주세요.');return v;};
    const picked=options.map(o=>({optionId:o.optionId,quantity:quantity('option',o.optionId)})).filter(o=>o.quantity>0);
    const usages=[];for(const f of facilities){const quantityValue=quantity('facility',f.facilityId);if(!quantityValue)continue;const date=qel(`#time-${f.facilityId}`);if(!date.value||!date.checkValidity())throw new Error('시설 이용일시를 숙박 기간 내로 입력해 주세요.');usages.push({facilityId:f.facilityId,quantity:quantityValue,usageDatetime:date.value.length===16?date.value+':00':date.value});}
    return {options:picked,facilityUsages:usages};
}
async function loadExtras(hotelId,checkIn,checkOut){
    [options,facilities]=await Promise.all([api(`/api/hotels/${hotelId}/options`),api(`/api/hotels/${hotelId}/facilities`)]);
    qel('#optionChoices').innerHTML=options.map(o=>`<div class="room-line"><strong>${esc(o.optionName)} · ${won(o.optionPrice)}</strong><p>${esc(o.description)}</p><label>수량 (0: 선택 안 함)<input id="option-${o.optionId}" type="number" min="0" max="99" step="1" value="0" required></label></div>`).join('')||'<p>등록된 추가옵션이 없습니다.</p>';
    qel('#facilityChoices').innerHTML=facilities.map(f=>`<div class="room-line"><strong>${esc(f.facilityName)} · ${won(f.usageFee)}</strong><p>운영시간: ${esc(f.operatingHours)}</p><label>수량 (0: 선택 안 함)<input id="facility-${f.facilityId}" type="number" min="0" max="99" step="1" value="0" required></label><label>이용일시<input id="time-${f.facilityId}" type="datetime-local" min="${esc(checkIn)}T00:00" max="${esc(checkOut)}T23:59" disabled></label></div>`).join('')||'<p>등록된 부대시설이 없습니다.</p>';
    for(const f of facilities)qel(`#facility-${f.facilityId}`).addEventListener('input',()=>{qel(`#time-${f.facilityId}`).disabled=!(qty(qel(`#facility-${f.facilityId}`))>0);});
    for(const el of document.querySelectorAll('#optionChoices input,#facilityChoices input'))el.addEventListener('input',totals);
    totals();
}
async function load(){
    if(await requireMember()===null)return;
    let lines;try{lines=JSON.parse(sessionStorage.getItem('selectedRooms'));}catch{throw new Error('객실을 다시 선택해 주세요.');}
    if(!Array.isArray(lines)||!lines.length)throw new Error('선택한 객실이 없습니다. 객실을 다시 검색해 주세요.');
    const {hotelId,checkIn,checkOut,guests}=lines[0];
    if(String(hotelId)!==q.get('hotelId')||checkIn!==q.get('checkIn')||checkOut!==q.get('checkOut')||String(guests)!==q.get('guests')||lines.reduce((n,l)=>n+Number(l.quantity),0)!==Number(q.get('roomCount'))||lines.some(l=>l.hotelId!==hotelId||l.checkIn!==checkIn||l.checkOut!==checkOut||l.guests!==guests||!Number.isInteger(l.quantity)||l.quantity<1)||new Set(lines.map(l=>l.roomTypeId)).size!==lines.length)throw new Error('선택 정보가 변경되었습니다. 객실을 다시 검색해 주세요.');
    const nights=(Date.parse(checkOut)-Date.parse(checkIn))/86400000;
    if(!Number.isInteger(nights)||nights<1)throw new Error('숙박 날짜를 확인해 주세요.');
    const [hotel,latest]=await Promise.all([api('/api/hotels/'+hotelId),api('/api/rooms/search?'+new URLSearchParams({hotelId,checkIn,checkOut,guests,roomCount:1}))]);
    let total=0;const rendered=[];for(const line of lines){const r=latest.find(x=>x.hotelId===hotelId&&x.roomTypeId===line.roomTypeId);if(!r||r.availableRooms<line.quantity)throw new Error('예약 가능한 객실 수가 변경되었습니다. 다시 검색해 주세요.');const subtotal=Number(r.totalRoomPrice)*line.quantity;total+=subtotal;rendered.push(`<div class="room-line"><h3>${esc(r.typeName)}</h3><p>${line.quantity}개 · 객실당 ${guests}명 · ${nights}박</p><p>${won(r.basePrice)} / 1박 · 합계 <strong>${won(subtotal)}</strong></p></div>`);}
    document.querySelector('#hotel').innerHTML=`<h3>${esc(hotel.hotelName)}</h3><img class="cover" src="${photo(hotelId,'hotel')}" alt="호텔 참고 이미지"><p>${esc(hotel.address)}</p><p>${esc(checkIn)} → ${esc(checkOut)} · ${nights}박</p>`;
    document.querySelector('#rooms').innerHTML=rendered.join('');document.querySelector('#amount').textContent=won(total);
    roomTotal=total;await loadExtras(hotelId,checkIn,checkOut);request={hotelId,checkIn,checkOut,rooms:lines.map(l=>({roomTypeId:l.roomTypeId,guests:l.guests,quantity:l.quantity}))};button.disabled=false;
}
button.onclick=async()=>{if(!request||button.disabled)return;button.disabled=true;msg.textContent='예약 처리 중…';try{const r=await api('/api/reservations','POST',{...request,...selections()});sessionStorage.removeItem('selectedRooms');location.replace('/payment.html?reservationId='+r.reservationId);}catch(e){if(e.status===401){location.href=loginUrl();return;}msg.textContent=e.message+' 예약 내역을 확인한 뒤 다시 시도해 주세요.';button.disabled=false;}};
load().catch(e=>msg.textContent=e.message);
