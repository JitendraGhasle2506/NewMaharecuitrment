package com.maharecruitment.gov.in.web.service.dashboard.impl;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.Month;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;

import com.maharecruitment.gov.in.department.entity.DepartmentApplicationStatus;
import com.maharecruitment.gov.in.payroll.entity.ArrearsEntry;
import com.maharecruitment.gov.in.payroll.entity.PayrollRun;
import com.maharecruitment.gov.in.payroll.entity.RunStatus;
import com.maharecruitment.gov.in.payroll.repository.ArrearsEntryRepository;
import com.maharecruitment.gov.in.payroll.repository.PayrollRunRepository;
import com.maharecruitment.gov.in.payroll.service.PayrollAccessService;
import com.maharecruitment.gov.in.payroll.service.PayrollPermission;
import com.maharecruitment.gov.in.recruitment.entity.EmployeePipPlan;
import com.maharecruitment.gov.in.recruitment.entity.InternalVacancyOpeningStatus;
import com.maharecruitment.gov.in.recruitment.entity.RecruitmentCandidateStatus;
import com.maharecruitment.gov.in.recruitment.entity.RecruitmentNotificationStatus;
import com.maharecruitment.gov.in.web.service.dashboard.HRDashboardInsightsService;
import com.maharecruitment.gov.in.web.service.dashboard.model.HRInsightsView;
import com.maharecruitment.gov.in.web.service.dashboard.model.HRInsightsView.ActionItem;
import com.maharecruitment.gov.in.web.service.dashboard.model.HRInsightsView.PayrollSummary;
import com.maharecruitment.gov.in.web.service.dashboard.model.HRInsightsView.PersonEvent;
import com.maharecruitment.gov.in.web.service.dashboard.model.HRInsightsView.StageCount;
import com.maharecruitment.gov.in.web.service.dashboard.model.HRInsightsView.TrendBar;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

@Service
public class HRDashboardInsightsServiceImpl implements HRDashboardInsightsService {

    private static final Logger log = LoggerFactory.getLogger(HRDashboardInsightsServiceImpl.class);
    private static final int EVENT_WINDOW_DAYS = 7;
    private static final int TREND_MONTHS = 6;
    private static final String ACTIVE = "ACTIVE";
    private static final BigDecimal LAKH = BigDecimal.valueOf(100_000);
    private static final BigDecimal CRORE = BigDecimal.valueOf(10_000_000);

    @PersistenceContext
    private EntityManager entityManager;

    private final PayrollAccessService payrollAccess;
    private final PayrollRunRepository payrollRunRepository;
    private final ArrearsEntryRepository arrearsRepository;

    public HRDashboardInsightsServiceImpl(
            PayrollAccessService payrollAccess,
            PayrollRunRepository payrollRunRepository,
            ArrearsEntryRepository arrearsRepository) {
        this.payrollAccess = payrollAccess;
        this.payrollRunRepository = payrollRunRepository;
        this.arrearsRepository = arrearsRepository;
    }

