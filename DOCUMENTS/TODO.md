# 다음 예정 작업

> 최종 갱신: 2026-09-07

---

## 0. 계좌·카드 — ACCOUNTTYPE 공통코드 DB 반영 ← **먼저 할 작업**

설정 > 계좌·카드 > 추가 모달의 **유형 드롭다운이 비어 있음**. `ACCOUNTTYPE` 공통코드가 DB에 없어서다.
(유형 옵션은 `CodeModelAdvice`가 주입하는 `codes['ACCOUNTTYPE']`로 렌더된다.)

- `DATABASE/DML/TB_CO_CODE_ACCOUNTTYPE.sql` 실행 → 카드/입출금/저축/현금 등록
- 계좌·카드 기능 전체 DB 반영 순서는 아래 "5. 계좌·카드 마이그레이션" 참고

---

## 1. 토스트 디자인 수정

### 현재 상태

공통 토스트 컴포넌트는 **동작까지 완성**되어 있고, **고정지출 화면에만** 연결돼 있다.
애니메이션과 문구는 확정됐고, **남은 건 디자인(외형) 다듬기**다.

### 관련 파일

| 파일 | 역할 |
|---|---|
| `src/main/resources/static/js/common/toast.js` | 컴포넌트 본체. 마크업·클래스가 전부 여기 있음 |
| `src/main/resources/static/css/input.css` | `toastIn` / `toastOut` 키프레임, `body { overflow-x: hidden }` |
| `src/main/resources/templates/config/config.html` | 스크립트 로딩 (사용자·관리자 공통 head) |
| `src/main/resources/templates/fixed-expense/index.html` | 호출부 9곳 |

> `toast.js`의 클래스를 바꾸면 **`npm run tw:build`** 를 다시 돌려야 `output.css`에 반영된다.

### 현재 스펙

```
┌──────────────────────────────────┐
│  ⬤   추가되었습니다.              │   ⬤ = 원형 배지 (상태색 채움 + 흰 아이콘)
└──────────────────────────────────┘

┌──────────────────────────────────┐
│  ⬤   에러가 발생하였습니다.        │   ← 제목 (text-sm, semibold, ink)
│      고정지출을 찾을 수 없습니다.  │   ← 설명 (text-xs, ink-soft)
└──────────────────────────────────┘
```

| 항목 | 값 |
|---|---|
| 위치 | 우상단 `top-6 right-6`, 새 토스트가 아래로 쌓임 |
| 박스 | `min-w-60 max-w-sm`, `px-4 py-3`, `rounded-xl`, `border`, `shadow-lg` |
| 배지 | `w-7 h-7 rounded-full`, 성공 `bg-sage`, 에러 `bg-blush`, 아이콘 흰색 stroke 15px |
| 배경 | 성공 `bg-sage-light border-sage/30`, 에러 `bg-blush-light border-blush/30` |
| 정렬 | `items-center`, 줄 높이 `leading-5`(제목) / `leading-4`(설명) |
| 노출 | 성공 2.5초 / 에러 4초, 클릭 시 즉시 닫힘 |
| 애니메이션 | 화면 오른쪽 밖 → 제자리 (`calc(100% + 1.5rem)`, 진입 .32s / 퇴장 .24s) |

### 바로 직전에 한 수정 (육안 확인 필요)

"토스트 위아래 여백이 안 맞는다"는 피드백으로 아래를 고쳤다. **아직 브라우저로 확인하지 못했다.**

- `items-start` → `items-center` (배지 28px vs 한 줄 텍스트 20px 높이 차이로 텍스트가 위로 떠 보이던 문제)
- 텍스트 블록의 `pt-0.5` 제거
- `py-3.5` → `py-3`
- `leading-5` / `leading-4` 명시 (폰트 메트릭에 따라 높이가 흔들리는 것 방지)

