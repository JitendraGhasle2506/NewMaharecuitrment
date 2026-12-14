package com.maharecruitment.gov.in.payroll.web;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.Month;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.maharecruitment.gov.in.auth.repository.UserRepository;
import com.maharecruitment.gov.in.payroll.entity.ComponentType;
import com.maharecruitment.gov.in.payroll.entity.BillType;
import com.maharecruitment.gov.in.payroll.entity.PayrollRun;
import com.maharecruitment.gov.in.payroll.entity.PayrollRunComponent;
import com.maharecruitment.gov.in.payroll.entity.PayrollRunEmployee;
import com.maharecruitment.gov.in.payroll.entity.RunStatus;
import com.maharecruitment.gov.in.payroll.repository.PayrollRunEmployeeRepository;
import com.maharecruitment.gov.in.payroll.repository.PayrollRunRepository;
import com.maharecruitment.gov.in.payroll.service.BillGroupService;
import com.maharecruitment.gov.in.payroll.service.PayrollAccessService;
import com.maharecruitment.gov.in.payroll.service.PayrollPermission;
import com.maharecruitment.gov.in.payroll.service.PayrollRunService;
import com.maharecruitment.gov.in.payroll.service.SalaryChangeService;
import com.maharecruitment.gov.in.recruitment.entity.EmployeeEntity;
import com.maharecruitment.gov.in.recruitment.repository.EmployeeRepository;

@Controller
@RequestMapping("/payroll")
public class PayrollRunController {

    private static final Logger log = LoggerFactory.getLogger(PayrollRunController.class);

    private final PayrollAccessService access;
    private final PayrollRunService runService;
    private final PayrollRunRepository runRepository;
    private final PayrollRunEmployeeRepository runEmployeeRepository;
    private final UserRepository userRepository;
    private final EmployeeRepository employeeRepository;
    private final BillGroupService billGroupService;
    private final SalaryChangeService salaryChangeService;

    public PayrollRunController(PayrollAccessService access, PayrollRunService runService,
            PayrollRunRepository runRepository, PayrollRunEmployeeRepository runEmployeeRepository,
            UserRepository userRepository, EmployeeRepository employeeRepository, BillGroupService billGroupService,
            SalaryChangeService salaryChangeService) {
        this.access = access;
        this.runService = runService;
        this.runRepository = runRepository;
        this.runEmployeeRepository = runEmployeeRepository;
        this.userRepository = userRepository;
        this.employeeRepository = employeeRepository;
        this.billGroupService = billGroupService;
        this.salaryChangeService = salaryChangeService;
    }

    /** What the Salary change column shows for one bill: how many employees changed against the previous month. */
    public record SalaryChangeCell(String text, String css, boolean link) {
    }

    /**
     * Compares each regular bill's month with the month before it, the same statement as the Salary change screen.
     * Computed once per month; arrears, supplementary and cancelled bills are not compared.
     */
    private Map<Long, SalaryChangeCell> salaryChangeColumn(List<PayrollRun> runs) {
        Map<String, SalaryChangeCell> perMonth = new java.util.HashMap<>();
        Map<Long, SalaryChangeCell> cells = new java.util.HashMap<>();
        for (PayrollRun run : runs) {
            if (run.getStatus() == RunStatus.CANCELLED || run.getBillType() != BillType.REGULAR) {
                continue;
            }
            String key = run.getYear() + "-" + run.getMonth();
            SalaryChangeCell cell = perMonth.computeIfAbsent(key, k -> {
                try {
                    SalaryChangeService.Statement st = salaryChangeService.compare(run.getYear(), run.getMonth(), true);
                    if (!st.previousAvailable()) {
                        return new SalaryChangeCell("No previous month", "text-muted", false);
                    }
                    if (!st.currentAvailable()) {
                        return new SalaryChangeCell("-", "text-muted", false);
                    }
                    return st.changedCount() == 0 ? new SalaryChangeCell("No change", "text-success", true)
                            : new SalaryChangeCell(st.changedCount() + " changed", "text-danger fw-bold", true);
                } catch (RuntimeException ex) {
                    log.warn("Salary change could not be compared for {}: {}", k, ex.getMessage());
                    return new SalaryChangeCell("-", "text-muted", false);
                }
            });
            cells.put(run.getId(), cell);
        }
        return cells;
    }

    // ---------------------------------------------------------------- runs list

