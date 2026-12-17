import {api,loadHotels,escapeHtml as esc,formatPrice as won,photo,formatDate} from './stay.js';
const form=document.querySelector('.search-box'), grid=document.querySelector('#hotelGrid');
const {checkin,checkout,guests,rooms}=form.elements;
checkin.min=formatDate(new Date());if(!checkin.value)checkin.value=checkin.min;
function dates(){const next=new Date(checkin.value+'T00:00:00');next.setDate(next.getDate()+1);checkout.min=formatDate(next);if(!checkout.value||checkout.value<checkout.min)checkout.value=checkout.min;}
dates();checkin.onchange=dates;
function updateLinks(){for(const link of grid.querySelectorAll('[data-hotel]'))link.href='/hotel.html?'+new URLSearchParams({hotelId:link.dataset.hotel,checkIn:checkin.value,checkOut:checkout.value,guests:guests.value,roomCount:rooms.value});}
form.addEventListener('input',updateLinks);form.addEventListener('change',updateLinks);
async function load(){const [hotels,types]=await Promise.all([loadHotels(),api('/api/rooms/types')]);grid.innerHTML=hotels.map(h=>{const r=types.filter(t=>t.hotelId===h.hotelId).sort((a,b)=>a.basePrice-b.basePrice)[0];return `<article class="hotel-card"><img src="${photo(h.hotelId,'hotel')}" alt="호텔 참고 이미지"><div class="hotel-info"><div class="hotel-title"><h3>${esc(h.hotelName)}</h3></div><p>${esc(h.region)}</p><p>${esc(h.address)}</p><div class="room-summary">${r?esc(r.typeName):'등록된 객실 없음'}</div><div class="hotel-bottom"><div><small>1개 객실 기준 (1박)</small><strong>${r?won(r.basePrice)+' ~':'요금 미정'}</strong></div><a data-hotel="${h.hotelId}" class="card-button">객실 보기 →</a></div></div></article>`;}).join('')||'등록된 호텔이 없습니다.';updateLinks();}load().catch(e=>grid.textContent=e.message);