**다음 세션에서 먼저 할 일: 실제 화면에서 여백이 맞는지 확인.** 여전히 어긋나면 위/아래 중 어디가 남는지 보고 조정.

### 이미 결정된 사항 (다시 논의할 필요 없음)

- **위치는 우상단** — 우하단·상단중앙과 비교해서 선택함
- **새 토스트는 아래로 쌓임** — `flex flex-col gap-2` + `appendChild`
- **오른쪽 화면 밖에서 슬라이드 인**
- **배경을 surface가 아니라 상태색(`sage-light`/`blush-light`)으로 쓴 이유** — 사용자 화면(cream)과 관리자 화면(admin)의 surface 토큰이 달라서, 상태색을 써야 한 컴포넌트로 양쪽을 커버할 수 있음. 이걸 흰 카드형으로 바꾸려면 테마 분기가 필요해짐
- **`z-[60]`인 이유** — 모달이 `z-50`이라 그 위에 떠야 함 (저장 실패 시 모달 위에 에러 표시)
- **컨테이너가 `body` 직속인 이유** — htmx가 `#main-content`를 교체해도 살아남아야 함
- **아이콘은 stroke 유지** — 참고 디자인은 fill이었으나 15px에서 뭉개지고, 프로젝트의 다른 아이콘이 전부 stroke임
- **"조회되었습니다" 토스트는 넣지 않음** — 결과가 화면에 바로 보여서 소음이 됨. 첨부파일 업로드 성공도 같은 이유로 제외

### 알려진 미해결 사항

- 여러 개가 쌓인 상태에서 **위쪽 토스트가 먼저 사라지면 아래 것들이 즉시 위로 점프**한다. 부드럽게 밀려 올라가게 하려면 높이 애니메이션이 필요. 우선순위 낮음

---

## 2. 토스트 전체 화면 적용 (미착수)

현재 고정지출에만 연결돼 있다. 나머지 `alert()` **12곳**이 남아 있다.

| 파일 | 개수 |
|---|---|
| `static/js/admin/code.js` | 6 |
| `static/js/admin/users.js` | 5 |
| `static/js/admin/logs.js` | 1 |

`static/js/common/ajax.js`의 `requestJson()`이 모든 HTTP 오류를 한곳에서 `throw`하므로,
**거기에 에러 토스트를 한 번만 물리면** 개별 `catch`의 `alert`를 상당수 제거할 수 있다.

---

## 3. 고정지출 — 백엔드 연동 후 확인 못 한 것

우측 "지출 예정" 패널과 삭제 기능은 **컴파일·JS 문법까지만 검증**했다. 실제 숫자는 미확인.

- 우측 패널 숫자가 실제 등록 건 기준으로 나오는지, `남은 지출 ≤ 결제 예정`인지
- 금액에 소수점이 안 붙는지 (`51666.5` 같은 값)
- 매년·분기 항목이 **결제되는 달에는 적립에서 빠지는지** (이중 계상 방지 로직)
- 삭제 시 `TB_CO_ATTACH_FILE`의 `DEL_AT`가 `Y`로 바뀌는지
- 행 hover 시 아이콘 노출, 행 클릭 시 상세 모달, 아이콘 클릭 시 상세가 같이 열리지 않는지

---

## 4. 결정 보류 중인 설계 항목

- **적립 권장액 대상 범위** — 현재 격월·분기·반기·매년. 격월(÷2)을 포함한 게 맞는지 재검토 여지
- **연체 항목 표시** — 현재 "다가오는 지출"에는 오늘 이후만 내려온다. 지난 날짜(미납)도 보여줄 거면 `feDday()`에 `지남` 라벨 추가 필요 (근거는 해당 함수 주석에 기록해 둠)
- **`feFormatWon` 통합** — `renderFixedExpenses`와 `openFixedExpenseViewModal`이 금액 포맷을 인라인으로 중복 구현 중. 기존 동작 코드라 최소 변경 원칙으로 두었음
- **`FixedExpenseService` 분리** — 313줄로 커짐. 주기 계산 로직을 별도 클래스로 뺄 수 있으나, 수입 도메인에도 필요해지는 시점이 적기