    @GetMapping("/runs")
    public String runs(Authentication authentication, Model model) {
        boolean viewAll = access.hasAny(authentication, PayrollPermission.PAYSLIP_VIEW_ALL, PayrollPermission.RUN_CREATE,
                PayrollPermission.RUN_VERIFY, PayrollPermission.RUN_APPROVE, PayrollPermission.RUN_LOCK);
        if (!viewAll) {
            if (access.has(authentication, PayrollPermission.PAYSLIP_VIEW_SELF)) {
                return "redirect:/payroll/my-payslips";
            }
            throw new AccessDeniedException("No payroll permission");
        }
        LocalDate previous = LocalDate.now().minusMonths(1);
        List<PayrollRun> allRuns = runRepository.findAllByOrderByYearDescMonthDescIdDesc();
        model.addAttribute("runs", allRuns);
        model.addAttribute("salaryChanges", access.has(authentication, PayrollPermission.STATEMENT_VIEW)
                ? salaryChangeColumn(allRuns) : java.util.Map.of());
        // Regular bills first so the form defaults to the regular bill; then supplementary, then arrears (name order kept)
        model.addAttribute("billGroups", billGroupService.activeGroups().stream()
                .sorted(java.util.Comparator.comparing(g -> g.getBillType() == com.maharecruitment.gov.in.payroll.entity.BillType.REGULAR ? 0
                        : g.getBillType() == com.maharecruitment.gov.in.payroll.entity.BillType.ARREARS ? 2 : 1))
                .toList());
        model.addAttribute("groupCounts", billGroupService.currentMemberCounts());
        model.addAttribute("canDelete", access.has(authentication, PayrollPermission.BILL_DELETE));
        model.addAttribute("canCancel", access.has(authentication, PayrollPermission.BILL_CANCEL));
        model.addAttribute("canStatement", access.has(authentication, PayrollPermission.STATEMENT_VIEW));
        // the deleted/cancelled history lives on the Audit log page; the flag only decides whether the link shows
        if (access.hasAny(authentication, PayrollPermission.BILL_DELETE, PayrollPermission.BILL_CANCEL)) {
            model.addAttribute("deletions", java.util.List.of());
        }
        model.addAttribute("defaultMonth", previous.getMonthValue());
        model.addAttribute("defaultYear", previous.getYear());
        model.addAttribute("months", monthNames());
        model.addAttribute("canCreate", access.has(authentication, PayrollPermission.RUN_CREATE));
        model.addAttribute("payrollTab", "runs");
        return "payroll/runs";
    }

    @GetMapping("/audit-log")
    public String auditLog(Authentication authentication, Model model) {
        if (!access.hasAny(authentication, PayrollPermission.BILL_DELETE, PayrollPermission.BILL_CANCEL)) {
            throw new AccessDeniedException("No payroll permission");
        }
        model.addAttribute("deletions", runService.deletionHistory());
        model.addAttribute("payrollTab", "audit-log");
        return "payroll/audit-log";
    }

    @PostMapping("/runs/generate")
    public String generate(@RequestParam("month") int month, @RequestParam("year") int year,
            @RequestParam(name = "billGroupId", required = false) Long billGroupId,
            @RequestParam(name = "regenerate", defaultValue = "false") boolean regenerate,
            Authentication authentication, RedirectAttributes redirectAttributes) {
        access.require(authentication, PayrollPermission.RUN_CREATE);
        try {
            PayrollRun run = runService.generate(year, month, billGroupId, authentication.getName(), regenerate);
            redirectAttributes.addFlashAttribute("successMessage", run.getBillType().label() + " bill "
                    + run.getBillNumber() + " generated for "
                    + monthLabel(month, year) + ": " + run.getEmployeeCount() + " employee(s), " + run.getErrorCount()
                    + " error(s).");
            return "redirect:/payroll/runs/" + run.getId();
        } catch (IllegalArgumentException | IllegalStateException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        } catch (RuntimeException ex) {
            log.error("Payroll generation failed for {}/{}", month, year, ex);
            redirectAttributes.addFlashAttribute("errorMessage", "Payroll generation failed: " + ex.getMessage());
        }
        return "redirect:/payroll/runs";
    }

    // ---------------------------------------------------------------- run detail

