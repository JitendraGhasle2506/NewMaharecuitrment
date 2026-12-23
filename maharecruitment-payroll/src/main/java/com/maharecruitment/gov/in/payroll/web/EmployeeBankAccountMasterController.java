package com.maharecruitment.gov.in.payroll.web;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.RequestMapping;

import com.maharecruitment.gov.in.payroll.entity.EmployeeBankAccount;
import com.maharecruitment.gov.in.payroll.entity.PayrollBankBranch;
import com.maharecruitment.gov.in.payroll.repository.EmployeeBankAccountRepository;
import com.maharecruitment.gov.in.payroll.repository.PayrollBankBranchRepository;
import com.maharecruitment.gov.in.payroll.repository.PayrollEmployeeRepository;
import com.maharecruitment.gov.in.payroll.service.PayrollAccessService;
import com.maharecruitment.gov.in.recruitment.entity.EmployeeEntity;

/** Which bank account each MAHAIT employee's salary is paid into. */
@Controller
@RequestMapping("/payroll/masters/employee-bank-accounts")
public class EmployeeBankAccountMasterController extends AbstractMasterController<EmployeeBankAccount, Long> {

    private static final Pattern ACCOUNT = Pattern.compile("[0-9A-Za-z]{6,30}");

    private final EmployeeBankAccountRepository repository;
    private final PayrollBankBranchRepository branchRepository;
    private final PayrollEmployeeRepository employeeRepository;

    public EmployeeBankAccountMasterController(PayrollAccessService access, EmployeeBankAccountRepository repository,
            PayrollBankBranchRepository branchRepository, PayrollEmployeeRepository employeeRepository) {
        super(access);
        this.repository = repository;
        this.branchRepository = branchRepository;
        this.employeeRepository = employeeRepository;
    }

    @Override
    protected String basePath() {
        return "/payroll/masters/employee-bank-accounts";
    }

    @Override
    protected String title() {
        return "Employee Bank Accounts";
    }

    @Override
    protected String subtitle() {
        return "Map each MAHAIT employee to the bank branch and account number the salary is paid into. "
                + "One account per employee; to change it, edit the row.";
    }

    @Override
    protected String tab() {
        return "employee-bank-accounts";
    }

    @Override
    protected JpaRepository<EmployeeBankAccount, Long> repository() {
        return repository;
    }

    private Map<Long, EmployeeEntity> mahaitEmployees() {
        return employeeRepository.findAllMahait().stream()
                .collect(Collectors.toMap(EmployeeEntity::getEmployeeId, e -> e, (a, b) -> a, LinkedHashMap::new));
    }

    @Override
    protected List<EmployeeBankAccount> findAll() {
        return repository.findAllByOrderByEmployeeIdAsc();
    }

    @Override
    protected List<String> columns() {
        return List.of("Employee", "Bank", "Branch", "IFSC", "Account number", "Account holder");
    }

    @Override
    protected List<String> cells(EmployeeBankAccount account) {
        EmployeeEntity employee = mahaitEmployees().get(account.getEmployeeId());
        String name = employee == null ? String.valueOf(account.getEmployeeId())
                : dash(employee.getEmployeeCode()) + " - " + employee.getFullName();
        PayrollBankBranch branch = account.getBranch();
        return List.of(name, branch.getBank().getName(), branch.getBranchName(), branch.getIfsc(),
                account.getAccountNumber(), dash(account.getAccountHolder()));
    }

    @Override
    protected List<MasterPage.Field> fields(EmployeeBankAccount editing) {
        boolean edit = editing != null;
        Map<Long, EmployeeEntity> selectable = employeeRepository.findActiveMahait().stream()
                .collect(Collectors.toMap(EmployeeEntity::getEmployeeId, e -> e, (a, b) -> a, LinkedHashMap::new));
        if (edit) {
            // Keep the row's current employee selectable even if no longer active.
            EmployeeEntity current = mahaitEmployees().get(editing.getEmployeeId());
            if (current != null) {
                selectable.putIfAbsent(current.getEmployeeId(), current);
            }
        }
        List<MasterPage.Option> employees = selectable.values().stream()
                .map(e -> new MasterPage.Option(String.valueOf(e.getEmployeeId()), dash(e.getEmployeeCode()) + " - " + e.getFullName()))
                .toList();
        List<MasterPage.Option> branches = branchRepository.findByActiveTrueOrderByBankNameAscBranchNameAsc().stream()
                .map(b -> new MasterPage.Option(String.valueOf(b.getId()),
                        b.getBank().getName() + " - " + b.getBranchName() + " (" + b.getIfsc() + ")"))
                .toList();
        return List.of(
                MasterPage.Field.select("employeeId", "MAHAIT employee", edit ? String.valueOf(editing.getEmployeeId()) : "",
                        true, edit ? "The employee cannot be changed; add a new row for another employee." : "Only active MAHAIT employees are listed.",
                        employees),
                MasterPage.Field.select("branchId", "Bank branch", edit ? String.valueOf(editing.getBranch().getId()) : "", true,
                        "Add missing banks and branches on Bank master and Bank branches.", branches),
                MasterPage.Field.text("accountNumber", "Account number", edit ? editing.getAccountNumber() : "", true, null),
                MasterPage.Field.text("accountHolder", "Account holder name",
                        edit && editing.getAccountHolder() != null ? editing.getAccountHolder() : "", false,
                        "Only if it differs from the employee's name."));
    }

    @Override
    protected EmployeeBankAccount newEntity() {
        return new EmployeeBankAccount();
    }

    @Override
    protected String idText(EmployeeBankAccount entity) {
        return String.valueOf(entity.getId());
    }

    @Override
    protected Long parseId(String raw) {
        return Long.valueOf(raw);
    }

    @Override
    protected void apply(EmployeeBankAccount account, Map<String, String> params) {
        if (account.getId() == null) {
            Long employeeId = Long.valueOf(required(params, "employeeId", "Employee"));
            if (!mahaitEmployees().containsKey(employeeId)) {
                throw new IllegalArgumentException("Employee is not a MAHAIT employee");
            }
            if (!"ACTIVE".equalsIgnoreCase(String.valueOf(mahaitEmployees().get(employeeId).getStatus()).trim())) {
                throw new IllegalArgumentException("Employee is not active");
            }
            if (repository.existsByEmployeeId(employeeId)) {
                throw new IllegalArgumentException("This employee already has a bank account; edit the existing row");
            }
            account.setEmployeeId(employeeId);
        }
        account.setBranch(branchRepository.findById(Long.valueOf(required(params, "branchId", "Bank branch")))
                .orElseThrow(() -> new IllegalArgumentException("Bank branch not found")));
        String number = required(params, "accountNumber", "Account number").replaceAll("\\s+", "");
        if (!ACCOUNT.matcher(number).matches()) {
            throw new IllegalArgumentException("Account number must be 6 to 30 letters or digits");
        }
        account.setAccountNumber(number);
        account.setAccountHolder(optional(params, "accountHolder"));
    }
}
