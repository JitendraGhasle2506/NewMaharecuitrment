package com.maharecruitment.gov.in.payroll.web;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.time.Month;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import com.maharecruitment.gov.in.payroll.entity.EmployeeBankAccount;
import com.maharecruitment.gov.in.payroll.entity.PayrollRun;
import com.maharecruitment.gov.in.payroll.entity.PayrollRunEmployee;
import com.maharecruitment.gov.in.payroll.entity.RunStatus;
import com.maharecruitment.gov.in.payroll.repository.EmployeeBankAccountRepository;
import com.maharecruitment.gov.in.payroll.repository.PayrollRunEmployeeRepository;
import com.maharecruitment.gov.in.payroll.repository.PayrollRunRepository;
import com.maharecruitment.gov.in.payroll.service.PayrollAccessService;
import com.maharecruitment.gov.in.payroll.service.PayrollPermission;

/**
 * Bank advice: what to pay into which account for a month. Only bills that are LOCKED count, so nothing that can
 * still change is ever sent to the bank. Employees without a bank account are listed, not silently dropped.
 */
@Controller
@RequestMapping("/payroll/bank-advice")
public class BankAdviceController {

    private final PayrollAccessService access;
    private final PayrollRunRepository runRepository;
    private final PayrollRunEmployeeRepository lineRepository;
    private final EmployeeBankAccountRepository accountRepository;

    public BankAdviceController(PayrollAccessService access, PayrollRunRepository runRepository,
            PayrollRunEmployeeRepository lineRepository, EmployeeBankAccountRepository accountRepository) {
        this.access = access;
        this.runRepository = runRepository;
        this.lineRepository = lineRepository;
        this.accountRepository = accountRepository;
    }

    public record AdviceRow(String name, String code, String account, String ifsc, String bank, BigDecimal net) {
    }

    public record BillOption(Long id, String label) {
    }

    private record Advice(int year, int month, List<AdviceRow> rows, List<String> missing, int bills,
            List<BillOption> billOptions, Long runId) {
    }

    private void check(Authentication authentication) {
        access.require(authentication, PayrollPermission.STATEMENT_VIEW);
    }

    private Advice build(Integer year, Integer month, Long runId) {
        List<PayrollRun> locked = runRepository.findAllByOrderByYearDescMonthDescIdDesc().stream()
                .filter(r -> r.getStatus() == RunStatus.LOCKED).toList();
        int y = year != null ? year : (locked.isEmpty() ? 0 : locked.get(0).getYear());
        int m = month != null ? month : (locked.isEmpty() ? 0 : locked.get(0).getMonth());
        List<PayrollRun> monthRuns = locked.stream().filter(r -> r.getYear() == y && r.getMonth() == m).toList();
        List<BillOption> billOptions = monthRuns.stream().map(r -> new BillOption(r.getId(), billLabel(r))).toList();
        // a single bill when one is chosen, otherwise every locked bill of the month combined
        Long chosen = runId != null && monthRuns.stream().anyMatch(r -> r.getId().equals(runId)) ? runId : null;
        List<PayrollRun> runs = chosen == null ? monthRuns
                : monthRuns.stream().filter(r -> r.getId().equals(chosen)).toList();

        // one payment per employee: every locked bill of the month adds to the same net amount
        Map<Long, PayrollRunEmployee> first = new LinkedHashMap<>();
        Map<Long, BigDecimal> net = new LinkedHashMap<>();
        for (PayrollRun run : runs) {
            for (PayrollRunEmployee line : lineRepository.findByRunId(run.getId())) {
                if ("ERROR".equals(line.getLineStatus()) || line.getNetPayable() == null) {
                    continue;
                }
                first.putIfAbsent(line.getEmployeeId(), line);
                net.merge(line.getEmployeeId(), line.getNetPayable(), BigDecimal::add);
            }
        }
        Map<Long, EmployeeBankAccount> accounts = accountRepository.findAll().stream().filter(EmployeeBankAccount::isActive)
                .collect(Collectors.toMap(EmployeeBankAccount::getEmployeeId, a -> a, (a, b) -> a));
        List<AdviceRow> rows = new ArrayList<>();
        List<String> missing = new ArrayList<>();
        for (Map.Entry<Long, BigDecimal> e : net.entrySet()) {
            PayrollRunEmployee line = first.get(e.getKey());
            BigDecimal amount = e.getValue().setScale(2, RoundingMode.HALF_UP);
            if (amount.signum() <= 0) {
                continue;
            }
            EmployeeBankAccount account = accounts.get(e.getKey());
            if (account == null || !account.getBranch().isActive()) {
                missing.add(line.getEmployeeName() + " (" + line.getEmployeeCode() + ")");
                continue;
            }
            String holder = account.getAccountHolder() != null && !account.getAccountHolder().isBlank()
                    ? account.getAccountHolder() : line.getEmployeeName();
            rows.add(new AdviceRow(holder, line.getEmployeeCode(), account.getAccountNumber(),
                    account.getBranch().getIfsc(), account.getBranch().getBank().getName(), amount));
        }
        rows.sort(Comparator.comparing(r -> r.name().toLowerCase(Locale.ENGLISH)));
        return new Advice(y, m, rows, missing, runs.size(), billOptions, chosen);
    }