    @GetMapping("/runs/{runId}")
    public String detail(@PathVariable("runId") Long runId, Authentication authentication, Model model) {
        access.require(authentication, PayrollPermission.PAYSLIP_VIEW_ALL);
        PayrollRun run = runRepository.findById(runId).orElseThrow(() -> new IllegalArgumentException("Run not found"));
        List<PayrollRunEmployee> lines = runEmployeeRepository.findDetailedByRunId(runId);

        // dynamic columns: every visible earning / deduction component that appears in this run
        Map<String, String> earningColumns = new LinkedHashMap<>();
        Map<String, String> deductionColumns = new LinkedHashMap<>();
        Map<String, String> employerColumns = new LinkedHashMap<>();
        for (PayrollRunEmployee line : lines) {
            for (PayrollRunComponent component : line.getComponents()) {
                if (component.getType() == ComponentType.EARNING) {
                    earningColumns.putIfAbsent(component.getCode(), component.getName());
                } else if (component.getType() == ComponentType.DEDUCTION) {
                    deductionColumns.putIfAbsent(component.getCode(), component.getName());
                } else if (component.getType() == ComponentType.EMPLOYER_CONTRIBUTION) {
                    employerColumns.putIfAbsent(component.getCode(), component.getName());
                }
            }
        }
        Map<Long, Map<String, BigDecimal>> amounts = new LinkedHashMap<>();
        for (PayrollRunEmployee line : lines) {
            Map<String, BigDecimal> byCode = new LinkedHashMap<>();
            line.getComponents().forEach(c -> byCode.put(c.getCode(), c.getEarnedAmount()));
            amounts.put(line.getId(), byCode);
        }
        model.addAttribute("run", run);
        model.addAttribute("runLabel", monthLabel(run.getMonth(), run.getYear()));
        model.addAttribute("stale", runService.isStale(run));
        model.addAttribute("problems", summariseProblems(lines));
        model.addAttribute("lines", lines);
        model.addAttribute("amounts", amounts);
        model.addAttribute("earningColumns", earningColumns);
        model.addAttribute("deductionColumns", deductionColumns);
        model.addAttribute("employerColumns", employerColumns);
        model.addAttribute("canCreate", access.has(authentication, PayrollPermission.RUN_CREATE));
        model.addAttribute("canVerify", access.has(authentication, PayrollPermission.RUN_VERIFY));
        model.addAttribute("canApprove", access.has(authentication, PayrollPermission.RUN_APPROVE));
        model.addAttribute("canLock", access.has(authentication, PayrollPermission.RUN_LOCK));
        model.addAttribute("canReopen", access.has(authentication, PayrollPermission.RUN_REOPEN));
        model.addAttribute("canExport", access.has(authentication, PayrollPermission.REPORT_EXPORT));
        model.addAttribute("canDelete", access.has(authentication, PayrollPermission.BILL_DELETE)
                && (run.getStatus() == RunStatus.DRAFT || run.getStatus() == RunStatus.VERIFIED
                        || run.getStatus() == RunStatus.CANCELLED));
        model.addAttribute("canCancel", access.has(authentication, PayrollPermission.BILL_CANCEL)
                && (run.getStatus() == RunStatus.APPROVED || run.getStatus() == RunStatus.LOCKED));
        model.addAttribute("canStatement", access.has(authentication, PayrollPermission.STATEMENT_VIEW));
        model.addAttribute("payrollTab", "runs");
        return "payroll/run-detail";
    }

    // ---------------------------------------------------------------- delete / cancel

    /** Why a bill is withdrawn; HR picks one (or writes another) and the choice is kept in the history. */
    static final List<String> REASONS = List.of("Incorrect salary calculation", "Amount mismatch",
            "Incorrect employee selection", "Incorrect salary component mapping", "Duplicate bill generated");

    @GetMapping("/runs/{runId}/withdraw")
    public String withdrawForm(@PathVariable("runId") Long runId, Authentication authentication, Model model) {
        PayrollRunService.BillSummary summary = runService.summary(runId);
        if (summary.canDelete()) {
            access.require(authentication, PayrollPermission.BILL_DELETE);
        } else if (summary.canCancel()) {
            access.require(authentication, PayrollPermission.BILL_CANCEL);
        }
        model.addAttribute("summary", summary);
        model.addAttribute("runLabel", monthLabel(summary.month(), summary.year()));
        model.addAttribute("reasons", REASONS);
        model.addAttribute("payrollTab", "runs");
        return "payroll/run-withdraw";
    }

