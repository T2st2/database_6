import {api,formatPrice as won,loadHotels,hotelName} from './stay.js';
import {requireMember} from './auth.js';
const q=s=>document.querySelector(s), form=q('#facilityForm'), select=form.elements.reservationId, facility=form.elements.facilityId, time=form.elements.usageDatetime, quantity=form.elements.quantity, submit=form.querySelector('button'), msg=q('#message');
const text=(tag,value)=>{const e=document.createElement(tag);e.textContent=value;return e;};
let catalog=[], reservations=[], active=null, busy=false, version=0;
function controls(){select.disabled=busy;facility.disabled=busy||!active||!catalog.length;time.disabled=quantity.disabled=busy||!active;submit.disabled=busy||!active||!facility.value;}
function quote(){const f=catalog.find(x=>String(x.facilityId)===facility.value);q('#facilityQuote').textContent=f?`운영시간: ${f.operatingHours} · 예상 이용금액: ${won(f.usageFee*(quantity.valueAsNumber||0))}`:'';controls();}
async function load(){const v=++version;active=null;catalog=[];busy=true;facility.replaceChildren(new Option('시설 선택',''));q('#facilityUsages').textContent='조회 중…';q('#facilityActions').replaceChildren();q('#facilityTotal').textContent='';controls();try{
    if(!select.value){q('#facilityUsages').textContent='예약을 선택하세요.';return;}
    const id=select.value,base=`/api/reservations/${id}`;
    const [r,items,usages]=await Promise.all([api(base),api(`/api/hotels/${reservations.find(x=>String(x.reservationId)===id).hotelId}/facilities`),api(base+'/facility-usages')]);
    if(v!==version)return;if(r.status!=='P')throw new Error('결제대기 상태의 예약만 변경할 수 있습니다.');
    active=r;catalog=items;facility.replaceChildren(new Option('시설 선택',''),...items.map(x=>new Option(`${x.facilityName} · ${won(x.usageFee)}`,x.facilityId)));
    time.min=r.checkIn+'T00:00';time.max=r.checkOut+'T23:59';if(!time.value||!time.checkValidity())time.value=r.checkIn+'T12:00';
    const box=q('#facilityUsages');box.replaceChildren();if(!usages.length)box.append(text('p','신청한 시설이 없습니다.'));
    for(const u of usages){const row=text('div','');row.className='room-line';row.append(text('p',`${u.facilityName} · ${u.usageDatetime.replace('T',' ')} · ${u.quantity}개 · ${won(u.usageAmount)}`));const b=text('button','신청 취소');b.className='btn-outline';b.onclick=()=>mutate(async()=>{if(!confirm('이 시설 이용 신청을 취소할까요?'))return;await api(base+'/facility-usages/'+u.usageId,'DELETE');});row.append(b);box.append(row);}
    q('#facilityTotal').textContent=`현재 예약 총금액: ${won(r.totalAmount)}`;
    for(const [label,url] of [['예약 상세',`/reservation-detail.html?reservationId=${id}`],['결제하기',`/payment.html?reservationId=${id}`]]){const a=text('a',label);a.href=url;a.className='btn-outline';q('#facilityActions').append(a);}
    if(!items.length)msg.textContent='호텔에 등록된 부대시설이 없습니다.';
}catch(e){msg.textContent=e.message;q('#facilityUsages').textContent='조회할 수 없습니다.';}finally{if(v===version){busy=false;quote();}}}
async function mutate(fn){if(busy||!active)return;busy=true;controls();msg.textContent='';try{await fn();await load();}catch(e){msg.textContent=e.message;}finally{busy=false;controls();}}
select.onchange=()=>{msg.textContent='';load();};facility.onchange=quantity.oninput=quote;
form.onsubmit=e=>{e.preventDefault();if(!active||!form.reportValidity())return;const id=active.reservationId,payload={facilityId:Number(facility.value),quantity:quantity.valueAsNumber,usageDatetime:time.value.length===16?time.value+':00':time.value};mutate(()=>api(`/api/reservations/${id}/facility-usages`,'POST',payload));};
(async()=>{try{const rs=await requireMember();if(rs===null)return;await loadHotels();reservations=rs.filter(r=>r.status==='P');select.replaceChildren(new Option('예약 선택',''),...reservations.map(r=>new Option(`${hotelName(r.hotelId)} · #${r.reservationId} · ${r.checkIn}`,r.reservationId)));const id=new URLSearchParams(location.search).get('reservationId');if(reservations.some(r=>String(r.reservationId)===id))select.value=id;if(!reservations.length)msg.textContent='결제대기 예약이 없습니다.';await load();}catch(e){msg.textContent=e.message;controls();}})();
