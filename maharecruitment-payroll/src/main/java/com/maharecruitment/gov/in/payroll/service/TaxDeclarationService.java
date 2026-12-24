package com.maharecruitment.gov.in.payroll.service;

import java.math.BigDecimal;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.maharecruitment.gov.in.payroll.entity.EmployeeTaxDeclaration;
import com.maharecruitment.gov.in.payroll.repository.EmployeeTaxDeclarationRepository;
import com.maharecruitment.gov.in.payroll.repository.IncomeTaxYearRepository;

/** Employee tax declarations: what the employee earned elsewhere in the year and the regime chosen. */
@Service
@Transactional
public class TaxDeclarationService {

    private final EmployeeTaxDeclarationRepository repository;
    private final IncomeTaxYearRepository yearRepository;

    public TaxDeclarationService(EmployeeTaxDeclarationRepository repository, IncomeTaxYearRepository yearRepository) {
        this.repository = repository;
        this.yearRepository = yearRepository;
    }

    @Transactional(readOnly = true)
    public List<EmployeeTaxDeclaration> forYear(String financialYear) {
        return repository.findByFinancialYearAndActiveTrueOrderByEmployeeIdAsc(financialYear);
    }

    /** Regimes that are set up for the year, so an employee can only choose one that exists. */
    @Transactional(readOnly = true)
    public List<String> regimes(String financialYear) {
        return yearRepository.findByFinancialYearAndActiveTrueOrderByRegimeAsc(financialYear).stream()
                .map(y -> y.getRegime()).toList();
    }

    /** Creates or updates the declaration of the employee for the year. {@code submit} false keeps it a draft. */
    public EmployeeTaxDeclaration save(Long employeeId, String financialYear, String regime, boolean resident,
            BigDecimal previousEmployerSalary, BigDecimal previousEmployerTds, BigDecimal otherIncome,
            BigDecimal deductions, String remarks, boolean submit, String actor) {
        String fy = IncomeTaxService.requireFinancialYear(financialYear);
        String regimeCode = regime == null ? "" : regime.trim().toUpperCase();
        if (!regimes(fy).contains(regimeCode)) {
            throw new IllegalArgumentException("The " + regimeCode + " regime is not set up for " + fy
                    + ". Choose one of: " + String.join(", ", regimes(fy)));
        }
        nonNegative(previousEmployerSalary, "Previous employer salary");
        nonNegative(previousEmployerTds, "Previous employer TDS");
        nonNegative(otherIncome, "Other income");
        nonNegative(deductions, "Eligible deductions");
        if (previousEmployerTds.compareTo(previousEmployerSalary) > 0) {
            throw new IllegalArgumentException("Previous employer TDS cannot be more than the previous employer salary");
        }
        EmployeeTaxDeclaration declaration = repository
                .findFirstByEmployeeIdAndFinancialYearAndActiveTrue(employeeId, fy).orElseGet(() -> {
                    EmployeeTaxDeclaration created = new EmployeeTaxDeclaration();
                    created.setEmployeeId(employeeId);
                    created.setFinancialYear(fy);
                    created.setCreatedBy(actor);
                    return created;
                });
        declaration.setRegime(regimeCode);
        declaration.setResident(resident);
        declaration.setPreviousEmployerSalary(previousEmployerSalary);
        declaration.setPreviousEmployerTds(previousEmployerTds);
        declaration.setOtherIncome(otherIncome);
        declaration.setEligibleDeductions(deductions);
        declaration.setRemarks(remarks == null || remarks.isBlank() ? null : remarks.trim());
        declaration.setStatus(submit ? EmployeeTaxDeclaration.SUBMITTED : EmployeeTaxDeclaration.DRAFT);
        declaration.setUpdatedBy(actor);
        return repository.save(declaration);
    }

    /** A submitted declaration is confirmed by payroll once the documents have been seen. */
    public EmployeeTaxDeclaration verify(Long id, String actor) {
        EmployeeTaxDeclaration declaration = repository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Declaration not found"));
        if (!EmployeeTaxDeclaration.SUBMITTED.equals(declaration.getStatus())) {
            throw new IllegalStateException("Only a submitted declaration can be verified");
        }
        declaration.setStatus(EmployeeTaxDeclaration.VERIFIED);
        declaration.setUpdatedBy(actor);
        return repository.save(declaration);
    }

    private static void nonNegative(BigDecimal value, String label) {
        if (value == null || value.signum() < 0) {
            throw new IllegalArgumentException(label + " cannot be negative");
        }
    }
}