    @PostMapping("/runs/{runId}/withdraw")
    public String withdraw(@PathVariable("runId") Long runId, @RequestParam("reasonChoice") String reasonChoice,
            @RequestParam(name = "reasonText", required = false) String reasonText, Authentication authentication,
            RedirectAttributes redirectAttributes) {
        String text = reasonText == null ? "" : reasonText.trim();
        String choice = "Other".equals(reasonChoice) ? "" : reasonChoice.trim();
        String reason = choice.isEmpty() ? text : (text.isEmpty() ? choice : choice + ": " + text);
        try {
            PayrollRunService.BillSummary summary = runService.summary(runId);
            if (summary.canDelete()) {
                access.require(authentication, PayrollPermission.BILL_DELETE);
                runService.delete(runId, reason, authentication.getName());
                redirectAttributes.addFlashAttribute("successMessage", "Bill " + summary.billNumber()
                        + " deleted. Correct the data and generate it again.");
                return "redirect:/payroll/runs";
            }
            access.require(authentication, PayrollPermission.BILL_CANCEL);
            runService.cancel(runId, reason, authentication.getName());
            redirectAttributes.addFlashAttribute("successMessage", "Bill " + summary.billNumber()
                    + " cancelled. Generate a new bill after correcting the data.");
            return "redirect:/payroll/runs";
        } catch (IllegalArgumentException | IllegalStateException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
            return "redirect:/payroll/runs/" + runId + "/withdraw";
        }
    }

    @PostMapping("/runs/{runId}/{action}")
    public String step(@PathVariable("runId") Long runId, @PathVariable("action") String action,
            @RequestParam(name = "remarks", required = false) String remarks, Authentication authentication,
            RedirectAttributes redirectAttributes) {
        String actor = authentication.getName();
        try {
            switch (action) {
                case "verify":
                    access.require(authentication, PayrollPermission.RUN_VERIFY);
                    runService.verify(runId, actor);
                    break;
                case "approve":
                    access.require(authentication, PayrollPermission.RUN_APPROVE);
                    runService.approve(runId, actor);
                    break;
                case "lock":
                    access.require(authentication, PayrollPermission.RUN_LOCK);
                    runService.lock(runId, actor);
                    break;
                case "reopen":
                    access.require(authentication, PayrollPermission.RUN_REOPEN);
                    runService.reopen(runId, actor, remarks);
                    break;
                default:
                    throw new IllegalArgumentException("Unknown step " + action);
            }
            redirectAttributes.addFlashAttribute("successMessage", "Run " + action + " done.");
        } catch (IllegalArgumentException | IllegalStateException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/payroll/runs/" + runId;
    }

    @GetMapping("/runs/{runId}/register.csv")
    public ResponseEntity<byte[]> register(@PathVariable("runId") Long runId, Authentication authentication) {
        access.require(authentication, PayrollPermission.REPORT_EXPORT);
        PayrollRun run = runRepository.findById(runId).orElseThrow(() -> new IllegalArgumentException("Run not found"));
        List<PayrollRunEmployee> lines = runEmployeeRepository.findDetailedByRunId(runId);
        Map<String, String> columns = new LinkedHashMap<>();
        for (PayrollRunEmployee line : lines) {
            for (PayrollRunComponent component : line.getComponents()) {
                if (component.getType() != ComponentType.EMPLOYER_CONTRIBUTION) {
                    columns.putIfAbsent(component.getCode(), component.getName());
                }
            }
        }
        StringBuilder csv = new StringBuilder("﻿");
        List<String> header = new ArrayList<>(List.of("Employee code", "Employee name", "Designation", "Structure",
                "Days in month", "Present", "Week off", "Holiday", "Tour", "Comp off", "Leave adjusted", "Absent",
                "LOP days", "Paid days"));
        header.addAll(columns.values());
        header.addAll(List.of("Gross earned", "Total deduction", "Net payable", "Status", "Remarks"));
        csv.append(csvLine(header));
        for (PayrollRunEmployee line : lines) {
            Map<String, BigDecimal> byCode = new LinkedHashMap<>();
            line.getComponents().forEach(c -> byCode.put(c.getCode(), c.getEarnedAmount()));
            List<String> cells = new ArrayList<>(List.of(nz(line.getEmployeeCode()), nz(line.getEmployeeName()),
                    nz(line.getDesignation()), nz(line.getStructureName()), String.valueOf(line.getDaysInMonth()),
                    String.valueOf(line.getPresentDays()), String.valueOf(line.getWeekOffDays()),
                    String.valueOf(line.getHolidayDays()), String.valueOf(line.getTourDays()),
                    String.valueOf(line.getCompOffDays()), line.getLeaveAdjustedDays().toPlainString(),
                    String.valueOf(line.getAbsentDays()), line.getLopDays().toPlainString(),
                    line.getPaidDays().toPlainString()));
            for (String code : columns.keySet()) {
                cells.add(byCode.containsKey(code) ? byCode.get(code).toPlainString() : "");
            }
            cells.add(line.getGrossEarned().toPlainString());
            cells.add(line.getTotalDeduction().toPlainString());
            cells.add(line.getNetPayable().toPlainString());
            cells.add(line.getLineStatus());
            cells.add(nz(line.getMessage()));
            csv.append(csvLine(cells));
        }
        String fileName = "payroll-register-" + run.getYear() + "-" + String.format("%02d", run.getMonth()) + ".csv";
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + fileName + "\"")
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .body(csv.toString().getBytes(StandardCharsets.UTF_8));
    }

