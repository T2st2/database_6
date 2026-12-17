import {api} from './stay.js';
export function loginUrl(next = location.pathname + location.search) {
    return '/login.html?' + new URLSearchParams({next});
}
export function safeNext() {
    const raw = new URLSearchParams(location.search).get('next');
    if (!raw || !raw.startsWith('/') || raw.startsWith('//') || raw.includes('\\')) return '/index.html';
    const url = new URL(raw, location.origin);
    return url.origin === location.origin && ['/index.html','/search.html','/hotel.html','/booking.html','/payment.html','/reservation.html','/reservation-complete.html','/mypage.html','/reservation-detail.html','/review.html','/facility.html'].includes(url.pathname) ? url.pathname + url.search : '/index.html';
}
let sessionCheck;
export function memberReservations() { return sessionCheck ??= api('/api/reservations'); }
export async function requireMember() {
    try { return await memberReservations(); }
    catch (e) { if (e.status === 401) { location.replace(loginUrl()); return null; } throw e; }
}
const header = document.querySelector('[data-auth]');
if (header) {
    const link = (label, href, cls='btn-outline') => {const a=document.createElement('a');a.textContent=label;a.href=href;a.className=cls;return a;};
    function signedOut() { header.replaceChildren(link('로그인',loginUrl()),link('회원가입','/signup.html?'+new URLSearchParams({next:location.pathname+location.search}),'btn-dark')); }
    memberReservations().then(() => {
        const logout = document.createElement('button'); logout.textContent='로그아웃';logout.className='btn-dark';
        logout.onclick = async () => { logout.disabled=true; try { await api('/api/auth/logout','POST',{}); sessionStorage.removeItem('selectedRooms'); location.href='/index.html'; } catch(e) { alert(e.message); logout.disabled=false; } };
        header.replaceChildren(link('마이페이지','/mypage.html'), logout);
    }).catch(signedOut);
}
