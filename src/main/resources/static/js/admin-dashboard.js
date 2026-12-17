import {api, formatPrice as won} from './stay.js';
import {adminShell} from './admin-shell.js';

const hotel = await adminShell();
if (hotel) {
    const q = s => document.querySelector(s), id = hotel.hotelId;
    const publicHotel = `/api/hotels/${id}`;
    const metric = (grid, label, value) => {
        const d = document.createElement('div'); d.className='metric'; d.append(label);
        const s = document.createElement('strong'); s.textContent=value; d.append(s); q(grid).append(d);
    };
    const results = await Promise.allSettled([
        api(`/api/manager/hotels/${id}/reservation-summary`),
        api(`/api/rooms/hotels/${id}/types`), api(`${publicHotel}/notices`), api(`${publicHotel}/reviews`)
    ]);
    if (results[0].status === 'fulfilled') {
        const r = results[0].value;
        for (const [label,value] of [['전체 예약',`${r.totalReservations}건`],['결제대기',`${r.pending}건`],
            ['예약확정',`${r.confirmed}건`],['이용중',`${r.inProgress}건`],['이용완료',`${r.completed}건`],['예약취소',`${r.cancelled}건`],
            ['누적 결제액',won(r.grossPaid)],['누적 환불액',won(r.refunds)],['순결제액',won(r.netPaid)]]) metric('#reservationMetrics',label,value);
        q('#summaryDate').textContent=`기준일: ${r.date} (한국 시간)`;
        metric('#dailyMetrics','오늘 체크인 예정·완료',`${r.todayCheckIns}건`);
        metric('#dailyMetrics','오늘 점유 객실',`${r.occupiedRooms} / ${r.totalRooms}실`);
        metric('#dailyMetrics','오늘 객실 점유율',r.totalRooms ? `${(r.occupiedRooms/r.totalRooms*100).toFixed(1)}%` : '객실 없음');
    } else {
        q('#reservationMetrics').textContent='예약·결제 통계를 불러오지 못했습니다.';
        q('#dailyMetrics').textContent='오늘의 운영 현황을 불러오지 못했습니다.';
    }
    for (const [i,label] of [[1,'객실타입'],[2,'공지사항'],[3,'리뷰']]) metric('#metrics',label,results[i].status==='fulfilled'?`${results[i].value.length}개`:'조회 실패');
    if(results.some(r=>r.status==='rejected')) q('#adminMessage').textContent='일부 정보를 조회하지 못했습니다. 서버 상태를 확인해 주세요.';
}
