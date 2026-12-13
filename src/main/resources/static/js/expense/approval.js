/**
 * 승인내역 화면.
 * templates/expense/approval.html 에서 사용한다.
 *
 * htmx는 화면 전환 시 이 조각의 스크립트를 전역에서 다시 실행하므로 IIFE로 감싼다.
 * 렌더 결과의 inline onclick에서 참조하는 핸들러만 window(ApprovalPage)로 노출한다.
 *
 * 카드 이용내역 업로드에서 매입구분 '승인'으로 들어온 지출(결제확정 전)을 /expense/approval/data 로 받아 보여 준다.
 * 수정·삭제는 지출 API(PUT/DELETE /expense/{id})를 쓰고, 수정은 카테고리·메모만 바꾼다
 * (카드·거래일을 바꾸면 결제확정 파일이 왔을 때 같은 건으로 찾지 못해 두 건이 된다).
 */
(function () {
    'use strict';

    // templates/expense/approval.html 의 컬럼 헤더와 같은 값이어야 한다
    const GRID = 'grid-template-columns:104px 140px 1fr 140px 112px 120px 80px';

    let approvals = [];
    let editingId = null;
    let deletingId = null;
    let submitting = false;   // 수정·삭제 요청 중복 방지

    /** 금액을 천 단위 구분 원화 문자열로 변환한다 */
    function formatWon(amount) {
        return `${Math.round(Number(amount)).toLocaleString('ko-KR')}원`;
    }

    /** 목록과 건수·합계를 다시 그린다 */
    function renderApprovals() {
        const total = approvals.reduce((sum, a) => sum + Number(a.amount), 0);
        document.getElementById('approval-count').textContent =
            approvals.length > 0 ? `총 ${approvals.length}건 · ${formatWon(total)}` : '총 0건';

        const box = document.getElementById('approval-list');
        if (approvals.length === 0) {
            box.innerHTML = `<p class="py-16 text-center text-sm text-ink-muted">결제확정을 기다리는 승인 건이 없어요</p>`;
            return;
        }

        box.innerHTML = approvals.map((a, i) => {
            const border = i < approvals.length - 1 ? 'border-b border-cream-border' : '';
            const installment = a.installmentMonths > 1 ? `<p class="text-2xs-1 text-ink-muted">${Number(a.installmentMonths)}개월</p>` : '';
            const memo = a.memo ? `<span class="block truncate text-xs text-ink-muted">${escapeHtml(a.memo)}</span>` : '';
            return `
                <div class="group grid items-center px-6 py-3.5 text-sm hover:bg-cream-subtle transition-colors ${border}" style="${GRID}">
                    <span class="text-xs text-ink-soft">${escapeHtml(a.expenseDt)}</span>
                    <span class="min-w-0 text-xs text-ink-soft"><span class="block truncate">${escapeHtml(a.accountNm) || '-'}</span></span>
                    <span class="min-w-0"><span class="block truncate text-ink">${escapeHtml(a.merchantNm)}</span>${memo}</span>
                    <span class="min-w-0 text-xs text-ink-soft"><span class="block truncate">${escapeHtml(a.bizTypeNm) || '-'}</span></span>
                    <span><span class="px-1.5 py-0.5 rounded-md bg-cream-subtle text-ink-soft text-2xs-1 font-semibold">${escapeHtml(a.categoryNm)}</span></span>
                    <span class="text-right"><span class="font-semibold text-ink">${formatWon(a.amount)}</span>${installment}</span>
                    <span class="flex justify-end gap-1.5 opacity-0 transition-opacity group-hover:opacity-100 focus-within:opacity-100">
                        <button type="button" title="수정" aria-label="수정" onclick="ApprovalPage.edit(${Number(a.expenseId)})"
                                class="inline-flex items-center justify-center w-7 h-7 rounded-lg bg-cream-surface text-ink-soft border border-cream-border hover:border-sage hover:text-sage transition-colors">
                            <svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M11 4H4a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2v-7M18.5 2.5a2.12 2.12 0 0 1 3 3L12 15l-4 1 1-4z"/></svg>
                        </button>
                        <button type="button" title="삭제" aria-label="삭제" onclick="ApprovalPage.confirmDelete(${Number(a.expenseId)})"
                                class="inline-flex items-center justify-center w-7 h-7 rounded-lg bg-cream-surface text-ink-soft border border-cream-border hover:border-blush hover:text-blush transition-colors">
                            <svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M3 6h18m-2 0v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6m3 0V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2"/></svg>
                        </button>
                    </span>
                </div>`;
        }).join('');
    }

    /** 승인 건 목록을 서버에서 다시 받아 그린다 */
    async function loadData() {
        try {
            approvals = await requestJson('/expense/approval/data');
            renderApprovals();
        } catch (e) {
            Toast.error('에러가 발생하였습니다.', e.message);
        }
    }

    /** 선택한 승인 건의 카테고리·메모로 수정 모달을 연다 */
    function openEditModal(id) {
        const approval = approvals.find(a => a.expenseId === id);
        if (!approval) return;

        editingId = id;
        document.getElementById('approval-modal-target').textContent =
            `${approval.expenseDt} · ${approval.merchantNm} · ${formatWon(approval.amount)}`;
        Dropdown.select('approval-category-dd', approval.categoryCd, approval.categoryNm);
        document.getElementById('approval-memo').value = approval.memo || '';
        Modal.open('approval-modal');
    }

    /** 수정 모달과 카테고리 드롭다운 패널을 닫는다 */
    function closeEditModal() {
        editingId = null;
        Dropdown.close('approval-category-dd');
        Modal.close('approval-modal');
    }

    /** 카테고리·메모만 바꿔 저장한다. 나머지 값은 기존 그대로 보내 지출 수정 API 를 재사용한다 */
    async function submitEdit() {
        const approval = approvals.find(a => a.expenseId === editingId);
        if (!approval || submitting) return;

        const categoryCd = Dropdown.getValue('approval-category-dd');
        if (!categoryCd) { Toast.error('카테고리를 선택해 주세요.'); return; }

        const body = JSON.stringify({
            accountId: approval.accountId,
            categoryCd,
            expenseDt: approval.expenseDt,
            amount: approval.amount,
            installmentMonths: approval.installmentMonths,
            merchantNm: approval.merchantNm,
            memo: document.getElementById('approval-memo').value.trim(),
            fileGroupId: approval.fileGroupId,
        });
        submitting = true;
        try {
            await requestJson(`/expense/${editingId}`, { method: 'PUT', body });
            closeEditModal();
            Toast.success('수정되었습니다.');
            await loadData();
        } catch (e) {
            Toast.error('에러가 발생하였습니다.', e.message);
        } finally {
            submitting = false;
        }
    }

    /** 삭제할 가맹점명을 표시하고 삭제 확인 모달을 연다 */
    function confirmDelete(id) {
        const approval = approvals.find(a => a.expenseId === id);
        if (!approval) return;

        deletingId = id;
        document.getElementById('approval-delete-name').textContent = approval.merchantNm || '';
        Modal.open('approval-delete-modal');
    }

    /** 삭제 확인 모달을 닫고 삭제 대상을 비운다 */
    function closeDeleteModal() {
        deletingId = null;
        Modal.close('approval-delete-modal');
    }

    /** 삭제 확인 시 승인 건을 삭제하고 목록을 갱신한다 */
    async function deleteApproval() {
        if (!deletingId || submitting) return;

        submitting = true;
        try {
            await requestJson(`/expense/${deletingId}`, { method: 'DELETE' });
            closeDeleteModal();
            Toast.delete('삭제되었습니다.');
            await loadData();
        } catch (e) {
            Toast.error('에러가 발생하였습니다.', e.message);
        } finally {
            submitting = false;
        }
    }

    document.getElementById('btn-close-approval-modal').addEventListener('click', closeEditModal);
    document.getElementById('btn-cancel-approval').addEventListener('click', closeEditModal);
    document.getElementById('btn-submit-approval').addEventListener('click', submitEdit);
    document.getElementById('btn-cancel-delete-approval').addEventListener('click', closeDeleteModal);
    document.getElementById('btn-confirm-delete-approval').addEventListener('click', deleteApproval);

    window.ApprovalPage = { edit: openEditModal, confirmDelete };

    loadData();
}());