    // ---------------------------------------------------------------- payslip

    @GetMapping("/runs/{runId}/employees/{lineId}/payslip")
    public String payslip(@PathVariable("runId") Long runId, @PathVariable("lineId") Long lineId,
            Authentication authentication, Model model) {
        access.require(authentication, PayrollPermission.PAYSLIP_VIEW_ALL);
        return renderPayslip(runId, lineId, model);
    }

    @GetMapping("/my-payslips")
    public String myPayslips(Authentication authentication, Model model) {
        access.require(authentication, PayrollPermission.PAYSLIP_VIEW_SELF);
        Optional<EmployeeEntity> employee = currentEmployee(authentication);
        model.addAttribute("payslips", employee.map(e -> runEmployeeRepository
                .findForEmployeeWithRunStatus(e.getEmployeeId(), RunStatus.LOCKED)).orElse(List.of()));
        model.addAttribute("employeeFound", employee.isPresent());
        model.addAttribute("payrollTab", "my");
        return "payroll/my-payslips";
    }

    @GetMapping("/my-payslips/{lineId}")
    public String myPayslip(@PathVariable("lineId") Long lineId, Authentication authentication, Model model) {
        access.require(authentication, PayrollPermission.PAYSLIP_VIEW_SELF);
        EmployeeEntity employee = currentEmployee(authentication)
                .orElseThrow(() -> new AccessDeniedException("No employee profile for this user"));
        PayrollRunEmployee line = runEmployeeRepository.findDetailedById(lineId)
                .orElseThrow(() -> new IllegalArgumentException("Payslip not found"));
        if (!line.getEmployeeId().equals(employee.getEmployeeId()) || line.getRun().getStatus() != RunStatus.LOCKED) {
            throw new AccessDeniedException("This payslip is not available to you");
        }
        return renderPayslip(line.getRun().getId(), lineId, model);
    }

