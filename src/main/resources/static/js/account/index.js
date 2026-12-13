/**
 * 계좌 · 카드관리 화면.
 * templates/account/index.html 에서 사용한다.
 *
 * htmx는 화면 전환 시 이 조각의 스크립트를 전역에서 다시 실행하므로 IIFE로 감싼다.
 * 렌더 결과의 inline onclick에서 참조하는 핸들러만 window(AccountPage)로 노출한다.
 *
 * 계좌 목록과 결제수단별 고정지출 요약은 /account/data 한 번으로 받고(서버 집계),
 * 우측 하단의 연결된 고정지출은 선택할 때마다 /fixed-expense/data?accountId= 로 받는다.
 */
(function () {
    'use strict';

    // ACCOUNT_TYPE_CD -> 배지·막대 색 자동 배정 (TB_CO_CODE_ACCOUNTTYPE 기준). 사용자가 색을 고르지 않는 것이 디자인 토큰 정책이다.
    // 카드=blush(지출·부채), 계좌=sage, 현금=중립.
    const TYPE_STYLE = {
        ACCOUNTTYPE_001: { badge: 'bg-blush-light text-blush',     bar: 'bg-blush' },     // 카드
        ACCOUNTTYPE_002: { badge: 'bg-sage-light text-sage',       bar: 'bg-sage' },      // 계좌
        ACCOUNTTYPE_003: { badge: 'bg-cream-subtle text-ink-soft', bar: 'bg-ink-muted' }, // 현금
    };
    const DEFAULT_STYLE = { badge: 'bg-cream-subtle text-ink-soft', bar: 'bg-ink-muted' };
    // 미사용(만료 카드·해지 계좌)은 유형과 관계없이 중립색으로 흐리게 보인다
    const UNUSED_STYLE = { badge: 'bg-cream-subtle text-ink-soft' };

    const TYPE_CARD = 'ACCOUNTTYPE_001';   // 카드: 카드번호 3자리 입력 가능
    const TYPE_CASH = 'ACCOUNTTYPE_003';   // 현금: 발급기관 없음
    const CARD_MATCH_PATTERN = /^\d{3}$/;

    // 사용여부 전환 버튼 아이콘 — 사용 중이면 '멈춤'(미사용으로), 미사용이면 '되돌리기'(다시 사용)
    const ICON_PAUSE = '<svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><circle cx="12" cy="12" r="10"/><path d="M10 15V9m4 6V9"/></svg>';
    const ICON_RESUME = '<svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M3 12a9 9 0 1 0 3-6.7L3 8"/><path d="M3 3v5h5"/></svg>';

    let accounts = [];
    let summary = { monthlyTotal: 0, accounts: [] };
    let statByAccount = new Map();   // accountId(null = 계좌 미지정) -> { linkedCount, monthlyTotal }
    let selectedId = null;
    let editingId = null;
    let deletingId = null;
    const togglingIds = new Set();   // 사용여부 전환 요청이 진행 중인 계좌ID

    /** 발급기관 셀 표시값 — 카드이고 3자리가 있으면 '신한 · 562*' 형태 */
    function issuerLabel(account) {
        if (!account.issuerNm) return '';
        const showMatchNo = account.accountTypeCd === TYPE_CARD && account.cardMatchNo;
        return showMatchNo ? `${account.issuerNm} · ${account.cardMatchNo}*` : account.issuerNm;
    }

    /** 금액을 천 단위 구분 원화 문자열로 변환한다 */
    function formatWon(amount) {
        return `${Math.round(Number(amount)).toLocaleString('ko-KR')}원`;
    }

    /** 사용 중인 계좌인지 (USE_AT=Y) */
    function isActive(account) {
        return account.useAt === 'Y';
    }

    /** 해당 계좌의 종료되지 않은 연결 고정지출 건수 (서버 집계) */
    function linkedCountOf(accountId) {
        return statByAccount.get(accountId)?.linkedCount ?? 0;
    }

    /** 유형·키워드 필터를 적용한 계좌 목록 */
    function filteredAccounts() {
        const typeCd = Dropdown.getValue('account-type-filter');
        const keyword = document.getElementById('account-keyword').value.trim().toLowerCase();
        return accounts.filter(a =>
            (!typeCd || a.accountTypeCd === typeCd) &&
            (!keyword || (a.accountNm || '').toLowerCase().includes(keyword)));
    }

    /** 왼쪽 계좌·카드 목록을 다시 그린다 */
    function renderAccounts() {
        const list = filteredAccounts();
        const unusedCount = list.filter(a => !isActive(a)).length;
        document.getElementById('account-count').textContent = unusedCount > 0 ? `총 ${list.length}개 · 미사용 ${unusedCount}개` : `총 ${list.length}개`;

        const box = document.getElementById('account-list');
        if (list.length === 0) {
            box.innerHTML = `<p class="py-16 text-center text-sm text-ink-muted">등록된 계좌·카드가 없어요</p>`;
            return;
        }

        box.innerHTML = list.map((a, i) => {
            const border = i < list.length - 1 ? 'border-b border-cream-border' : '';
            const active = isActive(a);
            const isSelected = a.accountId === selectedId;
            // 미사용은 서버가 맨 아래로 정렬해 준다. 대비(AA)를 지키려고 opacity 대신 muted 토큰으로 흐리게 보인다.
            // ink-muted 는 흰 배경에서만 AA 를 넘으므로, 미사용 행은 hover 배경을 주지 않고 선택(sage-light)되면 ink-soft 로 올린다
            const selected = isSelected ? 'bg-sage-light' : (active ? 'hover:bg-cream-subtle' : '');
            const style = active ? (TYPE_STYLE[a.accountTypeCd] || DEFAULT_STYLE) : UNUSED_STYLE;
            const mutedColor = isSelected ? 'text-ink-soft' : 'text-ink-muted';
            const nameColor = active ? 'text-ink' : mutedColor;
            const subColor = active ? 'text-ink-soft' : mutedColor;
            const linkedCount = linkedCountOf(a.accountId);
            return `
                <div class="group grid items-center px-6 py-4 cursor-pointer transition-colors ${selected} ${border}" style="grid-template-columns:1fr 88px 140px 72px 128px"
                     onclick="AccountPage.select(${a.accountId})">
                    <span class="flex items-center gap-1.5 min-w-0">
                        <span class="text-sm ${nameColor} truncate">${escapeHtml(a.accountNm)}</span>
                        ${active ? '' : `<span class="shrink-0 px-1.5 py-0.5 rounded-md border border-cream-border text-2xs-1 font-semibold text-ink-soft">미사용</span>`}
                    </span>
                    <span><span class="px-1.5 py-0.5 rounded-md text-2xs-1 font-semibold ${style.badge}">${escapeHtml(a.accountTypeNm) || '-'}</span></span>
                    <span class="text-sm ${subColor} truncate">${escapeHtml(issuerLabel(a)) || '-'}</span>
                    <span class="text-sm ${subColor} text-right">${linkedCount}건</span>
                    <span class="flex justify-end gap-1.5 opacity-0 transition-opacity group-hover:opacity-100 focus-within:opacity-100">
                        <button type="button" title="수정" onclick="event.stopPropagation();AccountPage.edit(${a.accountId})"
                                class="inline-flex items-center justify-center w-7 h-7 rounded-lg bg-cream-surface text-ink-soft border border-cream-border hover:border-sage hover:text-sage transition-colors">
                            <svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M11 4H4a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2v-7M18.5 2.5a2.12 2.12 0 0 1 3 3L12 15l-4 1 1-4z"/></svg>
                        </button>
                        <button type="button" title="${active ? '미사용으로 전환' : '다시 사용'}" aria-label="${active ? '미사용으로 전환' : '다시 사용'}" onclick="event.stopPropagation();AccountPage.toggleUse(${a.accountId})"
                                class="inline-flex items-center justify-center w-7 h-7 rounded-lg bg-cream-surface text-ink-soft border border-cream-border hover:border-sage hover:text-sage transition-colors">
                            ${active ? ICON_PAUSE : ICON_RESUME}
                        </button>
                        <button type="button" title="삭제" onclick="event.stopPropagation();AccountPage.confirmDelete(${a.accountId})"
                                class="inline-flex items-center justify-center w-7 h-7 rounded-lg bg-cream-surface text-ink-soft border border-cream-border hover:border-blush hover:text-blush transition-colors">
                            <svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M3 6h18m-2 0v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6m3 0V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2"/></svg>
                        </button>
                    </span>
                </div>`;
        }).join('');
    }

    /** 우측 상단: 이번 달 결제 예정 합계와 결제수단별 비중 막대 (필터와 무관하게 전체 기준, 서버 정렬 순서 유지) */
    function renderSummary() {
        const rows = summary.accounts;
        const total = Number(summary.monthlyTotal);
        const linkedCount = rows.reduce((sum, r) => sum + r.linkedCount, 0);
        const methodCount = rows.filter(r => r.accountId !== null).length;

        document.getElementById('account-monthly-total').textContent = formatWon(total);
        document.getElementById('account-summary-meta').textContent = `연결된 고정지출 ${linkedCount}건 · 결제수단 ${methodCount}개`;

        const box = document.getElementById('account-share-list');
        if (rows.length === 0) {
            box.innerHTML = `<p class="text-xs text-ink-muted">고정지출에 연결된 계좌·카드가 없어요</p>`;
            return;
        }
        box.innerHTML = rows.map(r => {
            const account = accounts.find(a => a.accountId === r.accountId);
            const name = r.accountId === null ? '계좌 미지정' : (account?.accountNm || '-');
            const rate = total > 0 ? Math.round((Number(r.monthlyTotal) / total) * 100) : 0;
            const style = TYPE_STYLE[account?.accountTypeCd] || DEFAULT_STYLE;
            return `
                <div>
                    <div class="flex items-baseline justify-between gap-3 mb-1">
                        <span class="text-xs text-ink-soft truncate">${escapeHtml(name)}</span>
                        <span class="shrink-0 text-xs text-ink-muted"><span class="font-semibold text-ink">${formatWon(r.monthlyTotal)}</span> · ${rate}%</span>
                    </div>
                    <div class="h-1.5 rounded-full bg-cream-subtle overflow-hidden">
                        <div class="h-full rounded-full ${style.bar}" style="width:${rate}%"></div>
                    </div>
                </div>`;
        }).join('');
    }

    /** 우측 하단: 선택한 계좌에 연결된 고정지출 목록을 그린다. account 가 없으면 선택 안내를 보여준다 */
    function renderLinked(account, linked) {
        const title = document.getElementById('account-linked-title');
        const box = document.getElementById('account-linked-list');

        if (!account) {
            title.textContent = '';
            box.innerHTML = `<p class="py-12 text-center text-sm text-ink-muted">왼쪽에서 계좌·카드를 선택하세요</p>`;
            return;
        }

        title.textContent = account.accountNm || '';
        if (linked.length === 0) {
            box.innerHTML = `<p class="py-12 text-center text-sm text-ink-muted">연결된 고정지출이 없어요</p>`;
            return;
        }

        box.innerHTML = linked.map((fe, i) => {
            const border = i < linked.length - 1 ? 'border-b border-cream-border' : '';
            const meta = [fe.expenseCycleNm, fe.nextDueDt ? `다음 ${fe.nextDueDt}` : null].filter(Boolean).map(escapeHtml).join(' · ');
            return `
                <div class="flex items-center gap-4 px-6 py-3.5 ${border}">
                    <div class="flex-1 min-w-0">
                        <p class="flex items-center gap-1.5 text-sm text-ink">
                            <span class="truncate">${escapeHtml(fe.content)}</span>
                            ${fe.autoPayAt === 'Y' ? `<span class="shrink-0 px-1.5 py-0.5 rounded-md bg-sage-light text-sage text-2xs-1 font-semibold">자동</span>` : ''}
                        </p>
                        <p class="text-xs text-ink-muted mt-0.5">${meta || '-'}</p>
                    </div>
                    <span class="shrink-0 text-sm font-semibold text-ink">${formatWon(fe.amount)}</span>
                </div>`;
        }).join('');
    }

    /** 선택한 계좌의 종료되지 않은 고정지출을 받아 다음 결제일 순으로 그린다 */
    async function loadLinked() {
        const account = accounts.find(a => a.accountId === selectedId);
        if (!account) { renderLinked(null); return; }

        // 응답 전까지 이전 계좌의 목록이 남아 선택한 행과 어긋나 보이지 않도록 먼저 비운다
        document.getElementById('account-linked-title').textContent = account.accountNm || '';
        document.getElementById('account-linked-list').innerHTML = `<p class="py-12 text-center text-sm text-ink-muted">불러오는 중...</p>`;

        const requestedId = selectedId;
        try {
            const list = await requestJson(`/fixed-expense/data?accountId=${encodeURIComponent(requestedId)}`);
            if (requestedId !== selectedId) return;   // 응답 전에 다른 계좌를 선택했으면 늦게 온 응답은 버린다
            const linked = list.filter(fe => !fe.ended)
                .sort((x, y) => String(x.nextDueDt || '9999').localeCompare(String(y.nextDueDt || '9999')));
            renderLinked(account, linked);
        } catch (e) {
            if (requestedId !== selectedId) return;   // 이미 다른 계좌로 넘어갔으면 늦게 온 실패도 알리지 않는다
            Toast.error('에러가 발생하였습니다.', e.message);
        }
    }

    /** 계좌 목록과 결제수단별 요약을 서버 최신 데이터로 받아 화면 전체를 다시 그린다 */
    async function loadData() {
        try {
            const data = await requestJson('/account/data');
            accounts = data.accounts;
            summary = data.fixedExpenseSummary;
            statByAccount = new Map(summary.accounts.map(s => [s.accountId, s]));
            if (!accounts.some(a => a.accountId === selectedId)) selectedId = accounts[0]?.accountId ?? null;
            renderAccounts();
            renderSummary();
        } catch (e) {
            Toast.error('에러가 발생하였습니다.', e.message);
            return;
        }
        await loadLinked();
    }

    /** 행 선택 — 우측 연결된 고정지출을 해당 계좌로 바꾼다 */
    function selectAccount(id) {
        selectedId = id;
        renderAccounts();
        loadLinked();
    }

    /** 유형·이름 검색 조건을 초기화하고 목록을 다시 그린다 */
    function resetSearch() {
        Dropdown.reset('account-type-filter');
        document.getElementById('account-keyword').value = '';
        renderAccounts();
    }

    /** 선택한 유형에 맞춰 카드번호 3자리·발급기관 필드의 표시를 갱신한다 */
    function syncTypeFields() {
        const typeCd = Dropdown.getValue('account-type-dd');
        document.getElementById('account-card-match-field').classList.toggle('hidden', typeCd !== TYPE_CARD);
        document.getElementById('account-default-category-field').classList.toggle('hidden', typeCd !== TYPE_CARD);
        document.getElementById('account-issuer-field').classList.toggle('hidden', typeCd === TYPE_CASH);
        if (typeCd === TYPE_CASH) Dropdown.reset('account-issuer-dd');
    }

    /** 카드번호 3자리 입력에서 숫자 외 문자를 제거한다 */
    function handleCardMatchInput(e) {
        e.target.value = e.target.value.replace(/\D/g, '');
    }

    /** 추가 모달을 초기 상태로 열고 편집 대상을 비운다 */
    function openAddModal() {
        editingId = null;
        document.getElementById('account-modal-title').textContent = '계좌·카드 추가';
        document.getElementById('btn-submit-account').textContent = '추가하기';
        Dropdown.reset('account-type-dd');
        Dropdown.reset('account-issuer-dd');
        document.getElementById('account-nm').value = '';
        document.getElementById('account-card-match-no').value = '';
        Dropdown.reset('account-default-category-dd');
        document.getElementById('account-memo').value = '';
        syncTypeFields();
        Modal.open('account-modal');
    }

    /** id에 해당하는 계좌 값을 채워 수정 모달을 연다 */
    function openEditModal(id) {
        const account = accounts.find(a => a.accountId === id);
        if (!account) return;

        editingId = id;
        document.getElementById('account-modal-title').textContent = '계좌·카드 수정';
        document.getElementById('btn-submit-account').textContent = '저장하기';
        Dropdown.select('account-type-dd', account.accountTypeCd || '', account.accountTypeNm || '선택');
        document.getElementById('account-nm').value = account.accountNm || '';
        if (account.issuerCd) Dropdown.select('account-issuer-dd', account.issuerCd, account.issuerNm || account.issuerCd);
        else Dropdown.reset('account-issuer-dd');
        document.getElementById('account-card-match-no').value = account.cardMatchNo || '';
        // 그 사이 미사용이 된 카테고리는 옵션에 없지만 라벨로 보여 주고 값도 그대로 보낸다 (서버는 존재 여부만 확인)
        if (account.defaultCategoryCd) Dropdown.select('account-default-category-dd', account.defaultCategoryCd, account.defaultCategoryNm || account.defaultCategoryCd);
        else Dropdown.reset('account-default-category-dd');
        document.getElementById('account-memo').value = account.memo || '';
        syncTypeFields();
        Modal.open('account-modal');
    }

    /** 계좌 모달과 유형·발급기관 드롭다운 패널을 닫는다 */
    function closeModal() {
        Modal.close('account-modal');
        document.getElementById('account-type-dd-dd')?.classList.add('hidden');
        document.getElementById('account-issuer-dd-dd')?.classList.add('hidden');
        document.getElementById('account-default-category-dd-dd')?.classList.add('hidden');
    }

    /** 입력값을 검증하고 편집 여부에 따라 계좌를 저장한 뒤 목록을 갱신한다 */
    async function submitAccount() {
        const accountTypeCd = Dropdown.getValue('account-type-dd');
        const accountNm = document.getElementById('account-nm').value.trim();
        const issuerCd = Dropdown.getValue('account-issuer-dd');
        const cardMatchNo = accountTypeCd === TYPE_CARD ? document.getElementById('account-card-match-no').value.trim() : '';
        const defaultCategoryCd = accountTypeCd === TYPE_CARD ? Dropdown.getValue('account-default-category-dd') : '';
        const memo = document.getElementById('account-memo').value.trim();

        if (!accountTypeCd || !accountNm) { Toast.error('유형과 이름을 입력해주세요.'); return; }
        if (cardMatchNo && !CARD_MATCH_PATTERN.test(cardMatchNo)) { Toast.error('카드번호 3자리는 숫자 3자리로 입력해 주세요.'); return; }
        if (cardMatchNo && !issuerCd) { Toast.error('카드번호 3자리를 입력하면 발급기관을 선택해야 합니다.'); return; }

        const body = JSON.stringify({ accountTypeCd, accountNm, issuerCd, cardMatchNo, defaultCategoryCd, memo });
        try {
            if (editingId) {
                await requestJson(`/account/${editingId}`, { method: 'PUT', body });
                Toast.success('수정되었습니다.');
            } else {
                await requestJson('/account', { method: 'POST', body });
                Toast.success('추가되었습니다.');
            }
            closeModal();
            await loadData();
        } catch (e) {
            Toast.error('에러가 발생하였습니다.', e.message);
        }
    }

    /**
     * 사용 ↔ 미사용 전환. 진행 중인 고정지출이 걸린 계좌는 서버가 막고 이유를 돌려준다.
     * 같은 행을 빠르게 두 번 눌러 요청이 겹치지 않도록 진행 중인 계좌는 무시한다.
     */
    async function toggleUse(id) {
        const account = accounts.find(a => a.accountId === id);
        if (!account || togglingIds.has(id)) return;

        const useAt = isActive(account) ? 'N' : 'Y';
        togglingIds.add(id);
        try {
            await requestJson(`/account/${id}/use-at`, { method: 'PATCH', body: JSON.stringify({ useAt }) });
            Toast.success('수정되었습니다.', useAt === 'N' ? '미사용 상태입니다.' : '다시 사용 중입니다.');
            await loadData();
        } catch (e) {
            Toast.error('에러가 발생하였습니다.', e.message);
        } finally {
            togglingIds.delete(id);
        }
    }

    /** 삭제할 계좌명과 연결 건수를 표시하고 삭제 확인 모달을 연다 */
    function confirmDelete(id) {
        const account = accounts.find(a => a.accountId === id);
        if (!account) return;

        deletingId = id;
        // 연결 건수는 종료되지 않은 고정지출만 센다. 서버는 지난 고정지출·수입·지출 내역이 있어도 삭제를 막으므로 0건일 때도 안내한다
        const linkedCount = linkedCountOf(id);
        document.getElementById('account-delete-name').textContent = account.accountNm || '';
        document.getElementById('account-delete-hint').textContent = linkedCount > 0
            ? `진행 중인 고정지출 ${linkedCount}건이 있어 삭제할 수 없어요. 결제수단을 먼저 바꿔 주세요.`
            : isActive(account)
                ? '내역에 쓰인 계좌는 삭제할 수 없어요. 더 이상 쓰지 않는다면 미사용으로 바꿔 주세요.'
                : '내역에 쓰인 계좌는 삭제할 수 없어요.';
        Modal.open('account-delete-modal');
    }

    /** 삭제 확인 모달을 닫고 삭제 대상을 비운다 */
    function closeDeleteModal() {
        deletingId = null;
        Modal.close('account-delete-modal');
    }

    /** 삭제 확인 시 계좌를 삭제하고 목록을 갱신한다 */
    async function deleteAccount() {
        if (!deletingId) return;

        try {
            await requestJson(`/account/${deletingId}`, { method: 'DELETE' });
            closeDeleteModal();
            Toast.delete('삭제되었습니다.');
            await loadData();
        } catch (e) {
            Toast.error('에러가 발생하였습니다.', e.message);
        }
    }

    document.getElementById('btn-account-search').addEventListener('click', renderAccounts);
    document.getElementById('btn-account-search-reset').addEventListener('click', resetSearch);
    document.getElementById('account-keyword').addEventListener('keydown', e => { if (e.key === 'Enter') renderAccounts(); });
    document.getElementById('btn-open-account-modal').addEventListener('click', openAddModal);
    document.getElementById('btn-close-account-modal').addEventListener('click', closeModal);
    document.getElementById('btn-cancel-account').addEventListener('click', closeModal);
    document.getElementById('btn-submit-account').addEventListener('click', submitAccount);
    document.getElementById('account-card-match-no').addEventListener('input', handleCardMatchInput);
    document.getElementById('btn-clear-account-default-category').addEventListener('click', () => Dropdown.reset('account-default-category-dd'));
    // Dropdown 에는 change 이벤트가 없어 유형 wrap 의 data-value 변경을 관찰한다 (wrap 은 화면과 함께 교체되므로 리스너가 중복되지 않는다)
    new MutationObserver(syncTypeFields).observe(document.getElementById('account-type-dd-wrap'), { attributes: true, attributeFilter: ['data-value'] });
    document.getElementById('btn-cancel-delete-account').addEventListener('click', closeDeleteModal);
    document.getElementById('btn-confirm-delete-account').addEventListener('click', deleteAccount);

    window.AccountPage = { select: selectAccount, edit: openEditModal, toggleUse, confirmDelete };

    loadData();
}());