    @GetMapping
    public String page(@RequestParam(name = "year", required = false) Integer year,
            @RequestParam(name = "month", required = false) Integer month,
            @RequestParam(name = "runId", required = false) Long runId, Authentication authentication, Model model) {
        check(authentication);
        Advice advice = build(year, month, runId);
        model.addAttribute("billOptions", advice.billOptions());
        model.addAttribute("runId", advice.runId());
        List<int[]> months = runRepository.findAllByOrderByYearDescMonthDescIdDesc().stream()
                .filter(r -> r.getStatus() == RunStatus.LOCKED).map(r -> new int[] { r.getYear(), r.getMonth() })
                .distinct().toList();
        model.addAttribute("months", months.stream().map(p -> new MonthOption(p[0], p[1],
                Month.of(p[1]).getDisplayName(TextStyle.FULL, Locale.ENGLISH) + " " + p[0])).toList());
        model.addAttribute("year", advice.year());
        model.addAttribute("month", advice.month());
        model.addAttribute("bills", advice.bills());
        model.addAttribute("rows", advice.rows());
        model.addAttribute("missing", advice.missing());
        model.addAttribute("total", advice.rows().stream().map(AdviceRow::net).reduce(BigDecimal.ZERO, BigDecimal::add));
        model.addAttribute("payrollTab", "bank-advice");
        return "payroll/bank-advice";
    }

    public record MonthOption(int year, int month, String label) {
    }

    @GetMapping("/download")
    public ResponseEntity<byte[]> download(@RequestParam("year") int year, @RequestParam("month") int month,
            @RequestParam(name = "runId", required = false) Long runId, Authentication authentication) {
        check(authentication);
        Advice advice = build(year, month, runId);
        StringBuilder csv = new StringBuilder("Sr No,Employee Name,Bank Account Number,IFSC Code,Net Salary\r\n");
        int srNo = 0;
        for (AdviceRow r : advice.rows()) {
            csv.append(++srNo).append(',').append(cell(r.name())).append(',').append(textCell(r.account())).append(',').append(cell(r.ifsc())).append(',')
                    .append(r.net().toPlainString()).append("\r\n");
        }
        // a BOM so Excel opens names correctly
        byte[] body = ("﻿" + csv).getBytes(StandardCharsets.UTF_8);
        String file = "bank-advice-" + year + "-" + String.format("%02d", month)
                + (advice.runId() != null ? "-bill" + advice.runId() : "") + ".csv";
        return ResponseEntity.ok().header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + file + "\"")
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8)).body(body);
    }

    /** Forces Excel to keep long numbers (bank accounts) as text instead of 8.35E+12. */
    private static String textCell(String value) {
        String v = value == null ? "" : value.trim();
        if (v.isEmpty()) {
            return "\"\"";
        }
        return "\"=\"\"" + v.replace("\"", "\"\"\"\"") + "\"\"\"";
    }

    private static String billLabel(PayrollRun r) {
        String type = r.getBillType() != null ? r.getBillType().label() : "Bill";
        String number = r.getBillNumber() != null && !r.getBillNumber().isBlank() ? r.getBillNumber() : "#" + r.getId();
        String group = r.getBillGroup() != null ? " - " + r.getBillGroup().getName() : "";
        return type + " " + number + group;
    }

    private static String cell(String value) {
        String v = value == null ? "" : value;
        return "\"" + v.replace("\"", "\"\"") + "\"";
    }
}
