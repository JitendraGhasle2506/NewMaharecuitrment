package com.maharecruitment.gov.in.payroll.web;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.Month;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.HorizontalAlignment;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import com.maharecruitment.gov.in.payroll.entity.LeaveBalance;
import com.maharecruitment.gov.in.payroll.entity.PayrollLeaveType;
import com.maharecruitment.gov.in.payroll.repository.LeaveBalanceRepository;
import com.maharecruitment.gov.in.payroll.repository.PayrollEmployeeRepository;
import com.maharecruitment.gov.in.payroll.repository.PayrollLeaveTypeRepository;
import com.maharecruitment.gov.in.payroll.service.PayrollAccessService;
import com.maharecruitment.gov.in.payroll.service.PayrollPermission;
import com.maharecruitment.gov.in.recruitment.entity.EmployeeEntity;

/**
 * Leave register of one month: a row per MAHAIT employee, and under Opening balance, Leave addition, Leave adjusted and
 * Closing balance one column per leave type. It reads the same ledger as the Leave balances screen (manual entries and
 * the rows payroll runs write); the columns follow the active leave types, so a new type appears by itself.
 */
@Controller
@RequestMapping("/payroll/leave-register")
public class LeaveRegisterController {

    private final PayrollAccessService access;
    private final LeaveBalanceRepository balanceRepository;
    private final PayrollLeaveTypeRepository leaveTypeRepository;
    private final PayrollEmployeeRepository employeeRepository;

    public LeaveRegisterController(PayrollAccessService access, LeaveBalanceRepository balanceRepository,
            PayrollLeaveTypeRepository leaveTypeRepository, PayrollEmployeeRepository employeeRepository) {
        this.access = access;
        this.balanceRepository = balanceRepository;
        this.leaveTypeRepository = leaveTypeRepository;
        this.employeeRepository = employeeRepository;
    }

    /** One employee; each list holds one value per leave type column, in column order ("-" where no row exists). */
    public record Row(String employee, List<String> opening, List<String> addition, List<String> adjusted,
            List<String> closing) {
    }

    private record Data(int month, int year, List<PayrollLeaveType> types, List<Row> rows) {
    }

    private Data load(Integer month, Integer year, Authentication authentication) {
        if (!access.hasAny(authentication, PayrollPermission.LEAVE_BALANCE_MANAGE, PayrollPermission.PAYSLIP_VIEW_ALL,
                PayrollPermission.RUN_CREATE)) {
            throw new AccessDeniedException("No payroll permission");
        }
        LocalDate previous = LocalDate.now().minusMonths(1);
        int m = month == null || month < 1 || month > 12 ? previous.getMonthValue() : month;
        int y = year == null || year < 2000 || year > 2100 ? previous.getYear() : year;

        List<PayrollLeaveType> types = leaveTypeRepository.findByActiveTrueOrderByPriorityAscIdAsc().stream()
                .filter(PayrollLeaveType::isDeductsBalance).toList();

        // later rows win, so a bill's figures replace an earlier manual entry for the same employee and type
        Map<Long, Map<String, LeaveBalance>> byEmployee = new HashMap<>();
        for (LeaveBalance b : balanceRepository.findByYearAndMonthAndActiveTrueOrderByIdAsc(y, m)) {
            byEmployee.computeIfAbsent(b.getEmployeeId(), k -> new HashMap<>()).put(b.getLeaveTypeCode(), b);
        }

        List<Row> rows = new ArrayList<>();
        Map<Row, java.time.LocalDateTime> lastChange = new java.util.IdentityHashMap<>();
        for (EmployeeEntity employee : employeeRepository.findAllMahait()) {
            Map<String, LeaveBalance> own = byEmployee.get(employee.getEmployeeId());
            if (own == null) {
                continue;
            }
            String code = employee.getEmployeeCode() == null || employee.getEmployeeCode().isBlank() ? "-"
                    : employee.getEmployeeCode();
            Row row = new Row(code + " - " + employee.getFullName(),
                    values(types, own, LeaveBalance::getOpening), values(types, own, LeaveBalance::getAddition),
                    values(types, own, LeaveBalance::getAdjusted), values(types, own, LeaveBalance::getClosing));
            rows.add(row);
            own.values().stream().map(LeaveBalance::getUpdatedDate).filter(java.util.Objects::nonNull)
                    .max(java.util.Comparator.naturalOrder()).ifPresent(d -> lastChange.put(row, d));
        }
        // most recently changed employees first (stable: the name order from the query is kept for ties)
        rows.sort(java.util.Comparator.comparing((Row r) -> lastChange.get(r),
                java.util.Comparator.nullsLast(java.util.Comparator.reverseOrder())));
        return new Data(m, y, types, rows);
    }

