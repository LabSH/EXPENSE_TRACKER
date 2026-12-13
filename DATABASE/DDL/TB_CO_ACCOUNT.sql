-- ============================================================
-- PostgreSQL
-- ============================================================
CREATE TABLE TB_CO_ACCOUNT (
  ACCOUNT_ID      BIGSERIAL   NOT NULL,
  USER_ID         VARCHAR(36) NOT NULL,
  ACCOUNT_TYPE_CD VARCHAR(30),
  ACCOUNT_NM      VARCHAR(50) NOT NULL,
  ISSUER_CD       VARCHAR(30),
  CARD_MATCH_NO   VARCHAR(3),
  DEFAULT_CATEGORY_CD VARCHAR(30),
  MEMO            VARCHAR(200),
  USE_AT          VARCHAR(1)  DEFAULT 'Y',
  DEL_AT          VARCHAR(1)  DEFAULT 'N',
  RGS_DT          TIMESTAMP,
  RGS_USER_ID     VARCHAR(30),
  UPD_DT          TIMESTAMP,
  UPD_USER_ID     VARCHAR(30),
  CONSTRAINT pk_tb_co_account      PRIMARY KEY (ACCOUNT_ID),
  CONSTRAINT fk_tb_co_account_user FOREIGN KEY (USER_ID) REFERENCES TB_CO_USER (USER_ID),
  CONSTRAINT ck_tb_co_account_card_match_no CHECK (CARD_MATCH_NO IS NULL OR CARD_MATCH_NO ~ '^[0-9]{3}$'),
  CONSTRAINT ck_tb_co_account_card_issuer   CHECK (CARD_MATCH_NO IS NULL OR ISSUER_CD IS NOT NULL)
);

CREATE INDEX ix_tb_co_account_user_id ON TB_CO_ACCOUNT (USER_ID);

-- 사용자 + 발급기관 + 카드식별번호 중복 방지 (카드 이용내역 업로드 시 어느 카드인지 매칭하는 키)
-- 미사용 카드도 포함하고 삭제된 행만 제외한다. 부분 인덱스라 JPA(ddl-auto)로는 만들어지지 않는다
CREATE UNIQUE INDEX ux_tb_co_account_card_match
    ON TB_CO_ACCOUNT (USER_ID, ISSUER_CD, CARD_MATCH_NO)
 WHERE DEL_AT = 'N' AND CARD_MATCH_NO IS NOT NULL;

COMMENT ON TABLE  TB_CO_ACCOUNT                 IS '계좌·카드';
COMMENT ON COLUMN TB_CO_ACCOUNT.ACCOUNT_ID      IS '계좌ID';
COMMENT ON COLUMN TB_CO_ACCOUNT.USER_ID         IS '사용자ID';
COMMENT ON COLUMN TB_CO_ACCOUNT.ACCOUNT_TYPE_CD IS '계좌유형코드 (공통코드 ACCOUNTTYPE 그룹 참조. 목록의 아이콘·색상은 이 값으로 화면에서 결정)';
COMMENT ON COLUMN TB_CO_ACCOUNT.ACCOUNT_NM      IS '계좌명 (사용자가 붙이는 별칭)';
COMMENT ON COLUMN TB_CO_ACCOUNT.ISSUER_CD       IS '발급기관코드 (공통코드 ISSUER 그룹 참조)';
COMMENT ON COLUMN TB_CO_ACCOUNT.CARD_MATCH_NO   IS '카드식별번호 (카드사 이용내역 ''이용카드''의 숫자 3자리 = 카드번호 끝 4자리 중 앞 3자리. 카드 유형만)';
COMMENT ON COLUMN TB_CO_ACCOUNT.DEFAULT_CATEGORY_CD IS '주 사용 카테고리코드 (공통코드 CATEGORY. 카드만, 이용내역 업로드 미리보기의 카테고리 기본값)';
COMMENT ON COLUMN TB_CO_ACCOUNT.MEMO            IS '참고용 메모 (카드번호·비밀번호 등 민감정보 입력 금지)';
COMMENT ON COLUMN TB_CO_ACCOUNT.USE_AT          IS '사용여부';
COMMENT ON COLUMN TB_CO_ACCOUNT.DEL_AT          IS '삭제여부';
COMMENT ON COLUMN TB_CO_ACCOUNT.RGS_DT          IS '등록일시';
COMMENT ON COLUMN TB_CO_ACCOUNT.RGS_USER_ID     IS '등록사용자ID';
COMMENT ON COLUMN TB_CO_ACCOUNT.UPD_DT          IS '수정일시';
COMMENT ON COLUMN TB_CO_ACCOUNT.UPD_USER_ID     IS '수정사용자ID';