---

## 5. 계좌·카드 마이그레이션 (DB 스크립트 수동 실행)

`ddl-auto=update`라 앱을 먼저 띄우면 COMMENT·DEFAULT 없는 테이블이 생성됨 → DDL을 앱 기동 전에 실행.

1. `DATABASE/DDL/TB_CO_ACCOUNT.sql` — 테이블 생성
2. `DATABASE/DML/TB_CO_CODE_ACCOUNTTYPE.sql` — ACCOUNTTYPE 공통코드 (← 항목 0)
3. `DATABASE/DDL/TB_EX_FIXED_EXPENSE.sql` 하단의 `ADD COLUMN ACCOUNT_ID / AUTO_PAY_AT` 2줄
4. `DATABASE/DML/TB_CO_ACCOUNT_MIGRATION.sql` — 사용자별 기본 계좌 생성 + 고정지출 4건 매핑. 마지막 검증 쿼리에서 `MAPPED = TOTAL` 확인
5. 신규 앱 배포 (이 시점부터 앱이 `PAYMENT_METHOD_CD`를 안 읽음)
6. `ALTER TABLE TB_EX_FIXED_EXPENSE DROP COLUMN PAYMENT_METHOD_CD`
7. `DATABASE/DML/TB_CO_CODE_PAYMENTMETHOD_REMOVE.sql` — PAYMENTMETHOD 그룹 삭제

### 개인정보 처리방침 반영

- `TB_CO_ACCOUNT` 수집항목: 계좌명(별칭)·발급기관명·메모. 카드/계좌번호 뒤 4자리는 **수집하지 않기로 결정**(민감 식별자 회피).
- `MEMO`는 자유 입력이라 사용자가 민감정보를 넣을 수 있음 → 입력란에 "민감정보 입력 금지" 안내 문구 배치(완료). 처리방침에도 "메모는 참고용, 민감정보 입력 금지" 고지 필요.
- 회원 탈퇴 시 `TB_CO_ACCOUNT` 행 파기 대상에 포함(현재 고정지출·수입도 미연동 — 함께 정리 필요).

### 미검증 (DB 반영 + 구동 후 확인)

- 설정 계좌·카드 CRUD, 유형별 아이콘·색, 계좌 사용 중일 때 삭제 차단(400)
- 고정지출 입력 화면 계좌 드롭다운 렌더·저장, 상세 모달 "이체방식" 표시
- 우측 "지출 예정" 패널에서 수동이체 건 강조(왼쪽 gold 바 + "직접이체" 칩)

---

# 2026-11-01
- html 파일형식 첨부 가능
- 신한은행 엑셀파일 업로드 기능 추가

# 2026-12-04 — 카드 엑셀 업로드 미리보기 다듬기

## 반영됨
- 미리보기 모달: 카드 연결·행 카테고리를 공통 Dropdown 으로 교체, 체크박스 커스텀 디자인, 금액·카테고리 간격(pl-6), 버튼 문구 "추가"
- 모달 닫힘 잔상 제거 (`Modal.close` 가 Promise 반환 → 닫힘 애니메이션 후 reset)
- 엑셀 '메모' 헤더(N열) → `TB_EX_EXPENSE.MEMO` 저장 (선택 열, 500자 절단). 미리보기에 메모 열 추가, 업종 열·가맹점명 아래 안내문 제거, 모달 `max-w-7xl`
- 수입·지출 월 라벨 클릭 → 년·월 선택기 (`static/js/common/month-picker.js` 신규)
- `tailwind-ui-architect` 에이전트 규칙 보강 (네이티브 폼 컨트롤 금지, 우측 정렬 열 간격)

