package com.maharecruitment.gov.in.payroll.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.maharecruitment.gov.in.payroll.entity.IncomeTaxSlab;
import com.maharecruitment.gov.in.payroll.entity.IncomeTaxSurcharge;
import com.maharecruitment.gov.in.payroll.entity.IncomeTaxYear;
import com.maharecruitment.gov.in.payroll.repository.IncomeTaxSlabRepository;
import com.maharecruitment.gov.in.payroll.repository.IncomeTaxSurchargeRepository;
import com.maharecruitment.gov.in.payroll.repository.IncomeTaxYearRepository;

/** Maintains the income tax rules (year, slabs, surcharge) that the calculation reads. */
@Service
@Transactional
public class IncomeTaxConfigService {

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    private final IncomeTaxYearRepository yearRepository;
    private final IncomeTaxSlabRepository slabRepository;
    private final IncomeTaxSurchargeRepository surchargeRepository;

    public IncomeTaxConfigService(IncomeTaxYearRepository yearRepository, IncomeTaxSlabRepository slabRepository,
            IncomeTaxSurchargeRepository surchargeRepository) {
        this.yearRepository = yearRepository;
        this.slabRepository = slabRepository;
        this.surchargeRepository = surchargeRepository;
    }

    @Transactional(readOnly = true)
    public List<IncomeTaxYear> years() {
        return yearRepository.findAllByOrderByFinancialYearDescRegimeAsc();
    }

    @Transactional(readOnly = true)
    public IncomeTaxYear year(Long id) {
        return yearRepository.findById(id).orElseThrow(() -> new IllegalArgumentException("Financial year setup not found"));
    }

    @Transactional(readOnly = true)
    public List<IncomeTaxSlab> slabs(Long yearId) {
        return slabRepository.findByFinancialYearIdAndActiveTrueOrderByMinIncomeAsc(yearId);
    }

    @Transactional(readOnly = true)
    public List<IncomeTaxSurcharge> surcharges(Long yearId) {
        return surchargeRepository.findByFinancialYearIdAndActiveTrueOrderByThresholdIncomeAsc(yearId);
    }

    // ------------------------------------------------------------------ year

    public IncomeTaxYear saveYear(Long id, String financialYear, String regime, BigDecimal standardDeduction,
            BigDecimal rebateLimit, BigDecimal maxRebate, BigDecimal cessPercent, boolean deductionsAllowed,
            int roundingUnit, LocalDate effectiveDate, boolean active, String actor) {
        String fy = IncomeTaxService.requireFinancialYear(financialYear == null ? null : financialYear.trim());
        String regimeCode = regime == null ? "" : regime.trim().toUpperCase();
        if (!IncomeTaxService.NEW_REGIME.equals(regimeCode) && !IncomeTaxService.OLD_REGIME.equals(regimeCode)) {
            throw new IllegalArgumentException("Tax regime must be NEW or OLD");
        }
        nonNegative(standardDeduction, "Standard deduction");
        nonNegative(rebateLimit, "Rebate limit");
        nonNegative(maxRebate, "Maximum rebate");
        percent(cessPercent, "Cess");
        if (roundingUnit < 1) {
            throw new IllegalArgumentException("Rounding unit must be 1 or more (10 for Sections 288A and 288B)");
        }
        IncomeTaxYear year = id == null ? new IncomeTaxYear() : year(id);
        boolean changedKey = id == null || !fy.equals(year.getFinancialYear()) || !regimeCode.equals(year.getRegime());
        if (changedKey && yearRepository.existsByFinancialYearAndRegime(fy, regimeCode)) {
            throw new IllegalArgumentException("The " + regimeCode + " regime of " + fy + " is already set up; edit that one");
        }
        year.setFinancialYear(fy);
        year.setRegime(regimeCode);
        year.setStandardDeduction(standardDeduction);
        year.setRebateLimit(rebateLimit);
        year.setMaxRebate(maxRebate);
        year.setCessPercent(cessPercent);
        year.setDeductionsAllowed(deductionsAllowed);
        year.setRoundingUnit(roundingUnit);
        year.setEffectiveDate(effectiveDate);
        year.setActive(active);
        if (id == null) {
            year.setCreatedBy(actor);
        }
        year.setUpdatedBy(actor);
        return yearRepository.save(year);
    }

