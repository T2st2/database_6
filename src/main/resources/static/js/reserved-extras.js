import {api,formatPrice as won} from './stay.js';
const el=(tag,text)=>{const e=document.createElement(tag);if(text!==undefined)e.textContent=text;return e;};
export async function loadReservedExtras(r){
    const base=`/api/reservations/${r.reservationId}`,box=document.querySelector('#reservedExtras'),editor=document.querySelector('#editOptions');
    try{
        const [options,usages]=await Promise.all([api(base+'/options'),api(base+'/facility-usages')]);
        box.replaceChildren(el('h3','선택한 추가옵션'));
        if(!options.length)box.append(el('p','선택한 옵션이 없습니다.'));
        for(const o of options)box.append(el('p',`${o.optionName} · ${o.quantity}개 × ${won(o.unitPrice)} = ${won(o.optionAmount)}`));
        box.append(el('h3','부대시설 이용 내역'));
        if(!usages.length)box.append(el('p','신청한 시설이 없습니다.'));
        for(const u of usages)box.append(el('p',`${u.facilityName} · ${u.usageDatetime.replace('T',' ')} · ${u.quantity}개 × ${won(u.unitPrice)} = ${won(u.usageAmount)}`));
        if(r.status==='C')box.append(el('p','취소된 예약의 이용 내역은 이력으로 표시됩니다.'));
        if(r.status!=='P')return;
        const catalog=await api(`/api/hotels/${r.hotelId}/options`);if(!catalog.length)return;
        const form=el('form'), inputs=[];form.append(el('h3','추가옵션 변경'),el('p','결제 전 변경할 수 있습니다. 저장 시 현재 옵션 가격이 적용됩니다.'));
        for(const o of catalog){const label=el('label',`${o.optionName} · ${won(o.optionPrice)} (0: 선택 안 함)`), input=el('input');input.type='number';input.min='0';input.max='99';input.step='1';input.required=true;input.value=options.find(x=>x.optionId===o.optionId)?.quantity??0;label.append(input);form.append(label);inputs.push([o,input]);}
        const b=el('button','옵션 변경 저장'),msg=el('p');b.className='btn-dark';msg.setAttribute('role','status');form.append(b,msg);editor.replaceChildren(form);
        form.onsubmit=async e=>{e.preventDefault();b.disabled=true;try{await api(base+'/options','PUT',inputs.map(([o,i])=>({optionId:o.optionId,quantity:i.valueAsNumber})).filter(x=>x.quantity>0));location.reload();}catch(err){msg.textContent=err.message;b.disabled=false;}};
    }catch(e){box.textContent=e.message;}
}