    @Override
    public HRInsightsView getInsights(Authentication authentication) {
        LocalDate today = LocalDate.now();

        Map<DepartmentApplicationStatus, Long> requestCounts = safe("requestCounts", () -> countByEnum(
                "select a.applicationStatus, count(a) from DepartmentProjectApplicationEntity a group by a.applicationStatus",
                DepartmentApplicationStatus.class), Map.of());
        Map<InternalVacancyOpeningStatus, Long> vacancyCounts = safe("vacancyCounts", () -> countByEnum(
                "select v.status, count(v) from InternalVacancyOpeningEntity v group by v.status",
                InternalVacancyOpeningStatus.class), Map.of());
        Map<RecruitmentCandidateStatus, Long> candidateCounts = safe("candidateCounts", () -> countByEnum(
                "select d.candidateStatus, count(d) from RecruitmentInterviewDetailEntity d group by d.candidateStatus",
                RecruitmentCandidateStatus.class), Map.of());
        Map<RecruitmentNotificationStatus, Long> notificationCounts = safe("notificationCounts", () -> countByEnum(
                "select n.status, count(n) from RecruitmentNotificationEntity n group by n.status",
                RecruitmentNotificationStatus.class), Map.of());

        long relievingInProgress = safe("relievingInProgress", () -> scalar(
                "select count(r) from EmployeeRelievingEntity r where upper(r.status) in ('INITIATED','APPROVED')"), 0L);
        long exitsThisMonth = safe("exitsThisMonth", () -> entityManager.createQuery(
                "select count(r) from EmployeeRelievingEntity r where r.exitDate between :startDate and :endDate", Long.class)
                .setParameter("startDate", today.withDayOfMonth(1))
                .setParameter("endDate", today.withDayOfMonth(today.lengthOfMonth()))
                .getSingleResult(), 0L);
        long activePips = safe("activePips", () -> entityManager.createQuery(
                "select count(p) from EmployeePipPlan p where p.status = :status", Long.class)
                .setParameter("status", EmployeePipPlan.Status.UNDER_REVIEW)
                .getSingleResult(), 0L);

        long awaitingHr = requestCounts.getOrDefault(DepartmentApplicationStatus.SUBMITTED_TO_HR, 0L)
                + requestCounts.getOrDefault(DepartmentApplicationStatus.CORRECTED_BY_DEPARTMENT, 0L);
        long vacanciesToApprove = vacancyCounts.getOrDefault(InternalVacancyOpeningStatus.PENDING_HR_APPROVAL, 0L);

        PayrollSummary payroll = canViewPayroll(authentication) ? safe("payroll", this::buildPayroll, null) : null;

        List<ActionItem> actions = new ArrayList<>();
        actions.add(new ActionItem("Department requests awaiting HR", (int) awaitingHr,
                "/hr/department-requests", "red", "fa-solid fa-inbox"));
        actions.add(new ActionItem("Vacancies pending HR approval", (int) vacanciesToApprove,
                "/hr/internal-vacancies", "amber", "fa-solid fa-briefcase"));
        if (payroll != null) {
            actions.add(new ActionItem("Payroll runs awaiting action",
                    payroll.awaitingVerify() + payroll.awaitingApproval() + payroll.awaitingLock(),
                    "/payroll/runs", "blue", "fa-solid fa-money-check-dollar"));
            actions.add(new ActionItem("Pending arrears", payroll.pendingArrears(),
                    "/payroll/arrears", "amber", "fa-solid fa-clock-rotate-left"));
        }

        List<StageCount> requestStages = stages(requestCounts, List.of(
                DepartmentApplicationStatus.SUBMITTED_TO_HR,
                DepartmentApplicationStatus.HR_SENT_BACK,
                DepartmentApplicationStatus.CORRECTED_BY_DEPARTMENT,
                DepartmentApplicationStatus.HR_APPROVED,
                DepartmentApplicationStatus.HR_REJECTED,
                DepartmentApplicationStatus.AUDITOR_REVIEW,
                DepartmentApplicationStatus.AUDITOR_SENT_BACK,
                DepartmentApplicationStatus.AUDITOR_APPROVED,
                DepartmentApplicationStatus.COMPLETED), DepartmentApplicationStatus::getDisplayName);
        List<StageCount> vacancyStages = stages(vacancyCounts, List.of(
                InternalVacancyOpeningStatus.DRAFT,
                InternalVacancyOpeningStatus.PENDING_HR_APPROVAL,
                InternalVacancyOpeningStatus.OPEN,
                InternalVacancyOpeningStatus.REJECTED_BY_HR,
                InternalVacancyOpeningStatus.CLOSED), HRDashboardInsightsServiceImpl::humanize);
        List<StageCount> candidateStages = stages(candidateCounts, List.of(
                RecruitmentCandidateStatus.SUBMITTED_BY_AGENCY,
                RecruitmentCandidateStatus.SHORTLISTED_BY_DEPARTMENT,
                RecruitmentCandidateStatus.INTERVIEW_REQUEST_SENT_BY_AGENCY,
                RecruitmentCandidateStatus.INTERVIEW_SCHEDULED_BY_AGENCY,
                RecruitmentCandidateStatus.REJECTED_BY_DEPARTMENT), HRDashboardInsightsServiceImpl::humanize);

        return new HRInsightsView(
                actions,
                requestStages,
                vacancyStages,
                candidateStages,
                notificationCounts.getOrDefault(RecruitmentNotificationStatus.PENDING_ALLOCATION, 0L).intValue(),
                notificationCounts.getOrDefault(RecruitmentNotificationStatus.IN_PROGRESS, 0L).intValue(),
                notificationCounts.getOrDefault(RecruitmentNotificationStatus.CLOSED, 0L).intValue(),
                (int) relievingInProgress,
                (int) exitsThisMonth,
                (int) activePips,
                payroll,
                safe("birthdays", () -> peopleEvents(today, true), List.<PersonEvent>of()),
                safe("anniversaries", () -> peopleEvents(today, false), List.<PersonEvent>of()));
    }

