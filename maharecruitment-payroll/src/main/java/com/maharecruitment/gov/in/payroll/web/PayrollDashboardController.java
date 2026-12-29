package com.maharecruitment.gov.in.payroll.web;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Month;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import com.maharecruitment.gov.in.payroll.entity.ArrearsEntry;
import com.maharecruitment.gov.in.payroll.entity.PayrollRun;
import com.maharecruitment.gov.in.payroll.entity.RunStatus;
import com.maharecruitment.gov.in.payroll.repository.ArrearsEntryRepository;
import com.maharecruitment.gov.in.payroll.repository.BillGroupRepository;
import com.maharecruitment.gov.in.payroll.repository.EmployeeSalaryRepository;
import com.maharecruitment.gov.in.payroll.repository.PayComponentRepository;
import com.maharecruitment.gov.in.payroll.repository.PayrollEmployeeRepository;
import com.maharecruitment.gov.in.payroll.repository.PayrollRunEmployeeRepository;
import com.maharecruitment.gov.in.payroll.repository.PayrollRunRepository;
import com.maharecruitment.gov.in.payroll.repository.SalaryStructureRepository;
import com.maharecruitment.gov.in.payroll.service.PayrollAccessService;
import com.maharecruitment.gov.in.payroll.service.PayrollPermission;

/** Landing page of MahaIT Payroll Management: the latest month's figures, a six-month trend and what needs attention. */
@Controller
@RequestMapping("/payroll")
public class PayrollDashboardController {

    private static final int TREND_MONTHS = 6;
    private static final int CHART_WIDTH = 640;
    private static final int CHART_BASE = 190;
    private static final int CHART_TOP = 30;

    private final PayrollAccessService access;
    private final PayrollRunRepository runRepository;
    private final ArrearsEntryRepository arrearsRepository;
    private final PayComponentRepository componentRepository;
    private final SalaryStructureRepository structureRepository;
    private final BillGroupRepository billGroupRepository;
    private final EmployeeSalaryRepository salaryRepository;
    private final PayrollRunEmployeeRepository runEmployeeRepository;
    private final PayrollEmployeeRepository employeeRepository;

    public PayrollDashboardController(PayrollAccessService access, PayrollRunRepository runRepository,
            ArrearsEntryRepository arrearsRepository, PayComponentRepository componentRepository,
            SalaryStructureRepository structureRepository, BillGroupRepository billGroupRepository,
            EmployeeSalaryRepository salaryRepository, PayrollRunEmployeeRepository runEmployeeRepository,
            PayrollEmployeeRepository employeeRepository) {
        this.employeeRepository = employeeRepository;
        this.runEmployeeRepository = runEmployeeRepository;
        this.access = access;
        this.runRepository = runRepository;
        this.arrearsRepository = arrearsRepository;
        this.componentRepository = componentRepository;
        this.structureRepository = structureRepository;
        this.billGroupRepository = billGroupRepository;
        this.salaryRepository = salaryRepository;
    }

    /**
     * A summary card. Adding a figure to the dashboard is one more Kpi in the list built below: the page renders
     * whatever list it is given. tone is blue, green, amber or red; trend is empty, "up" or "down".
     */
    public record Kpi(String label, String value, String hint, String tone, String icon, String trend, String url) {
        /** A card that is not a link. */
        public Kpi(String label, String value, String hint, String tone, String icon, String trend) {
            this(label, value, hint, tone, icon, trend, "");
        }
    }

    /** One employee of the drill-down list behind the "Employees paid" card. */
    public record PaidRow(String name, String code, String designation, String bill, String status, String lineStatus,
            String paidDays, String lopDays, BigDecimal gross, BigDecimal net) {
    }

    /** A quick link. perm is the payroll permission needed to see it, or null for everyone on the dashboard. */
    public record Shortcut(String title, String text, String icon, String url, String perm) {
    }

    /** One line of the getting-started checklist. */
    public record SetupStep(String title, String text, String url, boolean done) {
    }

    /** One bar of the trend chart; coordinates are SVG units so the page needs no style attributes. */
    public record Bar(String label, String amount, int x, int y, int width, int height, boolean latest) {
    }

    public record StatusCount(String status, long count) {
    }

    private record Period(int year, int month) {
    }

