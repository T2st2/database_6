// 테스트용 호텔 이름
const hotelNames = {
    1: "힐튼 경주",
    2: "스카이베이 호텔 경포",
    3: "신화관 제주신화월드"
};

// 호텔 API 연결 전까지 메인 카드의 지역 정보를 사용한다.
export const hotelLocations = {
    1: '경북 경주 · 보문관광단지 부근에 위치한 5성급 럭셔리 호텔',
    2: '강원도 강릉시 · 동해 바다가 보이는 비즈니스 호텔',
    3: '제주 서귀포시 · 제주의 바다를 한눈에 볼 수 있는 리조트'
};

// 날짜 형식 변환
function formatDate(date) {
    const year = date.getFullYear();
    const month = String(date.getMonth() + 1).padStart(2, "0");
    const day = String(date.getDate()).padStart(2, "0");

    return `${year}-${month}-${day}`;
}

// 금액 형식 변환
function formatPrice(price) {
    return Number(price).toLocaleString("ko-KR") + "원";
}

// HTML 특수문자 처리
function escapeHtml(value) {
    return String(value ?? "").replace(/[&<>"']/g, function (char) {
        return {
            "&": "&amp;",
            "<": "&lt;",
            ">": "&gt;",
            '"': "&quot;",
            "'": "&#39;"
        }[char];
    });
}


export { formatDate, formatPrice, escapeHtml };

export function hotelName(id) {
    return hotelNames[id] || '호텔 ' + id;
}

export function photo(id, kind = 'room') {
    return '/images/' + kind + ((id - 1) % 3 + 1) + '.jpg';
}

export async function api(url, method = 'GET', data) {
    let response;
    try {
        response = await fetch(url, {
            method,
            headers: data ? {'Content-Type':'application/json'} : {},
            body: JSON.stringify(data)
        });
    } catch {
        throw new Error('서버에 연결할 수 없습니다. 잠시 후 다시 시도해 주세요.');
    }
    const json = response.headers.get('content-type')?.includes('json');
    const result = json ? await response.json() : await response.text();
    if (!response.ok) {
        const error = new Error(result?.detail || '요청을 처리하지 못했습니다. (' + response.status + ')');
        error.status = response.status;
        throw error;
    }
    return result;
}