    @GetMapping
    public String register(@RequestParam(name = "month", required = false) Integer month,
            @RequestParam(name = "year", required = false) Integer year, Authentication authentication, Model model) {
        Data data = load(month, year, authentication);
        List<String[]> months = new ArrayList<>();
        for (int i = 1; i <= 12; i++) {
            months.add(new String[] { String.valueOf(i), Month.of(i).getDisplayName(TextStyle.FULL, Locale.ENGLISH) });
        }
        model.addAttribute("rows", data.rows());
        model.addAttribute("types", data.types());
        model.addAttribute("month", data.month());
        model.addAttribute("year", data.year());
        model.addAttribute("months", months);
        model.addAttribute("periodLabel", label(data));
        model.addAttribute("payrollTab", "leave-register");
        return "payroll/leave-register";
    }

    /** The same table as an .xlsx workbook, with the four coloured groups of the page. */
    @GetMapping("/export")
    public ResponseEntity<byte[]> export(@RequestParam(name = "month", required = false) Integer month,
            @RequestParam(name = "year", required = false) Integer year, Authentication authentication)
            throws IOException {
        Data data = load(month, year, authentication);
        int n = data.types().size();
        try (XSSFWorkbook workbook = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = workbook.createSheet("Leave register");
            String[] groups = { "Opening Balance", "Leave Addition", "Leave Adjusted", "Closing Balance" };
            IndexedColors[] head = { IndexedColors.BROWN, IndexedColors.DARK_RED, IndexedColors.SKY_BLUE, IndexedColors.GREEN };
            IndexedColors[] body = { IndexedColors.LIGHT_TURQUOISE, IndexedColors.SEA_GREEN, IndexedColors.GOLD,
                    IndexedColors.LIGHT_GREEN };
            var title = sheet.createRow(0).createCell(0);
            title.setCellValue("Leave register: " + label(data));
            title.setCellStyle(style(workbook, IndexedColors.WHITE, true, false));

            var groupRow = sheet.createRow(1);
            var typeRow = sheet.createRow(2);
            groupRow.createCell(0).setCellValue("Employee");
            groupRow.getCell(0).setCellStyle(style(workbook, IndexedColors.GREY_25_PERCENT, true, false));
            typeRow.createCell(0).setCellStyle(style(workbook, IndexedColors.GREY_25_PERCENT, true, false));
            sheet.addMergedRegion(new CellRangeAddress(1, 2, 0, 0));
            for (int g = 0; g < 4; g++) {
                CellStyle groupStyle = style(workbook, head[g], true, true);
                CellStyle bodyStyle = style(workbook, body[g], false, true);
                for (int t = 0; t < n; t++) {
                    int col = 1 + g * n + t;
                    var cell = groupRow.createCell(col);
                    cell.setCellStyle(groupStyle);
                    if (t == 0) {
                        cell.setCellValue(groups[g]);
                    }
                    var type = typeRow.createCell(col);
                    type.setCellValue(data.types().get(t).getCode());
                    type.setCellStyle(bodyStyle);
                }
                if (n > 1) {
                    sheet.addMergedRegion(new CellRangeAddress(1, 1, 1 + g * n, g * n + n));
                }
            }
            int r = 3;
            for (Row row : data.rows()) {
                var line = sheet.createRow(r++);
                line.createCell(0).setCellValue(row.employee());
                List<List<String>> blocks = List.of(row.opening(), row.addition(), row.adjusted(), row.closing());
                for (int g = 0; g < 4; g++) {
                    CellStyle bodyStyle = style(workbook, body[g], false, true);
                    for (int t = 0; t < n; t++) {
                        var cell = line.createCell(1 + g * n + t);
                        String value = blocks.get(g).get(t);
                        if ("-".equals(value)) {
                            cell.setCellValue("-");
                        } else {
                            cell.setCellValue(new BigDecimal(value).doubleValue());
                        }
                        cell.setCellStyle(bodyStyle);
                    }
                }
            }
            sheet.setColumnWidth(0, 9000);
            for (int c = 1; c <= 4 * n; c++) {
                sheet.setColumnWidth(c, 2600);
            }
            sheet.createFreezePane(1, 3);
            workbook.write(out);
            return ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                            .filename("leave-register-" + data.year() + "-" + String.format("%02d", data.month()) + ".xlsx")
                            .build().toString())
                    .contentType(MediaType.parseMediaType(
                            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                    .body(out.toByteArray());
        }
    }

    private static String label(Data data) {
        return Month.of(data.month()).getDisplayName(TextStyle.FULL, Locale.ENGLISH) + " " + data.year();
    }

    private static CellStyle style(XSSFWorkbook workbook, IndexedColors color, boolean bold, boolean centered) {
        CellStyle style = workbook.createCellStyle();
        style.setFillForegroundColor(color.getIndex());
        style.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        if (centered) {
            style.setAlignment(HorizontalAlignment.CENTER);
        }
        Font font = workbook.createFont();
        font.setBold(bold);
        style.setFont(font);
        return style;
    }

    private static List<String> values(List<PayrollLeaveType> types, Map<String, LeaveBalance> own,
            java.util.function.Function<LeaveBalance, BigDecimal> field) {
        List<String> out = new ArrayList<>();
        for (PayrollLeaveType type : types) {
            LeaveBalance b = own.get(type.getCode());
            out.add(b == null ? "-" : field.apply(b).stripTrailingZeros().toPlainString());
        }
        return out;
    }
}
