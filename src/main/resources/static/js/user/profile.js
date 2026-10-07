/**
 * 사이드바 프로필 메뉴 + 내 정보 모달 (조회 전용)
 * - htmx 히스토리 복원 때 body 가 통째로 교체될 수 있어, 요소를 미리 잡아두지 않고
 *   document 에 한 번만 위임 바인딩한 뒤 이벤트 시점에 요소를 찾는다.
 * - 내 정보는 한 번 받아 캐시하고 모달을 열 때마다 재사용한다.
 * - 서버 값은 모두 textContent 로 넣는다 (XSS 방지).
 */
(function () {
    'use strict';

    if (window.__profileBound) return;
    window.__profileBound = true;

    const MODAL_ID = 'my-info-modal';

    /** 진행 중이거나 끝난 내 정보 조회 (실패하면 null 로 되돌려 다시 시도할 수 있게 한다) */
    let myInfoPromise = null;
    /** 조회가 끝난 내 정보 */
    let myInfo = null;

    const $ = id => document.getElementById(id);

    /** 이름의 첫 글자를 아바타 글자로 쓴다 (이모지 등 서로게이트 쌍도 한 글자로) */
    function initialOf(name) {
        return (Array.from((name || '').trim())[0] || '?').toUpperCase();
    }

    /** 'YYYY-MM-DDTHH:mm...' → 'YYYY.MM.DD' */
    function formatDate(iso) {
        return iso ? iso.slice(0, 10).replaceAll('-', '.') : '-';
    }

    /** 값이 없으면 '-' 로 채운다 */
    function setText(id, value) {
        $(id).textContent = value || '-';
    }

    /** 프로필 메뉴가 열려 있는지 */
    function isMenuOpen() {
        return !!$('profile-menu') && !$('profile-menu').classList.contains('hidden');
    }

    /** 프로필 메뉴 열기/닫기 */
    function setMenuOpen(open) {
        const menu = $('profile-menu');
        if (!menu) return;
        menu.classList.toggle('hidden', !open);
        $('btn-profile').setAttribute('aria-expanded', String(open));
    }

    /** 사이드바 프로필에 이름·아바타를 채운다. 조회 전이면 서버가 렌더한 아이디를 쓴다 */
    function renderProfile() {
        const area = $('profile-area');
        if (!area) return;
        const name = myInfo?.userNm || area.dataset.loginId;
        $('profile-name').textContent = name;
        $('profile-avatar').textContent = initialOf(name);
    }

    /** 내 정보를 한 번만 조회한다. 동시에 여러 번 불려도 요청은 하나다 */
    function loadMyInfo() {
        if (!myInfoPromise) {
            myInfoPromise = requestJson('/user/ajax/me')
                .then(res => {
                    if (!res?.success || !res.data) throw new Error(res?.message || GENERIC_ERROR_MESSAGE);
                    myInfo = res.data;
                    renderProfile();
                    return myInfo;
                })
                .catch(err => {
                    myInfoPromise = null;
                    throw err;
                });
        }
        return myInfoPromise;
    }

    /** 동의 항목 목록을 그린다 */
    function renderConsents(consents) {
        $('my-info-consents').replaceChildren(...consents.map(c => {
            const li = document.createElement('li');
            li.className = 'flex items-center justify-between gap-3 px-3 py-2 rounded-lg bg-cream border border-cream-border text-xs';

            const label = document.createElement('span');
            label.className = 'text-ink';
            label.textContent = c.consentNm;

            const state = document.createElement('span');
            state.className = 'shrink-0 ' + (c.agreed ? 'text-ink font-semibold' : 'text-ink-soft');
            state.textContent = c.agreed == null ? '이력 없음'
                : `${c.agreed ? '동의' : '미동의'} · ${formatDate(c.agreedAt)}`;

            li.append(label, state);
            return li;
        }));
    }

    /** 모달 내용을 채운다 */
    function renderMyInfo(info) {
        $('my-info-avatar').textContent = initialOf(info.userNm);
        setText('my-info-name', info.userNm);
        setText('my-info-role', info.roleNm);
        setText('my-info-login-id', info.loginId);
        setText('my-info-nickname', info.nickname);
        setText('my-info-email', info.email);
        setText('my-info-joined', formatDate(info.joinedAt));
        renderConsents(info.consents || []);
    }

    /** 내 정보 모달을 연다. 세션 만료(로그인 HTML 응답) 등 내부 오류 문구는 노출하지 않는다 */
    async function openMyInfoModal() {
        setMenuOpen(false);
        let info;
        try {
            info = await loadMyInfo();
        } catch (err) {
            const safe = err instanceof SyntaxError ? '로그인이 만료되었을 수 있습니다. 새로고침 후 다시 시도해 주세요.' : err.message;
            Toast.error('내 정보를 불러오지 못했습니다.', safe || GENERIC_ERROR_MESSAGE);
            return;
        }
        renderMyInfo(info);
        Modal.open(MODAL_ID);
    }

    /** 프로필 영역·모달 클릭 위임 처리 */
    function handleDocumentClick(e) {
        if (e.target.closest('#btn-profile')) {
            setMenuOpen(!isMenuOpen());
            return;
        }
        if (e.target.closest('#btn-open-my-info')) {
            openMyInfoModal();
            return;
        }
        if (e.target.closest('[data-my-info-close]')) {
            Modal.close(MODAL_ID);
            return;
        }
        // 메뉴 바깥을 누르면 닫는다
        if (isMenuOpen() && !e.target.closest('#profile-area')) setMenuOpen(false);
    }

    /** Esc — 열려 있는 것만 닫는다 */
    function handleDocumentKeydown(e) {
        if (e.key !== 'Escape') return;
        if (isMenuOpen()) {
            setMenuOpen(false);
            $('btn-profile').focus();
        }
        const modal = $(MODAL_ID);
        if (modal && !modal.classList.contains('hidden')) Modal.close(MODAL_ID);
    }

    /** 이벤트를 document 에 한 번만 바인딩한다 */
    function bindProfileEvents() {
        document.addEventListener('click', handleDocumentClick);
        document.addEventListener('keydown', handleDocumentKeydown);
        // 히스토리 복원으로 사이드바가 다시 그려지면 메뉴를 닫힌 상태로, 이름은 캐시로 다시 채운다
        document.addEventListener('htmx:historyRestore', () => {
            setMenuOpen(false);
            renderProfile();
        });
    }

    bindProfileEvents();
    renderProfile();
    // 이름은 로드 직후 한 번만 채운다. 실패해도 아이디로 표시되고, 모달을 열 때 다시 시도하므로 여기서는 알리지 않는다
    loadMyInfo().catch(() => {});
})();
