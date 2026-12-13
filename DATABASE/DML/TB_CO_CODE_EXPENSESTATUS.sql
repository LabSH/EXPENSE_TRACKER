-- EXPENSESTATUS 코드그룹 등록 (지출상태. 카드 이용내역 업로드의 매입구분)
-- 001 승인: 지출 목록·합계에서 빠지고 승인내역 메뉴에만 보인다. 같은 승인번호로 결제확정이 오면 002 로 바뀐다
-- 002 결제확정: 수동 등록·기존 데이터 포함 (TB_EX_EXPENSE.EXPENSE_STATUS_CD 기본값)
-- 앱 시작 시 DefaultCodeInitializer 가 없는 코드만 자동으로 넣는다. 코드를 추가·변경할 때는 두 곳을 함께 고칠 것
-- ExpenseService 상수(EXPENSE_STATUS_APPROVED / CONFIRMED)가 참조하는 시스템 코드라 삭제·ID 변경 금지
INSERT INTO TB_CO_CODE_GROUP (GROUP_ID, GROUP_NM, RGS_DT, RGS_USER_ID)
VALUES ('EXPENSESTATUS', '지출상태', TIMESTAMP '2026-12-13 00:00:00.000000', 'admin')
ON CONFLICT (GROUP_ID) DO NOTHING;

-- EXPENSESTATUS 코드 등록
INSERT INTO TB_CO_CODE (CODE_ID, GROUP_ID, CODE_NM, SORT_SN, USE_AT, RGS_DT, RGS_USER_ID, UPD_DT, UPD_USER_ID)
VALUES
    ('EXPENSESTATUS_001', 'EXPENSESTATUS', '승인',     1, 'Y', TIMESTAMP '2026-12-13 00:00:00.000000', 'admin', NULL, NULL),
    ('EXPENSESTATUS_002', 'EXPENSESTATUS', '결제확정', 2, 'Y', TIMESTAMP '2026-12-13 00:00:00.000000', 'admin', NULL, NULL)
ON CONFLICT (CODE_ID, GROUP_ID) DO NOTHING;
