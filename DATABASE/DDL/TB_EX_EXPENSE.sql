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
  CONTENT            VARCHAR(200),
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

COMMENT ON TABLE  TB_EX_EXPENSE                    IS '지출';
COMMENT ON COLUMN TB_EX_EXPENSE.EXPENSE_ID         IS '지출ID';
COMMENT ON COLUMN TB_EX_EXPENSE.USER_ID            IS '사용자ID';
COMMENT ON COLUMN TB_EX_EXPENSE.ACCOUNT_ID         IS '결제수단ID (TB_CO_ACCOUNT 참조. 카드/계좌/현금 모두 허용)';
COMMENT ON COLUMN TB_EX_EXPENSE.CATEGORY_CD        IS '카테고리코드 (공통코드 CATEGORY 그룹 참조)';
COMMENT ON COLUMN TB_EX_EXPENSE.EXPENSE_DT         IS '지출일자 (할부 1회차 청구일)';
COMMENT ON COLUMN TB_EX_EXPENSE.AMOUNT             IS '총 결제금액 (원 단위)';
COMMENT ON COLUMN TB_EX_EXPENSE.INSTALLMENT_MONTHS IS '할부개월수 (1=일시불. 카드(ACCOUNTTYPE_001) 결제일 때만 2 이상 허용)';
COMMENT ON COLUMN TB_EX_EXPENSE.LAST_CHARGE_DT     IS '마지막 회차 청구일 (EXPENSE_DT + (INSTALLMENT_MONTHS-1)개월, 월 조회용 비정규화)';
COMMENT ON COLUMN TB_EX_EXPENSE.CONTENT            IS '내용';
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