    @GetMapping({ "", "/", "/dashboard" })
    public String dashboard(Authentication authentication, Model model) {
        boolean viewAll = access.hasAny(authentication, PayrollPermission.PAYSLIP_VIEW_ALL, PayrollPermission.RUN_CREATE,
                PayrollPermission.RUN_VERIFY, PayrollPermission.RUN_APPROVE, PayrollPermission.RUN_LOCK);
        if (!viewAll) {
            if (access.has(authentication, PayrollPermission.PAYSLIP_VIEW_SELF)) {
                return "redirect:/payroll/my-payslips";
            }
            throw new AccessDeniedException("No payroll permission");
        }

        List<PayrollRun> all = runRepository.findAllByOrderByYearDescMonthDescIdDesc();
        List<PayrollRun> live = all.stream().filter(r -> r.getStatus() != RunStatus.CANCELLED).toList();

        // one entry per month, newest first
        Map<Period, List<PayrollRun>> byMonth = new LinkedHashMap<>();
        for (PayrollRun run : live) {
            byMonth.computeIfAbsent(new Period(run.getYear(), run.getMonth()), k -> new ArrayList<>()).add(run);
        }
        List<Period> periods = new ArrayList<>(byMonth.keySet());

        model.addAttribute("hasData", !periods.isEmpty());
        List<Kpi> kpis = new ArrayList<>();
        if (!periods.isEmpty()) {
            Period latest = periods.get(0);
            List<PayrollRun> latestRuns = byMonth.get(latest);
            BigDecimal gross = sum(latestRuns, true);
            BigDecimal net = sum(latestRuns, false);
            String netHint = latestRuns.size() + " bill(s)";
            String trend = "";
            if (periods.size() > 1) {
                BigDecimal before = sum(byMonth.get(periods.get(1)), false);
                if (before.signum() > 0) {
                    BigDecimal change = net.subtract(before).multiply(BigDecimal.valueOf(100))
                            .divide(before, 1, RoundingMode.HALF_UP);
                    trend = change.signum() >= 0 ? "up" : "down";
                    netHint = (change.signum() >= 0 ? "+" : "") + change + "% vs " + label(periods.get(1));
                }
            }
            Set<Long> activeIds = activeEmployeeIds();
            model.addAttribute("latestLabel", label(latest));
            kpis.add(new Kpi("Employees paid", String.valueOf(latestRuns.stream().mapToLong(r -> runEmployeeRepository.findByRunId(r.getId()).stream()
                            .filter(l -> activeIds.contains(l.getEmployeeId())).count()).sum()),
                    latestRuns.size() + " bill(s) in " + label(latest), "blue", "fa-solid fa-users", "", "/payroll/dashboard/employees"));
            kpis.add(new Kpi("Gross salary", compact(gross), "before deductions", "blue", "fa-solid fa-sack-dollar", ""));
            kpis.add(new Kpi("Net payable", compact(net), netHint, "green", "fa-solid fa-wallet", trend));
            kpis.add(new Kpi("Deductions", compact(gross.subtract(net)), "PF, PT and others", "amber",
                    "fa-solid fa-scissors", ""));
            model.addAttribute("statuses", latestRuns.stream()
                    .collect(Collectors.groupingBy(r -> r.getStatus().name(), LinkedHashMap::new, Collectors.counting()))
                    .entrySet().stream().map(e -> new StatusCount(e.getKey(), e.getValue())).toList());
            model.addAttribute("bars", bars(periods, byMonth));
        } else {
            String none = "\u2014";
            kpis.add(new Kpi("Employees paid", none, "after the first run", "blue", "fa-solid fa-users", ""));
            kpis.add(new Kpi("Gross salary", none, "after the first run", "blue", "fa-solid fa-sack-dollar", ""));
            kpis.add(new Kpi("Net payable", none, "after the first run", "green", "fa-solid fa-wallet", ""));
            kpis.add(new Kpi("Deductions", none, "after the first run", "amber", "fa-solid fa-scissors", ""));
        }
        model.addAttribute("kpis", kpis);

        List<SetupStep> setup = List.of(
                new SetupStep("Pay components", "Basic, DA, HRA, PF and the rest", "/payroll/masters/components",
                        componentRepository.count() > 0),
                new SetupStep("Salary structures", "Which components each structure pays", "/payroll/masters/structures",
                        structureRepository.count() > 0),
                new SetupStep("Bill groups", "Who is paid together", "/payroll/bill-groups", billGroupRepository.count() > 0),
                new SetupStep("Employee salaries", "Assign a salary to every employee",
                        "/payroll/masters/employee-components/assign", salaryRepository.count() > 0),
                new SetupStep("First payroll run", "Generate, verify, approve and lock", "/payroll/runs", !periods.isEmpty()));
        long done = setup.stream().filter(SetupStep::done).count();
        model.addAttribute("setup", setup);
        model.addAttribute("setupDone", done);
        model.addAttribute("setupTotal", setup.size());
        model.addAttribute("setupComplete", done == setup.size());
        // the progress ring is an SVG circle of circumference 100, so the filled part is just the percentage
        model.addAttribute("setupPercent", done * 100 / setup.size());
        model.addAttribute("shortcuts", List.of(
                new Shortcut("Payroll runs", "Generate and process monthly bills", "fa-solid fa-money-check-dollar", "/payroll/runs", "RUN_CREATE"),
                new Shortcut("Arrears", "Pay amounts owed for earlier months", "fa-solid fa-clock-rotate-left", "/payroll/arrears", "ARREARS_MANAGE"),
                new Shortcut("Salary change", "Month-on-month change statement", "fa-solid fa-arrow-trend-up", "/payroll/salary-change", "STATEMENT_VIEW"),
                new Shortcut("Assign components", "Extra pay or deductions for one employee", "fa-solid fa-user-plus", "/payroll/masters/employee-components/assign", "SALARY_ASSIGN"),
                new Shortcut("Leave balances", "Opening and adjusted leave", "fa-solid fa-calendar-check", "/payroll/masters/leave-balances", "LEAVE_BALANCE_MANAGE"),
                new Shortcut("Roles & permissions", "Who can do what in payroll", "fa-solid fa-user-shield", "/payroll/permissions", "PERMISSION_MANAGE")));

        List<ArrearsEntry> pending = arrearsRepository.findAllActive().stream()
                .filter(a -> ArrearsEntry.PENDING.equals(a.getStatus())).toList();
        model.addAttribute("pendingArrears", pending.size());
        model.addAttribute("pendingArrearsAmount", compact(pending.stream().map(ArrearsEntry::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add)));
        model.addAttribute("awaitingVerify", live.stream().filter(r -> r.getStatus() == RunStatus.DRAFT).count());
        model.addAttribute("awaitingApproval", live.stream().filter(r -> r.getStatus() == RunStatus.VERIFIED).count());
        model.addAttribute("awaitingLock", live.stream().filter(r -> r.getStatus() == RunStatus.APPROVED).count());
        model.addAttribute("recent", all.stream().limit(6).toList());
        model.addAttribute("canCreate", access.has(authentication, PayrollPermission.RUN_CREATE));
        model.addAttribute("payrollTab", "dashboard");
        return "payroll/dashboard";
    }