## 카테고리 일괄 지정 — ✅ 재설계 완료 (2026-12-13, "빈 칸 채우기" 방식)
- 이전: 요약 줄 우측 "선택한 행에 [카테고리 ▾] [적용]" → 체크한 등록 가능 행에 덮어씀 → 사용자 평가 "너무 불편함"
- 변경: "카테고리 빈 칸에 [카테고리 ▾] [적용]" → **등록 가능한 행 중 카테고리가 비어 있는 행에만** 채움
  - 이미 고른 행은 덮어쓰지 않음 (몇 건 직접 고른 뒤 나머지를 한 번에 채우는 흐름)
  - 체크 여부와 무관하게 채움 (나중에 체크해도 빈 칸이 남지 않게). 등록 요청에는 여전히 체크한 행만 들어감
  - 적용 버튼은 빈 칸이 남아 있고 카테고리를 골랐을 때만 활성
- 위치: `templates/expense/index.html` — `applyExImportBulkCategory`, `exImportUncategorizedRows`
- 이미 검토·기각한 안: 같은 가맹점 자동 채우기(②) — 의도와 달라 제거함
- 클라이언트에서만 처리 (서버 부하 없음, 사용자 선호 방향)
- 남은 확인: 브라우저 실사용 미검증 (미커밋)

## 미확인·보류
- Java(메모) 변경은 IntelliJ 재시작 후 확인 필요. 테스트 미실행 — Gradle Worker 가 한글 사용자 경로에서 기동 실패 (ASCII `GRADLE_USER_HOME` 또는 IntelliJ 실행 필요)
- 브라우저 실사용 테스트 미실시
- 업로드한 엑셀 원본을 파일 스토어(`TB_CO_FILES`, `AttachFileService`)에 저장 — 지출과의 연결 방식 미정
- `anim-slideDown` 키프레임이 사용자 화면 CSS 에 없음(기존 문제, 드롭다운·월 선택기 애니메이션 미동작)
- 대시보드에도 MonthPicker 적용할지, 일반 지출 모달 "추가하기" 문구 통일할지
- 계좌이체 등 신한카드 외 엑셀 업로드 — 버튼 분리 여부 논의만 함

# 2026-12-13 — 다음에 할 기능

## 카드 엑셀 업로드 — 승인 상태도 함께 등록 — ✅ 구현 완료 (2026-12-13, 미커밋·브라우저 미확인)
- 결정: TB_EX_EXPENSE 를 같이 쓰고 `EXPENSE_STATUS_CD`(공통코드 EXPENSESTATUS: 001 승인 / 002 결제확정)로 구분
  - 승인 건은 지출 목록·대시보드·통계에서 제외, 새 메뉴 **승인내역**(`/expense/approval`)에서만 보임
  - 같은 계좌·거래일·승인번호가 결제확정으로 나오면 미리보기 '확정 전환' → 등록 시 같은 행을 결제확정으로 변경 (카테고리·메모 유지, 금액·할부는 파일 값)
  - 업로드는 지출 메뉴 하나로, 승인취소 행은 건너뜀, 수동 등록·기존 데이터는 결제확정
  - 승인내역 화면은 월 필터 없이 전체, 수정은 카테고리·메모만, 삭제 가능
- 운영 반영 시 수동 SQL: `DATABASE/DDL/TB_EX_EXPENSE.sql` 하단 '지출상태 컬럼' 블록 (public·expense_tracker 각각). 코드는 앱 시작 시 자동 주입 (`DATABASE/DML/TB_CO_CODE_EXPENSESTATUS.sql`)
- 남은 확인: 실제 신한 파일로 승인 → 다음 파일 결제확정 전환 흐름 브라우저 확인

