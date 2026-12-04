/**
 * 공통 년·월 선택기 (cream 테마).
 * 월 라벨 버튼을 누르면 아래에 연도 이동 + 12개월 격자를 띄우고, 고른 'YYYY-MM' 을 onSelect 로 넘긴다.
 * 모양은 calendar.js 의 월 선택 화면(renderMonthBody)과 같은 클래스를 쓴다.
 *
 * 사용법:
 *   MonthPicker.attach('ex-month-btn', {
 *       getValue: () => exTargetMonth,          // 현재 선택 'YYYY-MM'
 *       getMax:   () => IN_CURRENT_MONTH,       // 고를 수 있는 마지막 달 (없으면 생략)
 *       onSelect: ym => goExMonth(ym),
 *   });
 *
 * 패널은 한 번에 하나만 열리고, 조상의 overflow 에 잘리지 않도록 body 에 붙인다.
 */
const MonthPicker = (() => {

    const PANEL_ID = 'month-picker-panel';
    const IC_CHEVL = '<svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M15 18l-6-6 6-6"/></svg>';
    const IC_CHEVR = '<svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M9 18l6-6-6-6"/></svg>';
    const NAV_BTN = 'w-7 h-7 rounded-lg hover:bg-cream-subtle flex items-center justify-center text-ink-soft transition-colors disabled:opacity-30 disabled:cursor-not-allowed disabled:hover:bg-transparent';
    // 굵기는 상태별로 준다 (font-medium·font-bold 가 함께 있으면 CSS 순서로 굵기가 정해진다).
    // 테두리는 항상 두고 색만 바꿔 '이번 달' 칸만 2px 커지지 않게 한다
    const MONTH_BTN = 'py-2 rounded-xl text-xs border border-transparent transition-colors';

    // 열려 있는 선택기: { btn, opts, year }
    let current = null;

    /** 오늘이 속한 'YYYY-MM' */
    function thisMonth() {
        const d = new Date();
        return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}`;
    }

    /** 연도·월(1~12) → 'YYYY-MM' */
    function toYearMonth(year, month) {
        return `${year}-${String(month).padStart(2, '0')}`;
    }

    /** 공용 패널을 반환한다. 없으면 만들어 body 에 붙인다 */
    function getPanel() {
        let panel = document.getElementById(PANEL_ID);
        if (!panel) {
            panel = document.createElement('div');
            panel.id = PANEL_ID;
            panel.className = 'hidden fixed z-50 anim-slideDown';
            panel.addEventListener('click', handlePanelClick);
            document.body.appendChild(panel);
        }
        return panel;
    }

    /** 현재 연도의 12개월 격자를 그린다. max 이후 달·연도 이동은 막는다 */
    function render() {
        const { year, opts } = current;
        const selected = opts.getValue();
        const max = opts.getMax ? opts.getMax() : '';
        const maxYear = max ? Number(max.slice(0, 4)) : Infinity;
        const now = thisMonth();

        const months = Array.from({ length: 12 }, (_, i) => {
            const ym = toYearMonth(year, i + 1);
            const disabled = max && ym > max;
            const cls = ym === selected ? `${MONTH_BTN} font-bold bg-sage text-white`
                      : disabled         ? `${MONTH_BTN} font-medium text-ink-muted opacity-30 cursor-not-allowed`
                      : ym === now       ? `${MONTH_BTN} font-medium border-sage text-sage hover:bg-sage-light`
                      :                    `${MONTH_BTN} font-medium text-ink hover:bg-sage-light hover:text-sage`;
            return `<button type="button" data-month="${ym}" class="${cls}"${disabled ? ' disabled' : ''}>${i + 1}월</button>`;
        }).join('');

        getPanel().innerHTML = `
            <div class="bg-cream-surface border border-cream-border rounded-2xl shadow-xl p-4 w-64">
                <div class="flex items-center justify-between mb-4">
                    <button type="button" data-year-step="-1" title="이전 해" class="${NAV_BTN}">${IC_CHEVL}</button>
                    <span class="text-sm font-semibold text-ink">${year}년</span>
                    <button type="button" data-year-step="1" title="다음 해" class="${NAV_BTN}"${year >= maxYear ? ' disabled' : ''}>${IC_CHEVR}</button>
                </div>
                <div class="grid grid-cols-3 gap-1.5">${months}</div>
                <div class="mt-3 pt-3 border-t border-cream-border">
                    <button type="button" data-month="${now}"${max && now > max ? ' disabled' : ''} class="w-full disabled:opacity-30 disabled:cursor-not-allowed py-1.5 rounded-lg text-xs font-semibold bg-sage-light text-sage hover:bg-sage hover:text-white transition-colors border border-transparent">이번 달</button>
                </div>
            </div>`;
    }

    /** 버튼 아래에 붙인다. 아래 공간이 모자라면 위로 펼친다 (dropdown.js 와 같은 규칙) */
    function position(panel, btn) {
        const rect = btn.getBoundingClientRect();
        panel.style.left = `${rect.left}px`;
        const height = panel.offsetHeight;
        const flipUp = rect.bottom + 6 + height > window.innerHeight && rect.top - 6 - height >= 0;
        panel.style.top = `${flipUp ? rect.top - 6 - height : rect.bottom + 6}px`;
    }

    /** 선택된 달의 연도로 패널을 그려 버튼 아래에 연다 */
    function open(btn, opts) {
        const selected = opts.getValue();
        current = { btn, opts, year: Number(selected.slice(0, 4)) };
        render();
        const panel = getPanel();
        panel.classList.remove('hidden');
        position(panel, btn);
        btn.setAttribute('aria-expanded', 'true');
    }

    /** 열려 있는 패널을 닫는다 */
    function close() {
        if (!current) return;
        current.btn.setAttribute('aria-expanded', 'false');
        current = null;
        getPanel().classList.add('hidden');
    }

    /** 패널 안 클릭 — 연도 이동 또는 월 선택 (패널은 매번 다시 그리므로 위임으로 받는다) */
    function handlePanelClick(e) {
        if (!current) return;
        const yearBtn = e.target.closest('[data-year-step]');
        if (yearBtn && !yearBtn.disabled) {
            current.year += Number(yearBtn.dataset.yearStep);
            render();
            return;
        }
        const monthBtn = e.target.closest('[data-month]');
        if (!monthBtn || monthBtn.disabled) return;
        const ym = monthBtn.dataset.month;
        const max = current.opts.getMax ? current.opts.getMax() : '';
        const { opts } = current;
        close();
        // '이번 달' 버튼도 max 를 넘으면 무시, 이미 보고 있는 달이면 다시 조회하지 않는다
        if ((max && ym > max) || ym === opts.getValue()) return;
        opts.onSelect(ym);
    }

    /** 월 라벨 버튼에 선택기를 연결한다 (opts: getValue, getMax?, onSelect). htmx 재진입 시 새 버튼으로 다시 호출한다 */
    function attach(btnId, opts) {
        const btn = document.getElementById(btnId);
        // 같은 버튼에 두 번 붙으면 클릭 한 번에 열렸다 닫히므로 막는다
        if (!btn || btn.dataset.monthPickerBound) return;
        btn.dataset.monthPickerBound = '1';
        btn.setAttribute('aria-haspopup', 'dialog');
        btn.setAttribute('aria-expanded', 'false');
        btn.addEventListener('click', () => {
            if (current && current.btn === btn) close();
            else open(btn, opts);
        });
    }

    // 바깥 클릭·Esc·스크롤·화면 전환 시 닫는다
    document.addEventListener('mousedown', e => {
        if (!current) return;
        if (getPanel().contains(e.target) || current.btn.contains(e.target)) return;
        close();
    });
    document.addEventListener('keydown', e => { if (e.key === 'Escape') close(); });
    window.addEventListener('resize', close);
    // 스크롤하면 버튼에서 떨어지므로 닫는다 (패널 안 스크롤은 제외)
    document.addEventListener('scroll', e => {
        if (current && !getPanel().contains(e.target)) close();
    }, { capture: true, passive: true });
    document.addEventListener('htmx:beforeSwap', close);

    return { attach, close };
})();