    /** Who is behind the "Employees paid" figure: every active employee of the month's live bills, with the bill and amounts. */
    @GetMapping("/dashboard/employees")
    public String paidEmployees(@RequestParam(name = "year", required = false) Integer year,
            @RequestParam(name = "month", required = false) Integer month, Authentication authentication, Model model) {
        if (!access.hasAny(authentication, PayrollPermission.PAYSLIP_VIEW_ALL, PayrollPermission.RUN_CREATE,
                PayrollPermission.RUN_VERIFY, PayrollPermission.RUN_APPROVE, PayrollPermission.RUN_LOCK)) {
            throw new AccessDeniedException("No payroll permission");
        }
        List<PayrollRun> live = runRepository.findAllByOrderByYearDescMonthDescIdDesc().stream()
                .filter(r -> r.getStatus() != RunStatus.CANCELLED).toList();
        PayrollRun first = live.isEmpty() ? null : live.get(0);
        int y = year != null ? year : (first == null ? 0 : first.getYear());
        int m = month != null ? month : (first == null ? 0 : first.getMonth());
        List<PaidRow> rows = new ArrayList<>();
        Set<Long> activeIds = activeEmployeeIds();
        for (PayrollRun run : live) {
            if (run.getYear() != y || run.getMonth() != m) {
                continue;
            }
            for (com.maharecruitment.gov.in.payroll.entity.PayrollRunEmployee line : runEmployeeRepository.findByRunId(run.getId())) {
                if (!activeIds.contains(line.getEmployeeId())) {
                    continue;
                }
                rows.add(new PaidRow(line.getEmployeeName(), line.getEmployeeCode(), line.getDesignation(),
                        run.getBillNumber() != null ? run.getBillNumber() : "#" + run.getId(), run.getStatus().name(),
                        line.getLineStatus(), line.getPaidDays() == null ? "" : line.getPaidDays().stripTrailingZeros().toPlainString(),
                        line.getLopDays() == null ? "" : line.getLopDays().stripTrailingZeros().toPlainString(),
                        line.getGrossEarned(), line.getNetPayable()));
            }
        }
        rows.sort(Comparator.comparing(r -> r.name() == null ? "" : r.name().toLowerCase(Locale.ENGLISH)));
        model.addAttribute("rows", rows);
        model.addAttribute("monthLabel", first == null ? "" : label(new Period(y, m)));
        model.addAttribute("totalGross", rows.stream().map(PaidRow::gross).filter(v -> v != null).reduce(BigDecimal.ZERO, BigDecimal::add));
        model.addAttribute("totalNet", rows.stream().map(PaidRow::net).filter(v -> v != null).reduce(BigDecimal.ZERO, BigDecimal::add));
        model.addAttribute("payrollTab", "dashboard");
        return "payroll/dashboard-employees";
    }

