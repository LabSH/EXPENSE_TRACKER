-- ISSUER 코드그룹 등록 (계좌·카드 발급기관. 1금융권 은행만)
-- 은행계 카드는 은행 코드를 같이 쓴다 (예: 신한카드 → 신한)
-- 앱 시작 시 DefaultCodeInitializer 가 없는 코드만 자동으로 넣는다. 코드를 추가·변경할 때는 두 곳을 함께 고칠 것
-- CODE_ID 는 재사용하지 않는다. 폐지된 기관은 삭제하지 말고 USE_AT='N' 으로 바꿀 것 (계좌가 참조 중일 수 있음)
INSERT INTO TB_CO_CODE_GROUP (GROUP_ID, GROUP_NM, RGS_DT, RGS_USER_ID)
VALUES ('ISSUER', '발급기관', TIMESTAMP '2026-11-29 00:00:00.000000', 'admin')
ON CONFLICT (GROUP_ID) DO NOTHING;

-- ISSUER 코드 등록
INSERT INTO TB_CO_CODE (CODE_ID, GROUP_ID, CODE_NM, SORT_SN, USE_AT, RGS_DT, RGS_USER_ID, UPD_DT, UPD_USER_ID)
VALUES
    ('ISSUER_001', 'ISSUER', 'KB국민',     1, 'Y', TIMESTAMP '2026-11-29 00:00:00.000000', 'admin', NULL, NULL),
    ('ISSUER_002', 'ISSUER', '신한',       2, 'Y', TIMESTAMP '2026-11-29 00:00:00.000000', 'admin', NULL, NULL),
    ('ISSUER_003', 'ISSUER', '하나',       3, 'Y', TIMESTAMP '2026-11-29 00:00:00.000000', 'admin', NULL, NULL),
    ('ISSUER_004', 'ISSUER', '우리',       4, 'Y', TIMESTAMP '2026-11-29 00:00:00.000000', 'admin', NULL, NULL),
    ('ISSUER_005', 'ISSUER', 'NH농협',     5, 'Y', TIMESTAMP '2026-11-29 00:00:00.000000', 'admin', NULL, NULL),
    ('ISSUER_006', 'ISSUER', 'IBK기업',    6, 'Y', TIMESTAMP '2026-11-29 00:00:00.000000', 'admin', NULL, NULL),
    ('ISSUER_007', 'ISSUER', '카카오뱅크',  7, 'Y', TIMESTAMP '2026-11-29 00:00:00.000000', 'admin', NULL, NULL),
    ('ISSUER_008', 'ISSUER', '토스뱅크',    8, 'Y', TIMESTAMP '2026-11-29 00:00:00.000000', 'admin', NULL, NULL),
    ('ISSUER_009', 'ISSUER', '케이뱅크',    9, 'Y', TIMESTAMP '2026-11-29 00:00:00.000000', 'admin', NULL, NULL),
    ('ISSUER_010', 'ISSUER', 'SC제일',    10, 'Y', TIMESTAMP '2026-11-29 00:00:00.000000', 'admin', NULL, NULL),
    ('ISSUER_011', 'ISSUER', 'iM뱅크',    11, 'Y', TIMESTAMP '2026-11-29 00:00:00.000000', 'admin', NULL, NULL),
    ('ISSUER_012', 'ISSUER', '부산',      12, 'Y', TIMESTAMP '2026-11-29 00:00:00.000000', 'admin', NULL, NULL),
    ('ISSUER_013', 'ISSUER', '경남',      13, 'Y', TIMESTAMP '2026-11-29 00:00:00.000000', 'admin', NULL, NULL),
    ('ISSUER_014', 'ISSUER', '광주',      14, 'Y', TIMESTAMP '2026-11-29 00:00:00.000000', 'admin', NULL, NULL),
    ('ISSUER_015', 'ISSUER', '전북',      15, 'Y', TIMESTAMP '2026-11-29 00:00:00.000000', 'admin', NULL, NULL),
    ('ISSUER_016', 'ISSUER', '제주',      16, 'Y', TIMESTAMP '2026-11-29 00:00:00.000000', 'admin', NULL, NULL),
    ('ISSUER_017', 'ISSUER', 'Sh수협',    17, 'Y', TIMESTAMP '2026-11-29 00:00:00.000000', 'admin', NULL, NULL),
    ('ISSUER_018', 'ISSUER', 'KDB산업',   18, 'Y', TIMESTAMP '2026-11-29 00:00:00.000000', 'admin', NULL, NULL),
    ('ISSUER_019', 'ISSUER', '씨티',      19, 'Y', TIMESTAMP '2026-11-29 00:00:00.000000', 'admin', NULL, NULL)
ON CONFLICT (CODE_ID, GROUP_ID) DO NOTHING;
