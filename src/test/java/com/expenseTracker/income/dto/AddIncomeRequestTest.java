package com.expenseTracker.income.dto;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/** 수입은 실제로 들어온 돈만 기록한다 — 소득일자는 오늘까지만 허용 */
class AddIncomeRequestTest {

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    private static AddIncomeRequest request(LocalDate incomeDt) {
        return new AddIncomeRequest(null, "INCOMETYPE_001", incomeDt, BigDecimal.TEN, "급여", null, null);
    }

    @Test
    void 소득일자가_오늘이면_통과한다() {
        assertThat(validator.validate(request(LocalDate.now()))).isEmpty();
    }

    @Test
    void 소득일자가_내일이면_거부한다() {
        Set<ConstraintViolation<AddIncomeRequest>> violations = validator.validate(request(LocalDate.now().plusDays(1)));

        assertThat(violations).extracting(ConstraintViolation::getMessage)
                .containsExactly("소득일자는 오늘 이후로 지정할 수 없습니다.");
    }

    @Test
    void 첨부파일_그룹ID는_비었거나_UUID여야_한다() {
        LocalDate today = LocalDate.now();
        assertThat(validator.validate(new AddIncomeRequest(null, "INCOMETYPE_001", today, BigDecimal.TEN, "급여", null,
                "11111111-2222-3333-4444-555555555555"))).isEmpty();
        assertThat(validator.validate(new AddIncomeRequest(null, "INCOMETYPE_001", today, BigDecimal.TEN, "급여", null, "")))
                .isEmpty();
        assertThat(validator.validate(new AddIncomeRequest(null, "INCOMETYPE_001", today, BigDecimal.TEN, "급여", null, "../../x")))
                .extracting(ConstraintViolation::getMessage).containsExactly("첨부파일 정보가 올바르지 않습니다.");
    }
}
