-- ============================================================
-- PostgreSQL
-- ============================================================
CREATE TABLE TB_INCOME (
  INCOME_ID      BIGSERIAL      NOT NULL,
  USER_ID        VARCHAR(36)    NOT NULL,
  ACCOUNT_ID     BIGINT,
  INCOME_TYPE_CD VARCHAR(30)    NOT NULL,
  INCOME_DT      DATE           NOT NULL,
  AMOUNT         NUMERIC(15, 2) NOT NULL,
  CONTENT        VARCHAR(200),
  MEMO           VARCHAR(500),
  FILE_GROUP_ID  VARCHAR(36),
  USE_AT         VARCHAR(1)     DEFAULT 'Y',
  DEL_AT         VARCHAR(1)     DEFAULT 'N',
  RGS_DT         TIMESTAMP,
  RGS_USER_ID    VARCHAR(30),
  UPD_DT         TIMESTAMP,
  UPD_USER_ID    VARCHAR(30),
  CONSTRAINT pk_tb_income      PRIMARY KEY (INCOME_ID),
  CONSTRAINT fk_tb_income_user FOREIGN KEY (USER_ID) REFERENCES TB_CO_USER (USER_ID)
);

CREATE INDEX ix_tb_income_user_id_income_dt ON TB_INCOME (USER_ID, INCOME_DT);

COMMENT ON TABLE  TB_INCOME                IS '수입';
COMMENT ON COLUMN TB_INCOME.INCOME_ID      IS '수입ID';
COMMENT ON COLUMN TB_INCOME.USER_ID        IS '사용자ID';
COMMENT ON COLUMN TB_INCOME.ACCOUNT_ID     IS '입금계좌ID (TB_CO_ACCOUNT 참조. 계좌유형 ACCOUNTTYPE_002(계좌)만 허용)';
COMMENT ON COLUMN TB_INCOME.INCOME_TYPE_CD IS '소득종류코드 (공통코드 INCOMETYPE 그룹 참조)';
COMMENT ON COLUMN TB_INCOME.INCOME_DT      IS '소득일자';
COMMENT ON COLUMN TB_INCOME.AMOUNT         IS '금액';
COMMENT ON COLUMN TB_INCOME.CONTENT        IS '내용';
COMMENT ON COLUMN TB_INCOME.MEMO           IS '메모';
COMMENT ON COLUMN TB_INCOME.FILE_GROUP_ID  IS '첨부파일그룹ID (TB_CO_FILES 참조)';
COMMENT ON COLUMN TB_INCOME.USE_AT         IS '사용여부';
COMMENT ON COLUMN TB_INCOME.DEL_AT         IS '삭제여부';
COMMENT ON COLUMN TB_INCOME.RGS_DT         IS '등록일시';
COMMENT ON COLUMN TB_INCOME.RGS_USER_ID    IS '등록사용자ID';
COMMENT ON COLUMN TB_INCOME.UPD_DT         IS '수정일시';
COMMENT ON COLUMN TB_INCOME.UPD_USER_ID    IS '수정사용자ID';

-- ------------------------------------------------------------
-- 입금계좌·첨부파일 도입 (이미 TB_INCOME 이 존재하는 경우)
-- ddl-auto=update 는 새 인덱스만 만들고 기존 인덱스는 지우지 않으므로 직접 실행할 것
-- ------------------------------------------------------------
-- ALTER TABLE TB_INCOME ADD COLUMN IF NOT EXISTS ACCOUNT_ID BIGINT;
-- ALTER TABLE TB_INCOME ADD COLUMN IF NOT EXISTS FILE_GROUP_ID VARCHAR(36);
-- COMMENT ON COLUMN TB_INCOME.ACCOUNT_ID    IS '입금계좌ID (TB_CO_ACCOUNT 참조. 계좌유형 ACCOUNTTYPE_002(계좌)만 허용)';
-- COMMENT ON COLUMN TB_INCOME.FILE_GROUP_ID IS '첨부파일그룹ID (TB_CO_FILES 참조)';
-- CREATE INDEX IF NOT EXISTS ix_tb_income_user_id_income_dt ON TB_INCOME (USER_ID, INCOME_DT);
-- DROP INDEX IF EXISTS ix_tb_income_user_id;