    /** One failing section is logged and left empty instead of breaking the whole dashboard. */
    private <T> T safe(String section, Supplier<T> loader, T fallback) {
        try {
            return loader.get();
        } catch (RuntimeException ex) {
            log.warn("HR dashboard section '{}' could not be loaded", section, ex);
            return fallback;
        }
    }

    // ---- recruitment helpers -------------------------------------------------------------------------------

    private <E extends Enum<E>> Map<E, Long> countByEnum(String jpql, Class<E> type) {
        Map<E, Long> counts = new LinkedHashMap<>();
        for (Object[] row : entityManager.createQuery(jpql, Object[].class).getResultList()) {
            if (type.isInstance(row[0])) {
                counts.put(type.cast(row[0]), ((Number) row[1]).longValue());
            }
        }
        return counts;
    }

    private long scalar(String jpql) {
        return entityManager.createQuery(jpql, Long.class).getSingleResult();
    }

    private <E extends Enum<E>> List<StageCount> stages(Map<E, Long> counts, List<E> order, Function<E, String> label) {
        long max = order.stream().mapToLong(stage -> counts.getOrDefault(stage, 0L)).max().orElse(0);
        return order.stream()
                .map(stage -> {
                    long count = counts.getOrDefault(stage, 0L);
                    return new StageCount(label.apply(stage), count, max > 0 ? (int) (count * 100 / max) : 0);
                })
                .toList();
    }

    private static String humanize(Enum<?> value) {
        String lower = value.name().toLowerCase(Locale.ENGLISH).replace('_', ' ');
        return Character.toUpperCase(lower.charAt(0)) + lower.substring(1);
    }

    // ---- birthdays and anniversaries -----------------------------------------------------------------------

    private List<PersonEvent> peopleEvents(LocalDate today, boolean birthdays) {
        String field = birthdays ? "e.dateOfBirth" : "e.joiningDate";
        LocalDate end = today.plusDays(EVENT_WINDOW_DAYS);
        Set<Integer> months = Set.of(today.getMonthValue(), end.getMonthValue());
        List<Object[]> rows = entityManager.createQuery(
                "select e.fullName, " + field + " from EmployeeEntity e where upper(e.status) = :active and "
                        + field + " is not null and extract(month from " + field + ") in :months",
                Object[].class)
                .setParameter("active", ACTIVE)
                .setParameter("months", months)
                .getResultList();

        List<PersonEvent> events = new ArrayList<>();
        for (Object[] row : rows) {
            LocalDate origin = (LocalDate) row[1];
            LocalDate next = occurrence(origin, today.getYear());
            if (next.isBefore(today)) {
                next = occurrence(origin, today.getYear() + 1);
            }
            long days = java.time.temporal.ChronoUnit.DAYS.between(today, next);
            int years = next.getYear() - origin.getYear();
            if (days > EVENT_WINDOW_DAYS || (!birthdays && years < 1)) {
                continue;
            }
            String name = row[0] == null || row[0].toString().isBlank() ? "Employee" : row[0].toString().trim();
            events.add(new PersonEvent(name, initials(name),
                    next.getDayOfMonth() + " " + next.getMonth().getDisplayName(TextStyle.SHORT, Locale.ENGLISH),
                    years, days == 0 ? "Today" : days == 1 ? "Tomorrow" : "In " + days + " days"));
        }
        events.sort(Comparator.comparing(PersonEvent::when, Comparator.comparingInt(HRDashboardInsightsServiceImpl::whenOrder))
                .thenComparing(PersonEvent::name, String.CASE_INSENSITIVE_ORDER));
        return events.stream().limit(8).toList();
    }

    private static int whenOrder(String when) {
        return switch (when) {
            case "Today" -> 0;
            case "Tomorrow" -> 1;
            default -> Integer.parseInt(when.replaceAll("\\D", ""));
        };
    }

    private static LocalDate occurrence(LocalDate origin, int year) {
        // 29 February falls back to 28 February in non-leap years
        return origin.getMonth() == Month.FEBRUARY && origin.getDayOfMonth() == 29 && !java.time.Year.isLeap(year)
                ? LocalDate.of(year, 2, 28)
                : LocalDate.of(year, origin.getMonth(), origin.getDayOfMonth());
    }

    private static String initials(String name) {
        String[] words = name.split("\\s+");
        if (words.length == 1) {
            return words[0].substring(0, Math.min(2, words[0].length())).toUpperCase();
        }
        return ("" + words[0].charAt(0) + words[words.length - 1].charAt(0)).toUpperCase();
    }

    // ---- payroll -------------------------------------------------------------------------------------------