## 계좌·카드 주 사용 카테고리 → 엑셀 업로드 기본 카테고리 — ✅ 구현 완료 (2026-12-13, 미커밋·브라우저 미확인)
- 결정: **카드만**, **엑셀 업로드에만** 적용 (지출 직접 추가 모달은 미적용)
- DB: `TB_CO_ACCOUNT.DEFAULT_CATEGORY_CD` (ddl-auto 가 추가, 수동 SQL 은 `DATABASE/DDL/TB_CO_ACCOUNT.sql` 하단)
- 계좌·카드 모달: 카드 유형일 때 '주 사용 카테고리 (선택)' 드롭다운 + 비우기. 서버는 CATEGORY 코드 존재만 확인 (미사용이 된 기존 값도 유지)
- 업로드 미리보기: 카드별 기본값으로 카테고리 빈 칸을 채움. 카드 연결을 바꾸면 자동으로 채운 칸만 새 기본값으로 교체, 직접 고른 칸은 유지. 미사용 카테고리는 채우지 않음

## 말줄임 텍스트 툴팁 디자인 — ✅ 구현 완료 (2026-12-14, 미커밋·브라우저 미확인)
- 공통 `static/js/common/tooltip.js` (config.html 에서 모든 화면 공통 로드). 진한 ink 배경 + 밝은 글자, rounded-lg, text-xs, 최대 폭 max-w-xs, z-[70](모달·로딩·토스트 위)
- 규칙: `.truncate` 글자가 **실제로 잘렸을 때만** 전체 내용을 띄움 (마크업 추가 불필요). 잘리지 않아도 설명이 필요한 곳은 `data-tooltip="문구"`
  - 350ms 지연, 떠 있을 때 옆 대상으로 옮기면 바로 전환, 위 공간 없으면 아래로·좌우 화면 안 보정
  - 키보드 포커스(:focus-visible)·터치 탭 토글 대응, 스크롤·Esc·화면 전환 때 닫힘
- 잘린 글자의 `title` 제거: 첨부파일명(지출·고정지출·수입), 업로드 미리보기 카드·메모, 승인내역 메모. 업로드 미리보기 행 상태 사유는 `data-tooltip`
- 남김: 아이콘 버튼의 `title`(수정·삭제·이전 달 등)은 브라우저 기본 툴팁 그대로 — 커스텀 툴팁 + `aria-label` 로 옮길지는 추후 결정
- 클래스는 JS 안에 있으므로 수정 후 `npm run tw:build`

## 고정지출과 엑셀 업로드 지출의 이중 집계 개선 (미착수) ← **다음 작업**
- 현상: 고정지출로 등록된 내역(구독료·통신비 등)이 카드로 결제되면, 이용내역 엑셀 업로드 시 **같은 결제가 일반 지출로 또 등록**되어 월 합계에 두 번 잡힌다
  - 고정지출은 회차를 저장하지 않고 주기로 계산하고(`FixedExpenseService.calculateMonthlyTotal/Totals`), 일반 지출은 행으로 저장된다 → 둘을 더하는 곳에서 겹침
  - 합산 위치: `ExpenseFacade.findMonthSummary` → `ExpenseService.findMonthSummary`(`expenseTotal.add(fixedExpenseTotal)`), 대시보드 추이 `DashboardFacade`(directs + fixeds), 지출 요약의 가용 금액·사용률
- 방향 후보 (착수 시 결정)
  1. **업로드 미리보기에서 감지** — 같은 계좌(또는 결제수단 미지정)·비슷한 금액·고정지출 예정일 근처 거래를 "고정지출과 중복 의심" 상태로 표시하고 기본 체크 해제. 가장 단순, 등록 자체를 막음
  2. **연결 저장** — 지출에 `FIXED_EXPENSE_ID`(+회차월)를 두어 고정지출 회차와 연결하고, 연결된 달은 고정지출 계산에서 빼거나 지출 쪽을 합계에서 제외. 정확하지만 DB·집계 로직 변경 범위가 큼
  3. 1번으로 시작하고, 사용자가 "고정지출로 처리"를 고르면 2번처럼 연결 저장