    private String renderPayslip(Long runId, Long lineId, Model model) {
        PayrollRunEmployee line = runEmployeeRepository.findDetailedById(lineId)
                .filter(l -> l.getRun().getId().equals(runId))
                .orElseThrow(() -> new IllegalArgumentException("Payslip not found"));
        List<PayrollRunComponent> earnings = new ArrayList<>();
        List<PayrollRunComponent> deductions = new ArrayList<>();
        for (PayrollRunComponent component : line.getComponents()) {
            if (!component.isShowOnPayslip()) {
                continue;
            }
            if (component.getType() == ComponentType.EARNING) {
                earnings.add(component);
            } else if (component.getType() == ComponentType.DEDUCTION) {
                deductions.add(component);
            }
        }
        model.addAttribute("employee", employeeRepository.findById(line.getEmployeeId()).orElse(null));
        // employer PF is printed in the footer box, whether or not the component is shown among the earnings
        model.addAttribute("employerPf", line.getComponents().stream()
                .filter(c -> "PF_ER".equalsIgnoreCase(c.getCode())).map(PayrollRunComponent::getEarnedAmount)
                .findFirst().orElse(null));
        model.addAttribute("monthName", java.time.Month.of(line.getRun().getMonth())
                .getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.ENGLISH));
        model.addAttribute("line", line);
        model.addAttribute("run", line.getRun());
        model.addAttribute("runLabel", monthLabel(line.getRun().getMonth(), line.getRun().getYear()));
        model.addAttribute("earnings", earnings);
        model.addAttribute("deductions", deductions);
        model.addAttribute("draft", line.getRun().getStatus() != RunStatus.LOCKED);
        model.addAttribute("payrollTab", "runs");
        return "payroll/payslip";
    }

    private Optional<EmployeeEntity> currentEmployee(Authentication authentication) {
        return userRepository.findByEmailIgnoreCase(authentication.getName())
                .flatMap(user -> employeeRepository.findByUser_Id(user.getId()))
                .filter(e -> "MAHAIT".equalsIgnoreCase(e.getRecruitmentType() == null ? "" : e.getRecruitmentType().trim()));
    }

    // ---------------------------------------------------------------- helpers

    /** One cause of error lines, how many employees it affects, how to fix it and which employees (with their dates). */
    public record ProblemCount(String reason, long employees, String fix, List<String> details) {
        public ProblemCount(String reason, long employees) {
            this(reason, employees, null, List.of());
        }
    }

    /**
     * Groups the messages of ERROR lines by cause (numbers and dates removed) so 48 errors read as a few reasons.
     * A message may carry " Details: ..." (this employee's dates) and " Fix: ..." (what to do); those are kept apart
     * so the reason stays the same for every employee while the details are listed per employee.
     */
    static List<ProblemCount> summariseProblems(List<PayrollRunEmployee> lines) {
        Map<String, Long> counts = new LinkedHashMap<>();
        Map<String, String> fixes = new LinkedHashMap<>();
        Map<String, List<String>> details = new LinkedHashMap<>();
        for (PayrollRunEmployee line : lines) {
            if (!"ERROR".equals(line.getLineStatus())) {
                continue;
            }
            String message = line.getMessage() == null || line.getMessage().isBlank() ? "Unknown error" : line.getMessage();
            java.util.Set<String> reasons = new java.util.LinkedHashSet<>();
            for (String part : message.split(";\\s*")) {
                String text = part;
                String fix = null;
                String detail = null;
                int fixAt = text.indexOf(" Fix: ");
                if (fixAt >= 0) {
                    fix = text.substring(fixAt + 6).trim();
                    text = text.substring(0, fixAt);
                }
                int detailAt = text.indexOf(" Details: ");
                if (detailAt >= 0) {
                    detail = text.substring(detailAt + 10).trim();
                    text = text.substring(0, detailAt);
                }
                String reason = text.replaceAll("\\d{4}-\\d{2}-\\d{2}|\\d+/\\d{4}|\\d+(\\.\\d+)?", "#").trim();
                reasons.add(reason);
                if (fix != null) {
                    fixes.putIfAbsent(reason, fix);
                }
                if (detail != null) {
                    String who = (line.getEmployeeCode() == null ? "" : line.getEmployeeCode() + " - ")
                            + (line.getEmployeeName() == null ? "" : line.getEmployeeName());
                    details.computeIfAbsent(reason, k -> new ArrayList<>()).add(who + ": " + detail);
                }
            }
            for (String reason : reasons) {
                counts.merge(reason, 1L, Long::sum);
            }
        }
        return counts.entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue().reversed())
                .map(e -> new ProblemCount(e.getKey(), e.getValue(), fixes.get(e.getKey()),
                        details.getOrDefault(e.getKey(), List.of())))
                .toList();
    }

    private static List<String[]> monthNames() {
        List<String[]> months = new ArrayList<>();
        for (int m = 1; m <= 12; m++) {
            months.add(new String[] { String.valueOf(m), Month.of(m).getDisplayName(TextStyle.FULL, Locale.ENGLISH) });
        }
        return months;
    }

    private static String monthLabel(int month, int year) {
        return Month.of(month).getDisplayName(TextStyle.FULL, Locale.ENGLISH) + " " + year;
    }

    private static String nz(String value) {
        return value == null ? "" : value;
    }

    private static String csvLine(List<String> cells) {
        StringBuilder line = new StringBuilder();
        for (int i = 0; i < cells.size(); i++) {
            if (i > 0) {
                line.append(',');
            }
            String cell = cells.get(i) == null ? "" : cells.get(i);
            // neutralise spreadsheet formulas in text coming from data
            if (!cell.isEmpty() && "=+-@".indexOf(cell.charAt(0)) >= 0 && !cell.matches("-?\\d+(\\.\\d+)?")) {
                cell = "'" + cell;
            }
            line.append('"').append(cell.replace("\"", "\"\"")).append('"');
        }
        return line.append("\r\n").toString();
    }
}