    private boolean canViewPayroll(Authentication authentication) {
        return authentication != null && payrollAccess.hasAny(authentication,
                PayrollPermission.PAYSLIP_VIEW_ALL, PayrollPermission.RUN_CREATE, PayrollPermission.RUN_VERIFY,
                PayrollPermission.RUN_APPROVE, PayrollPermission.RUN_LOCK);
    }

    private record Period(int year, int month) {
    }

    private PayrollSummary buildPayroll() {
        List<PayrollRun> live = payrollRunRepository.findAllByOrderByYearDescMonthDescIdDesc().stream()
                .filter(run -> run.getStatus() != RunStatus.CANCELLED)
                .toList();
        Map<Period, List<PayrollRun>> byMonth = live.stream().collect(Collectors.groupingBy(
                run -> new Period(run.getYear(), run.getMonth()), LinkedHashMap::new, Collectors.toList()));
        List<Period> periods = new ArrayList<>(byMonth.keySet());

        List<ArrearsEntry> pending = arrearsRepository.findAllActive().stream()
                .filter(entry -> ArrearsEntry.PENDING.equals(entry.getStatus()))
                .toList();
        int awaitingVerify = (int) live.stream().filter(run -> run.getStatus() == RunStatus.DRAFT).count();
        int awaitingApproval = (int) live.stream().filter(run -> run.getStatus() == RunStatus.VERIFIED).count();
        int awaitingLock = (int) live.stream().filter(run -> run.getStatus() == RunStatus.APPROVED).count();
        String arrearsAmount = compact(pending.stream().map(ArrearsEntry::getAmount)
                .filter(java.util.Objects::nonNull).reduce(BigDecimal.ZERO, BigDecimal::add));

        if (periods.isEmpty()) {
            return new PayrollSummary(false, "", 0, "-", "-", "-", "", true, awaitingVerify, awaitingApproval,
                    awaitingLock, pending.size(), arrearsAmount, List.of());
        }

        Period latest = periods.get(0);
        List<PayrollRun> latestRuns = byMonth.get(latest);
        BigDecimal gross = total(latestRuns, true);
        BigDecimal net = total(latestRuns, false);
        String change = "";
        boolean up = true;
        if (periods.size() > 1) {
            BigDecimal before = total(byMonth.get(periods.get(1)), false);
            if (before.signum() > 0) {
                BigDecimal pct = net.subtract(before).multiply(BigDecimal.valueOf(100))
                        .divide(before, 1, RoundingMode.HALF_UP);
                up = pct.signum() >= 0;
                change = (up ? "+" : "") + pct + "% vs " + label(periods.get(1));
            }
        }

        List<Period> window = new ArrayList<>(periods.subList(0, Math.min(TREND_MONTHS, periods.size())));
        java.util.Collections.reverse(window);
        BigDecimal max = window.stream().map(p -> total(byMonth.get(p), false))
                .max(Comparator.naturalOrder()).orElse(BigDecimal.ZERO);
        List<TrendBar> trend = window.stream().map(p -> {
            BigDecimal value = total(byMonth.get(p), false);
            int percent = max.signum() > 0 ? Math.max(4, value.multiply(BigDecimal.valueOf(100))
                    .divide(max, 0, RoundingMode.HALF_UP).intValue()) : 0;
            return new TrendBar(label(p), compact(value), percent, p.equals(latest));
        }).toList();

        return new PayrollSummary(true, label(latest),
                latestRuns.stream().mapToInt(PayrollRun::getEmployeeCount).sum(),
                compact(gross), compact(net), compact(gross.subtract(net)), change, up,
                awaitingVerify, awaitingApproval, awaitingLock, pending.size(), arrearsAmount, trend);
    }

    private static BigDecimal total(List<PayrollRun> runs, boolean gross) {
        return runs.stream()
                .map(run -> gross ? run.getTotalGross() : run.getTotalNet())
                .filter(java.util.Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private static String label(Period period) {
        return Month.of(period.month()).getDisplayName(TextStyle.SHORT, Locale.ENGLISH) + " " + period.year();
    }

    /** Indian grouping: lakh and crore. */
    private static String compact(BigDecimal amount) {
        BigDecimal value = amount == null ? BigDecimal.ZERO : amount;
        if (value.abs().compareTo(CRORE) >= 0) {
            return "₹" + value.divide(CRORE, 2, RoundingMode.HALF_UP) + " Cr";
        }
        if (value.abs().compareTo(LAKH) >= 0) {
            return "₹" + value.divide(LAKH, 2, RoundingMode.HALF_UP) + " L";
        }
        return "₹" + value.setScale(0, RoundingMode.HALF_UP);
    }
}
