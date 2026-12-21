package com.maharecruitment.gov.in.payroll.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.maharecruitment.gov.in.attendance.service.LeaveBalanceAdvisor;
import com.maharecruitment.gov.in.payroll.entity.LeaveBalance;
import com.maharecruitment.gov.in.payroll.entity.PayrollLeaveType;
import com.maharecruitment.gov.in.payroll.repository.LeaveBalanceRepository;
import com.maharecruitment.gov.in.payroll.repository.LeavePolicyRepository;
import com.maharecruitment.gov.in.payroll.repository.PayrollLeaveTypeRepository;
import com.maharecruitment.gov.in.recruitment.repository.EmployeeRepository;

/**
 * Leave approval advice for MahaIT payroll employees. The balance is worked out the way a payroll run does it: the
 * latest closing balance before the leave month plus that month's policy credit. Days beyond it become LOP.
 * Leave already approved in the same month is not deducted here; the payroll run applies it day by day.
 */
@Service
@Transactional(readOnly = true)
public class PayrollLeaveBalanceAdvisor implements LeaveBalanceAdvisor {

    private final EmployeeRepository employeeRepository;
    private final PayrollLeaveTypeRepository leaveTypeRepository;
    private final LeavePolicyRepository leavePolicyRepository;
    private final LeaveBalanceRepository leaveBalanceRepository;

    public PayrollLeaveBalanceAdvisor(EmployeeRepository employeeRepository,
            PayrollLeaveTypeRepository leaveTypeRepository, LeavePolicyRepository leavePolicyRepository,
            LeaveBalanceRepository leaveBalanceRepository) {
        this.employeeRepository = employeeRepository;
        this.leaveTypeRepository = leaveTypeRepository;
        this.leavePolicyRepository = leavePolicyRepository;
        this.leaveBalanceRepository = leaveBalanceRepository;
    }

    @Override
    public Optional<Advice> advise(Long employeeId, String leaveType, LocalDate startDate, LocalDate endDate) {
        if (employeeId == null || startDate == null) {
            return Optional.empty();
        }
        boolean mahait = employeeRepository.findById(employeeId)
                .map(e -> "MAHAIT".equalsIgnoreCase(e.getRecruitmentType())).orElse(false);
        if (!mahait) {
            return Optional.empty();
        }
        PayrollLeaveType type = PayrollRunService.matchLeaveType(
                leaveTypeRepository.findByActiveTrueOrderByPriorityAscIdAsc(), leaveType);
        if (type == null || !type.isDeductsBalance()) {
            return Optional.empty();
        }
        int year = startDate.getYear();
        int month = startDate.getMonthValue();
        BigDecimal opening = BigDecimal.ZERO;
        List<LeaveBalance> rows = leaveBalanceRepository.findBefore(List.of(employeeId), year, month);
        for (LeaveBalance row : rows) { // newest first
            if (row.getLeaveTypeCode().equalsIgnoreCase(type.getCode())) {
                opening = row.getClosing();
                break;
            }
        }
        BigDecimal available = opening.add(PayrollRunService.creditFor(
                type.getCode(), leavePolicyRepository.findByActiveTrue(), month, opening));
        LocalDate end = endDate == null ? startDate : endDate;
        BigDecimal requested = BigDecimal.valueOf(ChronoUnit.DAYS.between(startDate, end) + 1);
        BigDecimal lop = requested.subtract(available.max(BigDecimal.ZERO)).max(BigDecimal.ZERO);
        return Optional.of(new Advice(type.getCode(), available, requested, lop));
    }
}