- 정할 것: 매칭 기준(금액 오차 허용 여부, 예정일 ±며칠, 가맹점명 사용 여부), 자동이체(`AUTO_PAY_AT`)·결제수단 미지정 고정지출 처리, 이미 이중으로 들어간 과거 데이터 정리 여부
- 관련 위치: `expense/service/ExpenseImportService.classifyRow`(상태 추가 시 `ExpenseImportRowStatus`), `fixedexpense/service/FixedExpenseService`, `TB_EX_FIXED_EXPENSE`(ACCOUNT_ID·AUTO_PAY_AT·주기), `templates/expense/index.html` 미리보기 배지
- 착수 시 `backend-architect` 로 매칭·집계 설계부터

## 엑셀 업로드 모달 — 총합계·선택 지출합계 표시 — ✅ 구현 완료 (2026-12-14, 미커밋·브라우저 미확인)
- 상태 칩 줄 오른쪽: "전체 N건 · 총합계 X원" — 상태와 무관하게 파일 전체 행 금액 합계(엑셀 마지막 합계행과 같은 기준, 합계행 자체는 파서가 건너뜀). 금액을 못 읽은 형식 오류 행만 제외
- 하단: "선택 N건 · X원 · 카테고리 미선택 M건" — 체크한 등록 가능 행(확정 전환 포함) 합계, `exImportSyncControls()` 에서 체크·전체선택·카드 연결 변경 때마다 갱신
- 할부는 총액 기준. 화면 계산만 (서버 변경 없음)
- 남은 확인: 실제 신한 파일로 총합계가 엑셀 합계행과 같은지

## 설정 메뉴 활성화 + 메뉴별 데이터 초기화 (미착수)
- 요구: 사이드바 '설정' 메뉴를 실제 화면으로 만들고, **메뉴별(지출·수입·고정지출·계좌·카드 등) 내 데이터를 초기화**하는 기능 제공
- 현재 상태: 메뉴 버튼(`fragments/sidebar.html` `hx-get="/setting"`)과 `setting/controller/SettingController`(뷰 반환만), `templates/setting/index.html`(18줄 자리표시)만 있음
- 정할 것 (착수 시 `backend-architect` 로 설계)
  - 초기화 방식: 논리 삭제(`DEL_AT='Y'`, 기존 삭제 규칙과 동일) vs 물리 삭제. 첨부파일(`TB_CO_FILES`, 디스크 파일)도 함께 정리할지
  - 범위·순서 의존성: 계좌·카드는 지출·수입·고정지출이 참조(ACCOUNT_ID) → 계좌만 지우면 참조가 남음. 계좌 초기화 시 연결 내역도 같이 지울지, 막을지 (현재 계좌 삭제는 사용 중이면 차단)
  - 기간 지정 여부(전체 / 특정 월·기간), 엑셀 업로드로 들어온 건만 지우는 옵션(`APPROVAL_NO IS NOT NULL`)이 필요한지
  - 안전장치: 확인 모달 + 메뉴명/문구 직접 입력 확인, 삭제 건수 미리 보여주기, 실행 후 토스트. 되돌리기 불가 안내
  - 다른 사용자 데이터에 영향 없도록 USER_ID 범위 강제 (`@TenantId` 로 자동 필터되지만 벌크 삭제 쿼리는 직접 조건 명시 확인)
- 설정 화면에 같이 둘 후보: 회원가입 허용 여부는 서버 설정(`app.signup.enabled`)이라 화면에 두지 않음, 내 정보/비밀번호 변경 위치 정리
- 관련 위치: `setting/**`, 각 도메인 Service(`ExpenseService`·`IncomeService`·`FixedExpenseService`·`AccountService`) + Facade 에서 조합, `AttachFileService.deleteByGroup`
- 착수 시 `backend-architect` → 화면은 `frontend-convention`·`tailwind-ui-architect`, JS 는 `javascript-architect`
