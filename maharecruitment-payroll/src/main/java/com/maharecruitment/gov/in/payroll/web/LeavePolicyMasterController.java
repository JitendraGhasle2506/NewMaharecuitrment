package com.maharecruitment.gov.in.payroll.web;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.RequestMapping;

import com.maharecruitment.gov.in.payroll.entity.LeavePolicy;
import com.maharecruitment.gov.in.payroll.entity.PayrollLeaveType;
import com.maharecruitment.gov.in.payroll.repository.LeavePolicyRepository;
import com.maharecruitment.gov.in.payroll.repository.PayrollLeaveTypeRepository;
import com.maharecruitment.gov.in.payroll.service.PayrollAccessService;

@Controller
@RequestMapping("/payroll/masters/leave-policies")
public class LeavePolicyMasterController extends AbstractMasterController<LeavePolicy, Long> {

    private final LeavePolicyRepository repository;
    private final PayrollLeaveTypeRepository leaveTypeRepository;

    public LeavePolicyMasterController(PayrollAccessService access, LeavePolicyRepository repository,
            PayrollLeaveTypeRepository leaveTypeRepository) {
        super(access);
        this.repository = repository;
        this.leaveTypeRepository = leaveTypeRepository;
    }

    @Override
    protected String basePath() {
        return "/payroll/masters/leave-policies";
    }

    @Override
    protected String title() {
        return "Leave Policies (credits)";
    }

    @Override
    protected String subtitle() {
        return "Leave added to every MAHAIT employee's balance when a payroll run is generated. "
                + "No policy means no automatic credit.";
    }

    @Override
    protected String tab() {
        return "leave-policies";
    }

    @Override
    protected JpaRepository<LeavePolicy, Long> repository() {
        return repository;
    }

    @Override
    protected List<LeavePolicy> findAll() {
        return repository.findAllByOrderByLeaveTypeCodeAscIdAsc();
    }

    @Override
    protected List<String> columns() {
        return List.of("Leave type", "Frequency", "Credit month", "Credit days", "Maximum balance");
    }

    @Override
    protected List<String> cells(LeavePolicy policy) {
        return List.of(policy.getLeaveTypeCode(), policy.getFrequency(), dash(policy.getCreditMonth()),
                plain(policy.getCreditDays()), policy.getMaxBalance() == null ? "No limit" : plain(policy.getMaxBalance()));
    }

    @Override
    protected List<MasterPage.Field> fields(LeavePolicy editing) {
        boolean edit = editing != null;
        List<MasterPage.Option> types = leaveTypeRepository.findByActiveTrueOrderByPriorityAscIdAsc().stream()
                .filter(PayrollLeaveType::isDeductsBalance)
                .map(t -> new MasterPage.Option(t.getCode(), t.getCode() + " - " + t.getName())).toList();
        return List.of(
                MasterPage.Field.select("leaveTypeCode", "Leave type", edit ? editing.getLeaveTypeCode() : "", true,
                        "Only types that deduct balance.", types),
                MasterPage.Field.select("frequency", "Frequency", edit ? editing.getFrequency() : "MONTHLY", true,
                        "MONTHLY credits every run month; YEARLY credits once, in the credit month.",
                        List.of(new MasterPage.Option("MONTHLY", "MONTHLY"), new MasterPage.Option("YEARLY", "YEARLY"))),
                MasterPage.Field.number("creditMonth", "Credit month (1-12)", edit && editing.getCreditMonth() != null
                        ? String.valueOf(editing.getCreditMonth()) : "", false, "Only for YEARLY."),
                MasterPage.Field.number("creditDays", "Credit days", edit ? plain(editing.getCreditDays()) : "", true, null),
                MasterPage.Field.number("maxBalance", "Maximum balance", edit ? plain(editing.getMaxBalance()) : "", false,
                        "Credits stop when the balance reaches this limit."));
    }

    @Override
    protected LeavePolicy newEntity() {
        return new LeavePolicy();
    }

    @Override
    protected String idText(LeavePolicy entity) {
        return String.valueOf(entity.getId());
    }

    @Override
    protected Long parseId(String raw) {
        return Long.valueOf(raw);
    }

    @Override
    protected void apply(LeavePolicy policy, Map<String, String> params) {
        String code = required(params, "leaveTypeCode", "Leave type");
        if (leaveTypeRepository.findAllByOrderByPriorityAscIdAsc().stream().noneMatch(t -> t.getCode().equalsIgnoreCase(code))) {
            throw new IllegalArgumentException("Leave type " + code + " does not exist");
        }
        String frequency = required(params, "frequency", "Frequency");
        if (!"MONTHLY".equals(frequency) && !"YEARLY".equals(frequency)) {
            throw new IllegalArgumentException("Frequency must be MONTHLY or YEARLY");
        }
        Integer month = params.get("creditMonth") == null || params.get("creditMonth").isBlank() ? null
                : integer(params, "creditMonth", "Credit month", 0);
        if ("YEARLY".equals(frequency) && (month == null || month < 1 || month > 12)) {
            throw new IllegalArgumentException("Credit month (1-12) is required for YEARLY");
        }
        BigDecimal days = decimal(params, "creditDays", "Credit days", true);
        if (days.signum() < 0) {
            throw new IllegalArgumentException("Credit days cannot be negative");
        }
        policy.setLeaveTypeCode(code.toUpperCase());
        policy.setFrequency(frequency);
        policy.setCreditMonth("YEARLY".equals(frequency) ? month : null);
        policy.setCreditDays(days);
        policy.setMaxBalance(decimal(params, "maxBalance", "Maximum balance", false));
    }
}