    /** Only employees whose status is ACTIVE count as paid on the dashboard. */
    private Set<Long> activeEmployeeIds() {
        return employeeRepository.findActiveMahait().stream()
                .map(com.maharecruitment.gov.in.recruitment.entity.EmployeeEntity::getEmployeeId)
                .collect(Collectors.toSet());
    }

    private List<Bar> bars(List<Period> periods, Map<Period, List<PayrollRun>> byMonth) {
        List<Period> shown = periods.stream().limit(TREND_MONTHS)
                .sorted(Comparator.comparingInt(Period::year).thenComparingInt(Period::month)).toList();
        BigDecimal max = shown.stream().map(p -> sum(byMonth.get(p), false)).max(BigDecimal::compareTo)
                .orElse(BigDecimal.ONE);
        if (max.signum() <= 0) {
            max = BigDecimal.ONE;
        }
        int slot = CHART_WIDTH / TREND_MONTHS;
        int width = slot - 30;
        List<Bar> bars = new ArrayList<>();
        for (int i = 0; i < shown.size(); i++) {
            Period p = shown.get(i);
            BigDecimal net = sum(byMonth.get(p), false);
            int height = Math.max(4, net.multiply(BigDecimal.valueOf(CHART_BASE - CHART_TOP))
                    .divide(max, 0, RoundingMode.HALF_UP).intValue());
            bars.add(new Bar(Month.of(p.month()).getDisplayName(TextStyle.SHORT, Locale.ENGLISH) + " " + (p.year() % 100),
                    compact(net), i * slot + 15, CHART_BASE - height, width, height, p.equals(periods.get(0))));
        }
        return bars;
    }

    private static BigDecimal sum(List<PayrollRun> runs, boolean gross) {
        return runs.stream().map(r -> gross ? r.getTotalGross() : r.getTotalNet())
                .map(v -> v == null ? BigDecimal.ZERO : v).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private static String label(Period p) {
        return Month.of(p.month()).getDisplayName(TextStyle.FULL, Locale.ENGLISH) + " " + p.year();
    }

    /** Indian-style short amounts: 12.50 Cr, 3.40 L, 85,000. */
    static String compact(BigDecimal value) {
        BigDecimal v = value == null ? BigDecimal.ZERO : value;
        BigDecimal abs = v.abs();
        if (abs.compareTo(BigDecimal.valueOf(10_000_000)) >= 0) {
            return "₹" + v.divide(BigDecimal.valueOf(10_000_000), 2, RoundingMode.HALF_UP) + " Cr";
        }
        if (abs.compareTo(BigDecimal.valueOf(100_000)) >= 0) {
            return "₹" + v.divide(BigDecimal.valueOf(100_000), 2, RoundingMode.HALF_UP) + " L";
        }
        return "₹" + String.format(Locale.ENGLISH, "%,d", v.setScale(0, RoundingMode.HALF_UP).longValue());
    }
}
