/**
 * 공통 툴팁
 * - 말줄임(.truncate)으로 잘린 글자에 마우스를 올리거나 키보드로 포커스하면 전체 내용을 띄운다.
 *   실제로 잘린 경우(scrollWidth > clientWidth)에만 뜨고, 다 보이는 글자에는 뜨지 않는다.
 * - 잘리지 않아도 설명을 보여 줄 요소에는 data-tooltip="문구" 를 단다 (예: 업로드 미리보기 행의 상태 사유).
 *   잘린 글자가 우선이고, 잘린 글자가 없을 때 가장 가까운 data-tooltip 을 띄운다.
 * - 브라우저 기본 title 툴팁과 겹치지 않도록 이 툴팁을 쓰는 요소에는 title 을 달지 않는다.
 *
 * 문서에 위임 이벤트 한 벌만 걸고 body 직속 툴팁 요소 하나를 재사용하므로,
 * htmx 화면 전환이나 innerHTML 로 다시 그린 목록에도 따로 바인딩할 필요가 없다.
 */
(function () {
    'use strict';

    const TOOLTIP_ID = 'app-tooltip';
    const SHOW_DELAY_MS = 350;   // 스쳐 지나갈 때는 뜨지 않게
    const GAP = 6;               // 대상과 툴팁 사이 간격(px)
    const EDGE = 8;              // 화면 가장자리 여백(px)
    const HANDOFF_MS = 120;      // 떠 있던 툴팁이 닫힌 직후 옆 대상으로 옮기면 지연 없이 띄우는 시간

    /**
     * 진한 ink 배경 + 밝은 글자. 사용자(cream)·관리자(admin) 화면 모두 ink 토큰을 같이 쓴다.
     * z-[70]은 모달(z-50)·로딩(z-[55])·토스트(z-[60]) 위에 떠야 하기 때문이다.
     * 보이고 숨기는 상태는 HIDDEN_CLASSES / VISIBLE_CLASSES 를 맞바꾼다.
     */
    const BASE_CLASSES = 'fixed left-0 top-0 z-[70] max-w-xs px-2.5 py-1.5 rounded-lg bg-ink text-cream-surface text-xs leading-relaxed break-words whitespace-pre-line shadow-soft-md pointer-events-none transition-[opacity,visibility] duration-150';
    const HIDDEN_CLASSES = ['invisible', 'opacity-0'];
    const VISIBLE_CLASSES = ['opacity-100'];

    let tooltipEl = null;
    let currentTarget = null;
    let showTimer = null;
    let lastLeftVisibleAt = 0;   // 떠 있던 툴팁의 대상에서 마우스·포커스가 떠난 시각
    let lastTouchAt = 0;         // 터치 뒤 브라우저가 흉내 내는 mouseover·focusin 을 무시하기 위한 시각

    /** 방금 터치로 생긴 이벤트인지 (터치 뒤 따라오는 마우스 흉내 이벤트) */
    function isAfterTouch() {
        return Date.now() - lastTouchAt < 800;
    }

    /** 툴팁 요소를 반환한다. 없으면 body 직속으로 만든다 (htmx가 교체하는 #main-content 밖) */
    function getTooltip() {
        if (!tooltipEl) {
            tooltipEl = document.createElement('div');
            tooltipEl.id = TOOLTIP_ID;
            tooltipEl.setAttribute('role', 'tooltip');
            tooltipEl.className = `${BASE_CLASSES} ${HIDDEN_CLASSES.join(' ')}`;
            document.body.appendChild(tooltipEl);
        }
        return tooltipEl;
    }

    /** 말줄임으로 실제 잘려 있는지 */
    function isTruncated(el) {
        return el.scrollWidth > el.clientWidth;
    }

    /**
     * 이벤트가 난 요소에서 툴팁을 띄울 대상을 찾는다.
     * 잘린 .truncate → 가장 가까운 [data-tooltip] 순서. 없으면 null.
     * @param {Element} origin
     * @returns {Element|null}
     */
    function resolveTarget(origin) {
        if (!(origin instanceof Element)) return null;

        const truncated = origin.closest('.truncate');
        if (truncated && isTruncated(truncated)) return truncated;

        const described = origin.closest('[data-tooltip]');
        return described && described.dataset.tooltip.trim() ? described : null;
    }

    /** 대상에 맞는 툴팁 문구 */
    function textOf(target) {
        return target.classList.contains('truncate') && isTruncated(target)
            ? target.textContent.trim() : target.dataset.tooltip.trim();
    }

    /** 대상 위쪽 가운데에 두고, 위 공간이 없으면 아래로, 좌우는 화면 안으로 보정한다 */
    function position(target) {
        const tip = getTooltip();
        const rect = target.getBoundingClientRect();
        const tipRect = tip.getBoundingClientRect();

        let top = rect.top - tipRect.height - GAP;
        if (top < EDGE) top = rect.bottom + GAP;

        const centered = rect.left + rect.width / 2 - tipRect.width / 2;
        const left = Math.min(Math.max(centered, EDGE), window.innerWidth - tipRect.width - EDGE);

        tip.style.transform = `translate(${Math.round(left)}px, ${Math.round(top)}px)`;
    }

    /** 대상의 툴팁을 바로 띄운다 */
    function show(target) {
        const text = textOf(target);
        if (!text) return;

        const tip = getTooltip();
        tip.textContent = text;
        position(target);
        tip.classList.remove(...HIDDEN_CLASSES);
        tip.classList.add(...VISIBLE_CLASSES);
        target.setAttribute('aria-describedby', TOOLTIP_ID);
    }

    /** 툴팁이 지금 떠 있는지 (예약 대기 중이 아닌) */
    function isShowing() {
        return currentTarget !== null && showTimer === null;
    }

    /** 대상에서 떠날 때 숨긴다. 떠 있던 중이면 시각을 남겨 옆 대상이 바로 이어받게 한다 */
    function leave() {
        if (isShowing()) lastLeftVisibleAt = Date.now();
        hide();
    }

    /** 예약된 표시를 취소하고 툴팁을 숨긴다 */
    function hide() {
        clearTimeout(showTimer);
        showTimer = null;
        if (currentTarget) currentTarget.removeAttribute('aria-describedby');
        currentTarget = null;
        if (!tooltipEl) return;
        tooltipEl.classList.remove(...VISIBLE_CLASSES);
        tooltipEl.classList.add(...HIDDEN_CLASSES);
    }

    /**
     * 대상이 바뀌면 툴팁을 다시 예약한다.
     * 이미 하나가 떠 있었으면(방금 떠난 경우 포함) 옆 대상으로 옮길 때 지연 없이 바로 바꾼다.
     * 마우스·Tab 이동은 mouseout·focusout 이 먼저 와서 툴팁이 이미 닫혀 있으므로 lastLeftVisibleAt 으로 판단한다.
     */
    function activate(target) {
        if (target === currentTarget) return;
        const wasVisible = isShowing() || Date.now() - lastLeftVisibleAt < HANDOFF_MS;
        hide();
        if (!target) return;

        currentTarget = target;
        if (wasVisible) {
            show(target);
            return;
        }
        showTimer = setTimeout(() => {
            showTimer = null;
            // 지연 사이에 목록이 다시 그려져 대상이 사라졌을 수 있다
            if (currentTarget === target && target.isConnected) show(target);
        }, SHOW_DELAY_MS);
    }

    document.addEventListener('mouseover', (e) => {
        if (!isAfterTouch()) activate(resolveTarget(e.target));
    });

    // 대상 바깥(자식이 아닌 곳)으로 나갈 때만 숨긴다
    document.addEventListener('mouseout', (e) => {
        if (currentTarget && !currentTarget.contains(e.relatedTarget)) leave();
    });

    // 키보드 포커스: 버튼 안의 잘린 글자(첨부파일명 등)도 찾는다. 마우스 클릭으로 생긴 포커스(:focus-visible 아님)는 무시
    document.addEventListener('focusin', (e) => {
        const origin = e.target;
        if (isAfterTouch() || !(origin instanceof Element) || !origin.matches(':focus-visible')) return;
        const inner = origin.querySelector('.truncate');
        activate(resolveTarget(origin) || (inner && isTruncated(inner) ? inner : null));
    });
    document.addEventListener('focusout', leave);

    // 누르면 닫는다. 터치(hover 없음)는 잘린 글자를 탭하면 바로 띄우고, 다시 탭하거나 다른 곳을 탭하면 닫는다
    document.addEventListener('pointerdown', (e) => {
        if (e.pointerType === 'touch') lastTouchAt = Date.now();
        const target = e.pointerType === 'touch' ? resolveTarget(e.target) : null;
        if (!target || target === currentTarget) { hide(); return; }
        hide();
        currentTarget = target;
        show(target);
    });

    // 길게 누른 뒤 떼어도 흉내 이벤트를 무시하도록 뗀 시각으로 다시 잡는다
    document.addEventListener('pointerup', (e) => {
        if (e.pointerType === 'touch') lastTouchAt = Date.now();
    });

    // 스크롤·Esc·화면 전환 때는 위치가 어긋나거나 대상이 사라지므로 닫는다
    document.addEventListener('scroll', hide, true);
    document.addEventListener('keydown', (e) => { if (e.key === 'Escape') hide(); });
    document.addEventListener('htmx:beforeSwap', hide);
}());
