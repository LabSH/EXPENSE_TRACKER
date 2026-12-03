-- ============================================================
-- 계좌·카드 발급기관 코드화 마이그레이션
-- 기존 자유입력 ISSUER_NM 을 공통코드 ISSUER_CD 로 옮긴다.
-- 전제: DML/TB_CO_CODE_ISSUER.sql 실행, DDL/TB_CO_ACCOUNT.sql 하단 마이그레이션 블록의 ADD COLUMN 실행
-- 재실행해도 안전하다 (ISSUER_CD IS NULL 인 행만 갱신)
-- PostgreSQL
-- ============================================================

-- 0) 사전 확인: 실제로 입력된 발급기관명과 건수를 먼저 본다
SELECT ISSUER_NM, COUNT(*) AS CNT
FROM   TB_CO_ACCOUNT
WHERE  ISSUER_NM IS NOT NULL
GROUP  BY ISSUER_NM
ORDER  BY CNT DESC;

-- 1) 패턴 매핑 (우선순위가 낮은 숫자가 먼저 적용된다)
--    '케이뱅크/Kbank' 는 'KB' 패턴에도 걸리므로 KB국민보다 먼저 둔다
--    'BNK' 는 부산·경남 둘 다라 패턴에서 뺀다 → 검증 A 에 남으면 화면에서 직접 고른다
UPDATE TB_CO_ACCOUNT M1
SET    ISSUER_CD = (SELECT C1.ISSUER_CD
                    FROM  (VALUES
                             ('%케이뱅크%', 'ISSUER_009',  1),
                             ('%kbank%',   'ISSUER_009',  2),
                             ('%국민%',     'ISSUER_001',  3),
                             ('KB%',       'ISSUER_001',  4),
                             ('%신한%',     'ISSUER_002',  5),
                             ('%하나%',     'ISSUER_003',  6),
                             ('%우리%',     'ISSUER_004',  7),
                             ('%농협%',     'ISSUER_005',  8),
                             ('NH%',       'ISSUER_005',  9),
                             ('%기업%',     'ISSUER_006', 10),
                             ('%IBK%',     'ISSUER_006', 11),
                             ('%카카오%',   'ISSUER_007', 12),
                             ('%토스%',     'ISSUER_008', 13),
                             ('%제일%',     'ISSUER_010', 14),
                             ('SC%',       'ISSUER_010', 15),
                             ('%iM%',      'ISSUER_011', 16),
                             ('%대구%',     'ISSUER_011', 17),
                             ('%DGB%',     'ISSUER_011', 18),
                             ('%부산%',     'ISSUER_012', 19),
                             ('%경남%',     'ISSUER_013', 20),
                             ('%광주%',     'ISSUER_014', 21),
                             ('%전북%',     'ISSUER_015', 22),
                             ('%제주%',     'ISSUER_016', 23),
                             ('%수협%',     'ISSUER_017', 24),
                             ('%산업%',     'ISSUER_018', 25),
                             ('%KDB%',     'ISSUER_018', 26),
                             ('%씨티%',     'ISSUER_019', 27),
                             ('%citi%',    'ISSUER_019', 28)
                          ) AS C1 (PATTERN, ISSUER_CD, PRIORITY)
                    WHERE  M1.ISSUER_NM ILIKE C1.PATTERN
                    ORDER  BY C1.PRIORITY
                    LIMIT  1)
WHERE  M1.ISSUER_NM IS NOT NULL
  AND  M1.ISSUER_CD IS NULL;

-- 2) 검증 A: 매핑되지 않은 행 (삼성카드 등 은행이 아닌 기관, 오타 등)
--    0건이 되거나 사용자가 화면에서 발급기관을 다시 고를 때까지 ISSUER_NM 을 DROP 하지 말 것 (원래 값이 사라진다)
SELECT M1.ACCOUNT_ID, M1.USER_ID, M1.ACCOUNT_NM, M1.ISSUER_NM
FROM   TB_CO_ACCOUNT M1
WHERE  M1.ISSUER_NM IS NOT NULL
  AND  M1.ISSUER_CD IS NULL
ORDER  BY M1.USER_ID, M1.ACCOUNT_ID;

-- 3) 검증 B: 매핑 결과 확인 (원래 이름과 코드명이 맞는지 눈으로 확인)
SELECT M1.ISSUER_NM, C1.CODE_NM AS ISSUER_CODE_NM, COUNT(*) AS CNT
FROM   TB_CO_ACCOUNT M1
JOIN   TB_CO_CODE    C1 ON C1.CODE_ID = M1.ISSUER_CD AND C1.GROUP_ID = 'ISSUER'
WHERE  M1.ISSUER_NM IS NOT NULL
GROUP  BY M1.ISSUER_NM, C1.CODE_NM
ORDER  BY M1.ISSUER_NM;
