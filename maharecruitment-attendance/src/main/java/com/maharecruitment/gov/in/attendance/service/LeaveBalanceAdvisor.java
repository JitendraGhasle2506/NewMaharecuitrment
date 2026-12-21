package com.maharecruitment.gov.in.attendance.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;

/**
 * Tells a leave approver how a request compares with the employee's leave balance. Implemented by the payroll
 * module, which owns the balances; attendance only depends on this interface.
 */
public interface LeaveBalanceAdvisor {

    /**
     * @return the advice for a MahaIT payroll employee, or empty for anyone else or when the leave type does not
     *         draw on a balance
     */
    Optional<Advice> advise(Long employeeId, String leaveType, LocalDate startDate, LocalDate endDate);

    /** {@code lopDays} is the part of {@code requestedDays} beyond {@code availableDays}. */
    record Advice(String leaveCode, BigDecimal availableDays, BigDecimal requestedDays, BigDecimal lopDays) {
    }
}
