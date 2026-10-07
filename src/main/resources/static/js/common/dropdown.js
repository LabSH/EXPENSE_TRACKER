const Dropdown = (() => {

    /** 열림 상태에 맞춰 화살표(chevron)를 위/아래로 회전시킨다 */
    function setChevron(id, open) {
        const chevron = document.getElementById(id + '-chevron');
        if (chevron) chevron.style.transform = open ? 'rotate(180deg)' : '';
    }

    /** 드롭다운을 닫고 화살표를 원위치시킨다 */
    function close(id) {
        document.getElementById(id + '-dd')?.classList.add('hidden');
        setChevron(id, false);
    }

    function toggle(id) {
        const dd = document.getElementById(id + '-dd');
        if (!dd) return;
        if (dd.classList.contains('hidden')) {
            // 고를 옵션이 하나도 없으면 펼치지 않는다
            if (dd.querySelectorAll('button').length === 0) return;
            document.body.appendChild(dd); // 조상의 transform/overflow 영향을 받지 않도록 body 직속으로 이동
            dd.dataset.dropdownPortal = ''; // 화면 전환 때 정리 대상 표시
            const rect = document.getElementById(id + '-btn').getBoundingClientRect();
            dd.style.position = 'fixed';
            dd.style.top  = `${rect.bottom + 6}px`;
            dd.style.left = `${rect.left}px`;
            dd.classList.remove('hidden');
            setChevron(id, true);
        } else {
            close(id);
        }
    }

    function select(id, code, name) {
        const label = document.getElementById(id + '-label');
        const wrap  = document.getElementById(id + '-wrap');
        // 화면이 바뀌어 원래 드롭다운이 사라졌으면 목록만 닫는다
        if (!label || !wrap) {
            close(id);
            return;
        }
        label.textContent = name;
        wrap.dataset.value = code;
        close(id);
    }

    function getValue(id) {
        return document.getElementById(id + '-wrap')?.dataset.value ?? '';
    }

    function reset(id) {
        const allBtn = document.querySelector(`#${id}-dd [data-code=""]`);
        if (allBtn) {
            select(id, '', allBtn.dataset.name);
            return;
        }
        // '전체' 옵션이 없는 입력용 드롭다운은 placeholder 로 라벨을 되돌린다
        const wrap = document.getElementById(id + '-wrap');
        select(id, '', wrap ? wrap.dataset.placeholder ?? '' : '');
    }

    document.addEventListener('mousedown', e => {
        document.querySelectorAll('[id$="-dd"]').forEach(dd => {
            const baseId = dd.id.replace(/-dd$/, '');
            const wrap   = document.getElementById(baseId + '-wrap');
            const inside = dd.contains(e.target) || (wrap && wrap.contains(e.target));
            if (!inside) close(baseId);
        });
    });

    /**
     * body 로 옮겨 둔 옵션 목록을 닫힌 상태로 원래 자리(xxx-wrap 안)에 되돌린다.
     * 화면 전환(htmx swap) 직전에 호출해, 목록이 옛 화면과 함께 사라지고
     * 히스토리 스냅샷에도 원래 구조 그대로 저장되게 한다.
     * 남겨 두면 원래 드롭다운이 사라진 뒤에도 떠 있거나(클릭 시 라벨 null 에러),
     * 같은 화면에 다시 들어왔을 때 id 가 중복돼 예전 옵션이 열린다.
     */
    function returnPortals() {
        document.querySelectorAll('[data-dropdown-portal]').forEach(dd => {
            const baseId = dd.id.replace(/-dd$/, '');
            const wrap   = document.getElementById(baseId + '-wrap');
            close(baseId);
            if (!wrap) {
                dd.remove();
                return;
            }
            dd.style.position = dd.style.top = dd.style.left = '';
            delete dd.dataset.dropdownPortal;
            wrap.appendChild(dd);
        });
    }
    // 교체가 취소되는 응답(오류 등)이면 화면이 그대로 남으므로 손대지 않는다
    document.addEventListener('htmx:beforeSwap', e => {
        if (e.detail.shouldSwap) returnPortals();
    });
    document.addEventListener('htmx:beforeHistorySave', returnPortals);

    return { toggle, select, getValue, reset };
})();
