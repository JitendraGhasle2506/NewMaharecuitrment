package com.maharecruitment.gov.in.payroll.web;

import java.math.BigDecimal;
import java.time.Month;
import java.time.format.TextStyle;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.RequestMapping;

import com.maharecruitment.gov.in.payroll.entity.LeaveBalance;
import com.maharecruitment.gov.in.payroll.entity.PayrollLeaveType;
import com.maharecruitment.gov.in.payroll.repository.LeaveBalanceRepository;
import com.maharecruitment.gov.in.payroll.repository.PayrollEmployeeRepository;
import com.maharecruitment.gov.in.payroll.repository.PayrollLeaveTypeRepository;
import com.maharecruitment.gov.in.payroll.service.PayrollAccessService;
import com.maharecruitment.gov.in.payroll.service.PayrollPermission;
import com.maharecruitment.gov.in.recruitment.entity.EmployeeEntity;

/**
 * Leave balance ledger. HR enters the balance at the end of a month (the opening balance of the next month);
 * payroll runs write their own rows, which are shown here but cannot be edited.
 */
@Controller
@RequestMapping("/payroll/masters/leave-balances")
public class LeaveBalanceMasterController extends AbstractMasterController<LeaveBalance, Long> {

    private final LeaveBalanceRepository repository;
    private final PayrollEmployeeRepository employeeRepository;
    private final PayrollLeaveTypeRepository leaveTypeRepository;

    public LeaveBalanceMasterController(PayrollAccessService access, LeaveBalanceRepository repository,
            PayrollEmployeeRepository employeeRepository, PayrollLeaveTypeRepository leaveTypeRepository) {
        super(access);
        this.repository = repository;
        this.employeeRepository = employeeRepository;
        this.leaveTypeRepository = leaveTypeRepository;
    }

    @Override
    protected String basePath() {
        return "/payroll/masters/leave-balances";
    }

    @Override
    protected String title() {
        return "Leave Balances";
    }

    @Override
    protected String subtitle() {
        return "Opening, addition, adjusted and closing balance per employee and month. To start payroll in August, "
                + "enter each employee's balance at the end of July.";
    }

    @Override
    protected String tab() {
        return "leave-balances";
    }

    @Override
    protected String formHint() {
        return "Enter the balance at the END of the chosen month. The next payroll run uses it as its opening balance. "
                + "Rows written by payroll runs are read-only here; regenerate the run to change them.";
    }

    @Override
    protected PayrollPermission managePermission() {
        return PayrollPermission.LEAVE_BALANCE_MANAGE;
    }

    @Override
    protected PayrollPermission viewPermission() {
        return PayrollPermission.LEAVE_BALANCE_MANAGE;
    }

    @Override
    protected boolean isEditable(LeaveBalance entity) {
        return "MANUAL".equals(entity.getSource());
    }

    @Override
    protected JpaRepository<LeaveBalance, Long> repository() {
        return repository;
    }

    private Map<Long, EmployeeEntity> employees() {
        return employeeRepository.findAllMahait().stream()
                .collect(Collectors.toMap(EmployeeEntity::getEmployeeId, Function.identity(), (a, b) -> a));
    }

    @Override
    protected List<LeaveBalance> findAll() {
        Map<Long, EmployeeEntity> employees = employees();
        return repository.findAllByOrderByYearDescMonthDescEmployeeIdAscLeaveTypeCodeAsc().stream()
                .filter(b -> employees.containsKey(b.getEmployeeId())).toList();
    }

    @Override
    protected List<String> columns() {
        return List.of("Employee", "Leave", "Month", "Opening", "Addition", "Adjusted", "Closing", "Source");
    }

    @Override
    protected List<String> cells(LeaveBalance balance) {
        EmployeeEntity employee = employees().get(balance.getEmployeeId());
        String name = employee == null ? String.valueOf(balance.getEmployeeId())
                : dash(employee.getEmployeeCode()) + " - " + employee.getFullName();
        return List.of(name, balance.getLeaveTypeCode(),
                Month.of(balance.getMonth()).getDisplayName(TextStyle.SHORT, Locale.ENGLISH) + " " + balance.getYear(),
                plain(balance.getOpening()), plain(balance.getAddition()), plain(balance.getAdjusted()),
                plain(balance.getClosing()), balance.getSource());
    }

    @Override
    protected List<MasterPage.Field> fields(LeaveBalance editing) {
        boolean edit = editing != null;
        List<MasterPage.Option> employeeOptions = employees().values().stream()
                .map(e -> new MasterPage.Option(String.valueOf(e.getEmployeeId()), dash(e.getEmployeeCode()) + " - " + e.getFullName()))
                .toList();
        List<MasterPage.Option> types = leaveTypeRepository.findByActiveTrueOrderByPriorityAscIdAsc().stream()
                .filter(PayrollLeaveType::isDeductsBalance)
                .map(t -> new MasterPage.Option(t.getCode(), t.getCode() + " - " + t.getName())).toList();
        List<MasterPage.Option> months = java.util.stream.IntStream.rangeClosed(1, 12)
                .mapToObj(m -> new MasterPage.Option(String.valueOf(m), Month.of(m).getDisplayName(TextStyle.FULL, Locale.ENGLISH)))
                .toList();
        return List.of(
                MasterPage.Field.select("employeeId", "MAHAIT employee", edit ? String.valueOf(editing.getEmployeeId()) : "", true,
                        null, employeeOptions),
                MasterPage.Field.select("leaveTypeCode", "Leave type", edit ? editing.getLeaveTypeCode() : "", true, null, types),
                MasterPage.Field.select("month", "Month", edit ? String.valueOf(editing.getMonth()) : "", true, null, months),
                MasterPage.Field.number("year", "Year", edit ? String.valueOf(editing.getYear()) : "", true, null),
                MasterPage.Field.number("closing", "Balance at month end (days)", edit ? plain(editing.getClosing()) : "", true, null));
    }

    @Override
    protected LeaveBalance newEntity() {
        return new LeaveBalance();
    }

    @Override
    protected String idText(LeaveBalance entity) {
        return String.valueOf(entity.getId());
    }

    @Override
    protected Long parseId(String raw) {
        return Long.valueOf(raw);
    }

    @Override
    protected void apply(LeaveBalance balance, Map<String, String> params) {
        Long employeeId = Long.valueOf(required(params, "employeeId", "Employee"));
        if (!employees().containsKey(employeeId)) {
            throw new IllegalArgumentException("Payroll is only for MAHAIT employees");
        }
        int month = integer(params, "month", "Month", 0);
        int year = integer(params, "year", "Year", 0);
        if (month < 1 || month > 12 || year < 2000 || year > 2100) {
            throw new IllegalArgumentException("Month and year are not valid");
        }
        BigDecimal closing = decimal(params, "closing", "Balance", true);
        if (closing.signum() < 0) {
            throw new IllegalArgumentException("Balance cannot be negative");
        }
        balance.setEmployeeId(employeeId);
        balance.setLeaveTypeCode(required(params, "leaveTypeCode", "Leave type").toUpperCase(Locale.ROOT));
        balance.setMonth(month);
        balance.setYear(year);
        balance.setOpening(closing);
        balance.setAddition(BigDecimal.ZERO);
        balance.setAdjusted(BigDecimal.ZERO);
        balance.setClosing(closing);
        balance.setSource("MANUAL");
    }
}