    // ------------------------------------------------------------------ slabs

    public IncomeTaxSlab saveSlab(Long yearId, Long slabId, BigDecimal min, BigDecimal max, BigDecimal percent,
            LocalDate effectiveDate, String actor) {
        year(yearId);
        nonNegative(min, "From income");
        percent(percent, "Tax rate");
        if (max != null && max.compareTo(min) <= 0) {
            throw new IllegalArgumentException("To income must be more than From income (leave it empty for the top slab)");
        }
        for (IncomeTaxSlab other : slabs(yearId)) {
            if (other.getId().equals(slabId)) {
                continue;
            }
            boolean overlaps = lessThan(min, other.getMaxIncome()) && lessThan(other.getMinIncome(), max);
            if (overlaps) {
                throw new IllegalArgumentException("This slab overlaps the slab " + other.getMinIncome().toPlainString()
                        + " to " + (other.getMaxIncome() == null ? "no limit" : other.getMaxIncome().toPlainString()));
            }
        }
        IncomeTaxSlab slab = slabId == null ? new IncomeTaxSlab() : slabRepository.findById(slabId)
                .filter(s -> s.getFinancialYearId().equals(yearId))
                .orElseThrow(() -> new IllegalArgumentException("Slab not found"));
        slab.setFinancialYearId(yearId);
        slab.setMinIncome(min);
        slab.setMaxIncome(max);
        slab.setTaxPercent(percent);
        slab.setEffectiveDate(effectiveDate);
        if (slabId == null) {
            slab.setCreatedBy(actor);
        }
        slab.setUpdatedBy(actor);
        return slabRepository.save(slab);
    }

    /** Removes a slab from the calculation. It is kept inactive so earlier calculations stay explainable. */
    public void deleteSlab(Long yearId, Long slabId, String actor) {
        IncomeTaxSlab slab = slabRepository.findById(slabId).filter(s -> s.getFinancialYearId().equals(yearId))
                .orElseThrow(() -> new IllegalArgumentException("Slab not found"));
        slab.setActive(false);
        slab.setUpdatedBy(actor);
        slabRepository.save(slab);
    }

    // ------------------------------------------------------------------ surcharge

    public IncomeTaxSurcharge saveSurcharge(Long yearId, BigDecimal threshold, BigDecimal percent, String actor) {
        year(yearId);
        nonNegative(threshold, "Income above");
        percent(percent, "Surcharge");
        for (IncomeTaxSurcharge other : surcharges(yearId)) {
            if (other.getThresholdIncome().compareTo(threshold) == 0) {
                throw new IllegalArgumentException("A surcharge above " + threshold.toPlainString() + " already exists");
            }
        }
        IncomeTaxSurcharge surcharge = new IncomeTaxSurcharge();
        surcharge.setFinancialYearId(yearId);
        surcharge.setThresholdIncome(threshold);
        surcharge.setSurchargePercent(percent);
        surcharge.setCreatedBy(actor);
        surcharge.setUpdatedBy(actor);
        return surchargeRepository.save(surcharge);
    }

    public void deleteSurcharge(Long yearId, Long surchargeId, String actor) {
        IncomeTaxSurcharge surcharge = surchargeRepository.findById(surchargeId)
                .filter(s -> s.getFinancialYearId().equals(yearId))
                .orElseThrow(() -> new IllegalArgumentException("Surcharge not found"));
        surcharge.setActive(false);
        surcharge.setUpdatedBy(actor);
        surchargeRepository.save(surcharge);
    }

    // ------------------------------------------------------------------ checks

    /** {@code a < b} where a null {@code b} means no upper limit. */
    private static boolean lessThan(BigDecimal a, BigDecimal b) {
        return b == null || a.compareTo(b) < 0;
    }

    private static void nonNegative(BigDecimal value, String label) {
        if (value == null || value.signum() < 0) {
            throw new IllegalArgumentException(label + " is required and cannot be negative");
        }
    }

    private static void percent(BigDecimal value, String label) {
        if (value == null || value.signum() < 0 || value.compareTo(HUNDRED) > 0) {
            throw new IllegalArgumentException(label + " must be a percentage between 0 and 100");
        }
    }
}
