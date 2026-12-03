package com.expenseTracker.dashboard.service;

import com.expenseTracker.common.exception.BusinessException;
import com.expenseTracker.dashboard.dto.DashboardRecentResponse;
import com.expenseTracker.dashboard.dto.DashboardResponse;
import com.expenseTracker.dashboard.dto.DashboardTrendResponse;
import com.expenseTracker.expense.dto.ExpenseResponse;
import com.expenseTracker.expense.dto.ExpenseSummaryResponse;
import com.expenseTracker.income.dto.IncomeResponse;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/**
 * 대시보드 조립 규칙 (조회 전용, 저장소 없음).
 * 여러 도메인에서 받은 값을 화면 한 장으로 합치는 규칙 — 조회 가능한 월, 최근 내역 병합·정렬, 추이 구성 — 을 맡는다.
 */
@Service
public class DashboardService {

    public static final String KIND_INCOME = "INCOME";
    public static final String KIND_EXPENSE = "EXPENSE";
    private static final int RECENT_LIMIT = 10;

    /** 대시보드는 이번 달까지만 본다 — 미래 달은 아직 수입이 없어 남은 금액이 모두 '초과'로 보이기 때문 */
    public void validateYearMonth(YearMonth yearMonth) {
        if (yearMonth.isAfter(YearMonth.now())) {
            throw new BusinessException("이번 달 이후의 대시보드는 조회할 수 없습니다.");
        }
    }

    /**
     * 최근 내역 — 그 달 수입과 지출(할부는 그 달 회차)을 합쳐 최신순 10건.
     * '최근'이므로 오늘 이후 날짜(예: 이번 달 말일 할부 청구분)는 뺀다. 합계·현황에는 그대로 포함된다.
     * 같은 날짜는 지출 → 수입, 그 안에서는 id 역순으로 정렬해 결과가 항상 같게 한다.
     */
    public List<DashboardRecentResponse> mergeRecent(List<IncomeResponse> incomes, List<ExpenseResponse> expenses, LocalDate today) {
        Stream<DashboardRecentResponse> incomeRows = incomes.stream()
                .map(i -> new DashboardRecentResponse(KIND_INCOME, i.incomeId(), i.incomeDt(), i.incomeTypeCd(), i.incomeTypeNm(),
                        i.content(), i.amount(), null, null));
        Stream<DashboardRecentResponse> expenseRows = expenses.stream()
                .map(e -> new DashboardRecentResponse(KIND_EXPENSE, e.expenseId(), e.chargeDt(), e.categoryCd(), e.categoryNm(),
                        e.merchantNm(), e.chargeAmount(), e.installmentNo(), e.installmentMonths()));

        return Stream.concat(incomeRows, expenseRows)
                .filter(r -> !r.date().isAfter(today))
                .sorted(Comparator.comparing(DashboardRecentResponse::date).reversed()
                        .thenComparing(r -> KIND_EXPENSE.equals(r.kind()) ? 0 : 1)
                        .thenComparing(Comparator.comparing(DashboardRecentResponse::id).reversed()))
                .limit(RECENT_LIMIT)
                .toList();
    }

    /** 응답 조립 — 금액 요약은 지출 월 요약 값을 그대로, 지난달 수입과 추이는 월별 합계 맵에서 꺼낸다 */
    public DashboardResponse buildResponse(YearMonth yearMonth, Map<YearMonth, BigDecimal> incomes, Map<YearMonth, BigDecimal> directs,
                                           Map<YearMonth, BigDecimal> fixeds, ExpenseSummaryResponse summary,
                                           List<DashboardRecentResponse> recent) {
        List<DashboardTrendResponse> trend = incomes.keySet().stream()
                .sorted()
                .map(m -> new DashboardTrendResponse(m.toString(), incomes.get(m), directs.get(m), directs.get(m).add(fixeds.get(m))))
                .toList();

        return new DashboardResponse(
                yearMonth.toString(),
                summary.incomeTotal(),
                incomes.getOrDefault(yearMonth.minusMonths(1), BigDecimal.ZERO),
                summary.expenseTotal(),
                summary.prevExpenseTotal(),
                summary.fixedExpenseTotal(),
                summary.availableTotal(),
                summary.remainingTotal(),
                summary.usageRate(),
                summary.categories(),
                recent,
                trend);
    }
}
