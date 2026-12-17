import { formatDate, formatPrice, escapeHtml, hotelName, photo, loadHotels } from './stay.js';
import { clearSelection, enableSelection, findRooms } from './search-selection.js';
document.addEventListener("DOMContentLoaded", function () {

    const searchForm = document.getElementById("searchForm");
    const checkIn = document.getElementById("checkIn");
    const checkOut = document.getElementById("checkOut");
    const searchResults = document.getElementById("searchResults");
    const searchMessage = document.getElementById("searchMessage");
    const resultCount = document.getElementById("resultCount");
    const searchButton = searchForm.querySelector(".search-button");

    // 기본 날짜 설정
    function initializeDates() {

        const today = new Date();
        const tomorrow = new Date(today);

        tomorrow.setDate(today.getDate() + 1);

        checkIn.min = formatDate(today);
        checkIn.value = formatDate(today);

        checkOut.min = formatDate(tomorrow);
        checkOut.value = formatDate(tomorrow);
    }

    initializeDates();

        // 가격 범위 슬라이더

    const minRange = document.getElementById("minRange");
    const maxRange = document.getElementById("maxRange");

    const minPriceInput = document.getElementById("minPrice");
    const maxPriceInput = document.getElementById("maxPrice");

    const minPriceText = document.getElementById("minPriceText");
    const maxPriceText = document.getElementById("maxPriceText");

    const rangeProgress = document.getElementById("rangeProgress");

    const priceLimit = 1000000;
    const priceGap = 0;

    function updatePriceRange(event) {

        let min = Number(minRange.value);
        let max = Number(maxRange.value);

        if (max - min < priceGap) {

            if (event && event.target === minRange) {
                min = max - priceGap;
                minRange.value = min;
            } else {
                max = min + priceGap;
                maxRange.value = max;
            }
        }

        minRange.style.zIndex = max === priceLimit && min === max ? 2 : 0;
        minPriceText.textContent =
            min.toLocaleString("ko-KR") + "원";

        maxPriceText.textContent =
            max === priceLimit
                ? "상한 없음"
                : max.toLocaleString("ko-KR") + "원";

        // 제한이 없는 경우 API에 전달하지 않음
        minPriceInput.value = min === 0 ? "" : min;
        maxPriceInput.value = max === priceLimit ? "" : max;

        rangeProgress.style.left =
            (min / priceLimit * 100) + "%";

        rangeProgress.style.right =
            (100 - max / priceLimit * 100) + "%";
    }

    minRange.addEventListener("input", updatePriceRange);
    maxRange.addEventListener("input", updatePriceRange);

    updatePriceRange();

    searchForm.addEventListener("reset", function () {
        setTimeout(updatePriceRange, 0);
    });

    // 체크인 변경 시 체크아웃 날짜 제한
    checkIn.addEventListener("change", function () {

        if (!checkIn.value) return;

        const nextDay = new Date(checkIn.value + "T00:00:00");
        nextDay.setDate(nextDay.getDate() + 1);

        checkOut.min = formatDate(nextDay);

        if (!checkOut.value || checkOut.value <= checkIn.value) {
            checkOut.value = formatDate(nextDay);
        }
    });

    let revision = 0;
    function invalidateResults() {
        revision++;
        clearSelection();
        searchResults.replaceChildren();
        resultCount.textContent = "0개 객실타입";
        searchMessage.textContent = "변경한 조건으로 다시 검색해 주세요.";
    }
    searchForm.addEventListener('input', invalidateResults);

    // 검색 버튼 클릭
    searchForm.addEventListener("submit", async function (event) {

        event.preventDefault();

        invalidateResults();
        const current = revision;
        const formData = new FormData(searchForm);
        const params = new URLSearchParams();

        // 입력된 검색 조건만 API에 전달
        for (const [key, value] of formData.entries()) {
            if (value !== "") {
                params.append(key, value);
            }
        }

        const minPrice = formData.get("minPrice");
        const maxPrice = formData.get("maxPrice");

        // 가격 범위 검사
        if (
            minPrice !== "" &&
            maxPrice !== "" &&
            Number(minPrice) > Number(maxPrice)
        ) {
            searchResults.innerHTML = "";
            resultCount.textContent = "0개 객실타입";
            searchMessage.textContent =
                "최대 가격은 최소 가격 이상이어야 합니다.";
            return;
        }

        // 날짜 유효성 검사
        if (checkOut.value <= checkIn.value) {
            searchResults.innerHTML = "";
            resultCount.textContent = "0개 객실타입";
            searchMessage.textContent =
                "체크아웃 날짜는 체크인 날짜보다 이후여야 합니다.";
            return;
        }

        searchButton.disabled = true;
        searchButton.textContent = "검색 중...";

        searchResults.innerHTML = "";
        resultCount.textContent = "0개 객실타입";
        searchMessage.textContent = "객실을 검색하고 있습니다.";

        try {

            // Spring Boot 검색 API 호출
            history.replaceState(null, '', '?' + params);
            const hotels = await loadHotels();
            const term = (params.get("location") || "").trim().toLowerCase();
            const ids = new Set(hotels.filter(h => [h.hotelName,h.region,h.address].some(v=>String(v||"").toLowerCase().includes(term))).map(h=>h.hotelId));
            const apiParams = new URLSearchParams(params); apiParams.delete("location");
            const rooms = (await findRooms(apiParams)).filter(r=>ids.has(r.hotelId));
            if (revision !== current) return;

            // 검색 결과 화면에 출력
            renderRooms(rooms, params);

        } catch (error) {

            if (revision !== current) return;
            console.error(error);

            searchMessage.textContent =
                error.message || "객실 검색 중 오류가 발생했습니다.";

        } finally {

            searchButton.disabled = false;
            searchButton.textContent = "객실 검색";
        }
    });

    // 검색 결과 출력 함수
    function renderRooms(rooms, params) {

        searchResults.innerHTML = "";
        resultCount.textContent = `${rooms.length}개 객실타입`;

        if (rooms.length === 0) {

            searchMessage.textContent =
                "검색 조건에 맞는 예약 가능한 객실이 없습니다.";

            return;
        }

        searchMessage.textContent = "";

        rooms.forEach(function (room) {

            const card = document.createElement("article");
            card.className = "room-card";

            card.innerHTML = `
                <img
                    src="${photo(room.roomTypeId)}"
                    alt="객실 이미지"
                    class="room-image"
                >

                <div class="room-info">

                    <p class="hotel-name">
                        ${escapeHtml(hotelName(room.hotelId))}
                    </p>

                    <h3>
                        ${escapeHtml(room.typeName)}
                    </h3>

                    <p class="room-detail">
                        객실 면적: ${escapeHtml(room.area)}㎡
                    </p>

                    <p class="room-detail">
                        기준 ${escapeHtml(room.baseCapacity)}인 /
                        최대 ${escapeHtml(room.maxCapacity)}인
                    </p>

                    <p class="room-detail">
                        침대 구성: ${escapeHtml(room.bedType)}
                    </p>

                    <p class="room-description">
                        ${escapeHtml(room.description)}
                    </p>

                    <p class="available-count">
                        예약 가능 객실
                        ${escapeHtml(room.availableRooms)}개
                    </p>

                </div>

                <div class="room-price-section">

                    <span class="price-label">
                        객실 1개 / 1박 기준
                    </span>

                    <p class="room-price">
                        ${formatPrice(room.basePrice)}
                    </p>

                    <p class="total-price"></p>
                    <button type="button" class="detail-button" aria-pressed="false">객실 선택</button>

                </div>
            `;

            searchResults.appendChild(card);
        });
        enableSelection(params, rooms, searchResults);
    }

    // 검색 조건 초기화
    searchForm.addEventListener("reset", function (event) {

        if (searchButton.disabled) {
            event.preventDefault();
            return;
        }

        setTimeout(function () {

            invalidateResults();
            history.replaceState(null, "", location.pathname);
            initializeDates();

            searchResults.innerHTML = "";
            resultCount.textContent = "0개 객실타입";

            searchMessage.textContent =
                "검색 조건을 입력하고 객실을 검색해주세요.";

        }, 0);
    });

    const query = new URLSearchParams(location.search);
    for (const [name, alias] of Object.entries({location:'location',checkIn:'checkin', checkOut:'checkout', guests:'guests', roomCount:'rooms', bedType:'bedType'})) {
        const value = query.get(name) || query.get(alias);
        if (value) searchForm.elements[name].value = value;
    }
    checkIn.dispatchEvent(new Event('change'));
    minRange.value = query.get('minPrice') || 0;
    maxRange.value = query.get('maxPrice') || priceLimit;
    updatePriceRange();
    searchForm.requestSubmit();
});