-- ============================================================
-- 기존 테이블 마이그레이션 (이미 TB_CO_ACCOUNT 가 존재하는 경우)
-- 발급기관 자유입력(ISSUER_NM) → 공통코드(ISSUER_CD) + 카드식별번호(CARD_MATCH_NO)
-- ddl-auto=update 는 컬럼만 추가하고 CHECK·부분 UNIQUE 인덱스는 만들지 않으므로 직접 실행할 것
-- 실행 순서:
--   1) DATABASE/DML/TB_CO_CODE_ISSUER.sql (앱 시작 시 DefaultCodeInitializer 가 자동으로 넣으므로, 이관 검증 B 를 배포 전에 볼 때만 직접 실행)
--   2) 아래 ADD / COMMENT / CHECK / INDEX
--   3) DATABASE/DML/TB_CO_ACCOUNT_ISSUER_MIGRATION.sql (이관 + 검증)
--   4) 신규 애플리케이션 배포
--   5) 이관 검증(미매핑 0건) 확인 후 마지막 DROP 1줄
-- ============================================================
-- ALTER TABLE TB_CO_ACCOUNT ADD COLUMN IF NOT EXISTS ISSUER_CD     VARCHAR(30);
-- ALTER TABLE TB_CO_ACCOUNT ADD COLUMN IF NOT EXISTS CARD_MATCH_NO VARCHAR(3);
-- COMMENT ON COLUMN TB_CO_ACCOUNT.ISSUER_CD     IS '발급기관코드 (공통코드 ISSUER 그룹 참조)';
-- COMMENT ON COLUMN TB_CO_ACCOUNT.CARD_MATCH_NO IS '카드식별번호 (카드사 이용내역 ''이용카드''의 숫자 3자리 = 카드번호 끝 4자리 중 앞 3자리. 카드 유형만)';
-- ALTER TABLE TB_CO_ACCOUNT ADD CONSTRAINT ck_tb_co_account_card_match_no CHECK (CARD_MATCH_NO IS NULL OR CARD_MATCH_NO ~ '^[0-9]{3}$');
-- ALTER TABLE TB_CO_ACCOUNT ADD CONSTRAINT ck_tb_co_account_card_issuer   CHECK (CARD_MATCH_NO IS NULL OR ISSUER_CD IS NOT NULL);
-- CREATE UNIQUE INDEX IF NOT EXISTS ux_tb_co_account_card_match
--     ON TB_CO_ACCOUNT (USER_ID, ISSUER_CD, CARD_MATCH_NO)
--  WHERE DEL_AT = 'N' AND CARD_MATCH_NO IS NOT NULL;
-- 아래 DROP 은 되돌릴 수 없다. TB_CO_ACCOUNT_ISSUER_MIGRATION.sql 의 미매핑 검증이 0건이고 신규 앱 배포가 끝난 뒤에 실행할 것
-- ALTER TABLE TB_CO_ACCOUNT DROP COLUMN IF EXISTS ISSUER_NM;

-- ------------------------------------------------------------
-- 카드 주 사용 카테고리 도입. ddl-auto=update 가 컬럼을 만들어 주지만, 수동 반영 시 두 스키마(public·expense_tracker)에서 각각 실행
-- ------------------------------------------------------------
-- ALTER TABLE TB_CO_ACCOUNT ADD COLUMN IF NOT EXISTS DEFAULT_CATEGORY_CD VARCHAR(30);
-- COMMENT ON COLUMN TB_CO_ACCOUNT.DEFAULT_CATEGORY_CD IS '주 사용 카테고리코드 (공통코드 CATEGORY. 카드만, 이용내역 업로드 미리보기의 카테고리 기본값)';
