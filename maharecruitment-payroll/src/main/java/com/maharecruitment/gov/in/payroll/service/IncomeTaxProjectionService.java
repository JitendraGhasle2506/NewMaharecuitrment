package com.maharecruitment.gov.in.payroll.service;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.maharecruitment.gov.in.payroll.entity.BillType;
import com.maharecruitment.gov.in.payroll.entity.ComponentType;
import com.maharecruitment.gov.in.payroll.entity.EmployeeSalary;
import com.maharecruitment.gov.in.payroll.entity.EmployeeTaxCalculation;
import com.maharecruitment.gov.in.payroll.repository.EmployeeSalaryRepository;
import com.maharecruitment.gov.in.payroll.repository.PayrollEmployeeRepository;
import com.maharecruitment.gov.in.recruitment.entity.EmployeeEntity;

/**
 * Income tax outside a bill: the calculation screen and the dashboard. The year is projected from the employee's
 * current salary for the months from the chosen month, on top of what earlier bills already paid and deducted.
 */
@Service
@Transactional
public class IncomeTaxProjectionService {

    private final IncomeTaxService taxService;
    private final PayrollRunService runService;
    private final EmployeeSalaryRepository salaryRepository;
    private final PayrollEmployeeRepository employeeRepository;

    public IncomeTaxProjectionService(IncomeTaxService taxService, PayrollRunService runService,
            EmployeeSalaryRepository salaryRepository, PayrollEmployeeRepository employeeRepository) {
        this.taxService = taxService;
        this.runService = runService;
        this.salaryRepository = salaryRepository;
        this.employeeRepository = employeeRepository;
    }

    public record Projected(EmployeeEntity employee, YearMonth asOf, BigDecimal monthlyGross, BigDecimal monthlyTaxable,
            IncomeTaxService.Decision decision, EmployeeTaxCalculation saved) {
    }

    /**
     * Projects the financial year of {@code asOf} for the employee. Empty when no tax rules are set up for that
     * year. With {@code save} the result is added to the employee's calculation history.
     */
    public Optional<Projected> calculate(Long employeeId, YearMonth asOf, boolean save, String actor) {
        EmployeeEntity employee = employeeRepository.findById(employeeId)
                .filter(e -> "MAHAIT".equalsIgnoreCase(String.valueOf(e.getRecruitmentType()).trim()))
                .orElseThrow(() -> new IllegalArgumentException("Payroll is only for MAHAIT employees"));
        EmployeeSalary salary = salaryRepository.findEffective(asOf.atDay(1), asOf.atEndOfMonth()).stream()
                .filter(s -> s.getEmployeeId().equals(employeeId)).findFirst()
                .orElseThrow(() -> new IllegalArgumentException(
                        "No salary is assigned to this employee for " + asOf + ". Add one under Employee Salary first."));
        PayrollRunService.Preview preview = runService.preview(salary);
        Set<String> exempt = taxService.exemptComponents();
        BigDecimal exemptPay = BigDecimal.ZERO;
        for (PayrollRunService.PreviewLine line : preview.lines()) {
            if (line.type() == ComponentType.EARNING && exempt.contains(line.code().toUpperCase(Locale.ROOT))) {
                exemptPay = exemptPay.add(line.amount());
            }
        }
        BigDecimal taxable = preview.gross().subtract(exemptPay).max(BigDecimal.ZERO);
        Optional<IncomeTaxService.Decision> decision = taxService.decide(employeeId, employee.getResignationDate(), asOf,
                BillType.REGULAR, null, taxable, taxable, true, null);
        if (decision.isEmpty()) {
            return Optional.empty();
        }
        EmployeeTaxCalculation saved = save
                ? taxService.record(employeeId, asOf, null, EmployeeTaxCalculation.SOURCE_MANUAL, decision.get(), actor)
                : null;
        return Optional.of(new Projected(employee, asOf, preview.gross(), taxable, decision.get(), saved));
    }

    // ------------------------------------------------------------------ dashboard

    public record Row(Long employeeId, String code, String name, boolean calculated, String regime,
            BigDecimal taxableIncome, BigDecimal annualTax, BigDecimal deducted, BigDecimal remaining,
            BigDecimal monthlyTds) {
    }

    public record Summary(String financialYear, int totalEmployees, int calculated, int zeroTax, int taxable,
            BigDecimal projectedTax, BigDecimal deducted, BigDecimal remaining, List<Row> rows) {
    }

    @Transactional(readOnly = true)
    public Summary summary(String financialYear) {
        Map<Long, EmployeeTaxCalculation> latest = taxService.latestByEmployee(financialYear);
        List<Row> rows = new ArrayList<>();
        BigDecimal projected = BigDecimal.ZERO;
        BigDecimal deducted = BigDecimal.ZERO;
        BigDecimal remaining = BigDecimal.ZERO;
        int zero = 0;
        int taxable = 0;
        int calculated = 0;
        Map<Long, EmployeeEntity> employees = new HashMap<>();
        for (EmployeeEntity e : employeeRepository.findActiveMahait()) {
            employees.put(e.getEmployeeId(), e);
        }
        for (EmployeeEntity employee : employees.values()) {
            EmployeeTaxCalculation calc = latest.get(employee.getEmployeeId());
            if (calc == null) {
                rows.add(new Row(employee.getEmployeeId(), employee.getEmployeeCode(), employee.getFullName(), false, null,
                        null, null, null, null, null));
                continue;
            }
            calculated++;
            // a bill's own TDS is deducted by that bill, after the figures stored on the row were taken
            BigDecimal done = calc.getTaxAlreadyDeducted().add(
                    EmployeeTaxCalculation.SOURCE_RUN.equals(calc.getSource()) ? calc.getMonthlyTds() : BigDecimal.ZERO);
            BigDecimal left = calc.getTotalAnnualTax().subtract(done).max(BigDecimal.ZERO);
            rows.add(new Row(employee.getEmployeeId(), employee.getEmployeeCode(), employee.getFullName(), true,
                    calc.getRegime(), calc.getTaxableIncome(), calc.getTotalAnnualTax(), done, left, calc.getMonthlyTds()));
            projected = projected.add(calc.getTotalAnnualTax());
            deducted = deducted.add(done);
            remaining = remaining.add(left);
            if (calc.getTotalAnnualTax().signum() == 0) {
                zero++;
            } else {
                taxable++;
            }
        }
        rows.sort(java.util.Comparator.comparing(Row::name, String.CASE_INSENSITIVE_ORDER));
        return new Summary(financialYear, employees.size(), calculated, zero, taxable, projected, deducted, remaining, rows);
    }

    /** Calculates and saves every active MAHAIT employee who has a salary for the month. Returns [done, skipped]. */
    public int[] calculateAll(YearMonth asOf, String actor) {
        int done = 0;
        int skipped = 0;
        for (EmployeeEntity employee : employeeRepository.findActiveMahait()) {
            try {
                if (calculate(employee.getEmployeeId(), asOf, true, actor).isPresent()) {
                    done++;
                } else {
                    skipped++;
                }
            } catch (IllegalArgumentException | IllegalStateException ex) {
                skipped++;
            }
        }
        return new int[] { done, skipped };
    }
}
