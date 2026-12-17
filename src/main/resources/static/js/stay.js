const hotelNames = new Map();
export async function loadHotels() {
    const hotels = await api("/api/hotels");
    hotels.forEach(h => hotelNames.set(h.hotelId, h.hotelName));
    return hotels;
}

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
    return hotelNames.get(id) || '호텔 ' + id;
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
    const raw = await response.text();
    const result = json && raw ? JSON.parse(raw) : raw;
    if (!response.ok) {
        const error = new Error(result?.detail || result?.message || '요청을 처리하지 못했습니다. (' + response.status + ')');
        error.status = response.status;
        throw error;
    }
    return result;
}
