-- ============================================================
-- PostgreSQL
-- ============================================================
CREATE TABLE TB_EX_EXPENSE (
  EXPENSE_ID         BIGSERIAL      NOT NULL,
  USER_ID            VARCHAR(36)    NOT NULL,
  ACCOUNT_ID         BIGINT,
  CATEGORY_CD        VARCHAR(30)    NOT NULL,
  EXPENSE_DT         DATE           NOT NULL,
  AMOUNT             NUMERIC(15, 2) NOT NULL,
  INSTALLMENT_MONTHS SMALLINT       NOT NULL DEFAULT 1,
  LAST_CHARGE_DT     DATE           NOT NULL,
  MERCHANT_NM        VARCHAR(200),
  BIZ_TYPE_NM        VARCHAR(100),
  APPROVAL_NO        VARCHAR(20),
  EXPENSE_STATUS_CD  VARCHAR(30)    NOT NULL DEFAULT 'EXPENSESTATUS_002',
  MEMO               VARCHAR(500),
  FILE_GROUP_ID      VARCHAR(36),
  USE_AT             VARCHAR(1)     DEFAULT 'Y',
  DEL_AT             VARCHAR(1)     DEFAULT 'N',
  RGS_DT             TIMESTAMP,
  RGS_USER_ID        VARCHAR(30),
  UPD_DT             TIMESTAMP,
  UPD_USER_ID        VARCHAR(30),
  CONSTRAINT pk_tb_ex_expense             PRIMARY KEY (EXPENSE_ID),
  CONSTRAINT fk_tb_ex_expense_user        FOREIGN KEY (USER_ID) REFERENCES TB_CO_USER (USER_ID),
  CONSTRAINT ck_tb_ex_expense_installment CHECK (INSTALLMENT_MONTHS BETWEEN 1 AND 24),
  CONSTRAINT ck_tb_ex_expense_last_charge CHECK (LAST_CHARGE_DT >= EXPENSE_DT)
);

-- 월 조회는 "청구 기간이 그 달과 겹치는" 건을 찾는다 (EXPENSE_DT <= 월말 AND LAST_CHARGE_DT >= 월초)
CREATE INDEX ix_tb_ex_expense_user_id_last_charge_dt ON TB_EX_EXPENSE (USER_ID, LAST_CHARGE_DT);

-- 카드 이용내역 업로드 중복 방지 (같은 계좌·거래일·승인번호). 삭제한 건은 다시 올릴 수 있도록 DEL_AT=N 만 본다
-- 부분 인덱스라 JPA(ddl-auto)로는 만들어지지 않는다 — 새 환경에서도 직접 실행할 것
CREATE UNIQUE INDEX ux_tb_ex_expense_approval
    ON TB_EX_EXPENSE (USER_ID, ACCOUNT_ID, EXPENSE_DT, APPROVAL_NO)
 WHERE DEL_AT = 'N' AND APPROVAL_NO IS NOT NULL;

COMMENT ON TABLE  TB_EX_EXPENSE                    IS '지출';
COMMENT ON COLUMN TB_EX_EXPENSE.EXPENSE_ID         IS '지출ID';
COMMENT ON COLUMN TB_EX_EXPENSE.USER_ID            IS '사용자ID';
COMMENT ON COLUMN TB_EX_EXPENSE.ACCOUNT_ID         IS '결제수단ID (TB_CO_ACCOUNT 참조. 카드/계좌/현금 모두 허용)';
COMMENT ON COLUMN TB_EX_EXPENSE.CATEGORY_CD        IS '카테고리코드 (공통코드 CATEGORY 그룹 참조)';
COMMENT ON COLUMN TB_EX_EXPENSE.EXPENSE_DT         IS '지출일자 (할부 1회차 청구일)';
COMMENT ON COLUMN TB_EX_EXPENSE.AMOUNT             IS '총 결제금액 (원 단위)';
COMMENT ON COLUMN TB_EX_EXPENSE.INSTALLMENT_MONTHS IS '할부개월수 (1=일시불. 카드(ACCOUNTTYPE_001) 결제일 때만 2 이상 허용)';
COMMENT ON COLUMN TB_EX_EXPENSE.LAST_CHARGE_DT     IS '마지막 회차 청구일 (EXPENSE_DT + (INSTALLMENT_MONTHS-1)개월, 월 조회용 비정규화)';
COMMENT ON COLUMN TB_EX_EXPENSE.MERCHANT_NM        IS '가맹점명';
COMMENT ON COLUMN TB_EX_EXPENSE.BIZ_TYPE_NM        IS '업종명 (카드 이용내역 업로드 시 채워짐)';
COMMENT ON COLUMN TB_EX_EXPENSE.APPROVAL_NO        IS '카드 승인번호 (이용내역 업로드 중복 방지용, 화면 비노출. 해외는 6자리 등 길이 가변)';
COMMENT ON COLUMN TB_EX_EXPENSE.EXPENSE_STATUS_CD  IS '지출상태코드 (공통코드 EXPENSESTATUS. 001=승인: 지출 합계 제외·승인내역 메뉴, 002=결제확정)';
COMMENT ON COLUMN TB_EX_EXPENSE.MEMO               IS '메모';
COMMENT ON COLUMN TB_EX_EXPENSE.FILE_GROUP_ID      IS '첨부파일그룹ID (TB_CO_FILES 참조)';
COMMENT ON COLUMN TB_EX_EXPENSE.USE_AT             IS '사용여부';
COMMENT ON COLUMN TB_EX_EXPENSE.DEL_AT             IS '삭제여부';
COMMENT ON COLUMN TB_EX_EXPENSE.RGS_DT             IS '등록일시';
COMMENT ON COLUMN TB_EX_EXPENSE.RGS_USER_ID        IS '등록사용자ID';
COMMENT ON COLUMN TB_EX_EXPENSE.UPD_DT             IS '수정일시';
COMMENT ON COLUMN TB_EX_EXPENSE.UPD_USER_ID        IS '수정사용자ID';

