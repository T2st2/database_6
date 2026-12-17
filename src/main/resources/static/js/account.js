import {api} from './stay.js';
import {safeNext} from './auth.js';
const form=document.querySelector('#account'), msg=document.querySelector('#message'), button=form.querySelector('button');
const signup=form.dataset.mode==='signup', next=safeNext();
document.querySelector('#other').href=(signup?'/login.html':'/signup.html')+'?'+new URLSearchParams({next});
form.onsubmit=async e=>{e.preventDefault();button.disabled=true;msg.textContent='처리 중…';const data=Object.fromEntries(new FormData(form));try {
    if(signup){await api('/api/auth/members/signup','POST',data);location.href='/login.html?'+new URLSearchParams({next});}
    else {await api('/api/auth/members/login','POST',data);location.href=next;}
}catch(err){msg.textContent=err.status===409?'이미 가입된 이메일입니다.':err.status===401?'이메일 또는 비밀번호를 확인해 주세요.':err.message;button.disabled=false;}};