-- ------------------------------------------------------------
-- ddl-auto=update 로 테이블이 먼저 만들어진 경우, CHECK 제약은 생성되지 않으므로 직접 실행할 것
-- ------------------------------------------------------------
-- ALTER TABLE TB_EX_EXPENSE ADD CONSTRAINT ck_tb_ex_expense_installment CHECK (INSTALLMENT_MONTHS BETWEEN 1 AND 24);
-- ALTER TABLE TB_EX_EXPENSE ADD CONSTRAINT ck_tb_ex_expense_last_charge CHECK (LAST_CHARGE_DT >= EXPENSE_DT);

-- ------------------------------------------------------------
-- 카드 이용내역 업로드 도입 (CONTENT → MERCHANT_NM, 업종·승인번호 추가)
-- ddl-auto 는 컬럼명 변경을 못 하고 새 컬럼을 만들어 기존 내용이 비어 보이므로, 반드시 새 앱 배포 전에 실행할 것
-- 실행 순서: 0) pg_dump -t tb_ex_expense 백업 → 1) 기존 앱 중지 → 2)~4) 아래 SQL → 5) 컬럼 확인 → 6) 새 앱 배포
-- ------------------------------------------------------------
-- ALTER TABLE TB_EX_EXPENSE RENAME COLUMN CONTENT TO MERCHANT_NM;
-- COMMENT ON COLUMN TB_EX_EXPENSE.MERCHANT_NM IS '가맹점명';
-- ALTER TABLE TB_EX_EXPENSE ADD COLUMN IF NOT EXISTS BIZ_TYPE_NM VARCHAR(100);
-- ALTER TABLE TB_EX_EXPENSE ADD COLUMN IF NOT EXISTS APPROVAL_NO VARCHAR(20);
-- COMMENT ON COLUMN TB_EX_EXPENSE.BIZ_TYPE_NM IS '업종명 (카드 이용내역 업로드 시 채워짐)';
-- COMMENT ON COLUMN TB_EX_EXPENSE.APPROVAL_NO IS '카드 승인번호 (이용내역 업로드 중복 방지용, 화면 비노출. 해외는 6자리 등 길이 가변)';
-- CREATE UNIQUE INDEX IF NOT EXISTS ux_tb_ex_expense_approval
--     ON TB_EX_EXPENSE (USER_ID, ACCOUNT_ID, EXPENSE_DT, APPROVAL_NO)
--  WHERE DEL_AT = 'N' AND APPROVAL_NO IS NOT NULL;
-- 5) 확인: content 가 없고 merchant_nm / biz_type_nm / approval_no 가 있어야 한다
-- SELECT column_name FROM information_schema.columns WHERE table_name = 'tb_ex_expense';
-- 복구: 새 앱이 RENAME 보다 먼저 떠서 빈 MERCHANT_NM 컬럼이 따로 생긴 경우
-- UPDATE TB_EX_EXPENSE SET MERCHANT_NM = CONTENT WHERE MERCHANT_NM IS NULL;
-- (값 확인 후, 되돌릴 수 없으므로 마지막에) ALTER TABLE TB_EX_EXPENSE DROP COLUMN CONTENT;

-- ------------------------------------------------------------
-- 카드 업로드 '승인' 건 등록 도입 (지출상태 컬럼). 두 스키마에서 각각 실행:
--   SET search_path TO public;            -- 개발
--   SET search_path TO expense_tracker;   -- 운영
-- 새 앱 배포 전에 실행하는 것을 권장. 새 앱이 먼저 떠서 ddl-auto 가 컬럼을 만들었어도 아래가 그대로 맞춰 준다 (여러 번 실행해도 안전)
-- ------------------------------------------------------------
-- ALTER TABLE TB_EX_EXPENSE ADD COLUMN IF NOT EXISTS EXPENSE_STATUS_CD VARCHAR(30);
-- UPDATE TB_EX_EXPENSE SET EXPENSE_STATUS_CD = 'EXPENSESTATUS_002' WHERE EXPENSE_STATUS_CD IS NULL;
-- ALTER TABLE TB_EX_EXPENSE ALTER COLUMN EXPENSE_STATUS_CD SET DEFAULT 'EXPENSESTATUS_002';
-- ALTER TABLE TB_EX_EXPENSE ALTER COLUMN EXPENSE_STATUS_CD SET NOT NULL;
-- COMMENT ON COLUMN TB_EX_EXPENSE.EXPENSE_STATUS_CD IS '지출상태코드 (공통코드 EXPENSESTATUS. 001=승인: 지출 합계 제외·승인내역 메뉴, 002=결제확정)';
-- 확인: 기존 행은 모두 EXPENSESTATUS_002
-- SELECT EXPENSE_STATUS_CD, COUNT(*) FROM TB_EX_EXPENSE GROUP BY 1;
-- 공통코드는 DATABASE/DML/TB_CO_CODE_EXPENSESTATUS.sql 을 같은 search_path 로 실행 (또는 앱 시작 시 자동 주입)
