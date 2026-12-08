package com.maharecruitment.gov.in.payroll.web;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.RequestMapping;

import com.maharecruitment.gov.in.payroll.entity.PayrollLeaveType;
import com.maharecruitment.gov.in.payroll.repository.PayrollLeaveTypeRepository;
import com.maharecruitment.gov.in.payroll.service.PayrollAccessService;

@Controller
@RequestMapping("/payroll/masters/leave-types")
public class PayrollLeaveTypeMasterController extends AbstractMasterController<PayrollLeaveType, Long> {

    private static final Pattern CODE = Pattern.compile("[A-Z][A-Z0-9_]{0,19}");

    private final PayrollLeaveTypeRepository repository;

    public PayrollLeaveTypeMasterController(PayrollAccessService access, PayrollLeaveTypeRepository repository) {
        super(access);
        this.repository = repository;
    }

    @Override
    protected String basePath() {
        return "/payroll/masters/leave-types";
    }

    @Override
    protected String title() {
        return "Leave Types";
    }

    @Override
    protected String subtitle() {
        return "How leave applied in attendance (EL, CL, SL ...) is treated in pay. Aliases are the texts used on "
                + "leave applications that map to the type.";
    }

    @Override
    protected String tab() {
        return "leave-types";
    }

    @Override
    protected String formHint() {
        return "Deducts balance: each leave day is taken from the employee's balance, and a day without balance "
                + "becomes loss of pay. Not deducting balance + Paid = always paid; + not Paid = always loss of pay. "
                + "Priority decides the order when leave is adjusted automatically (lower first).";
    }

    @Override
    protected JpaRepository<PayrollLeaveType, Long> repository() {
        return repository;
    }

    @Override
    protected List<PayrollLeaveType> findAll() {
        return repository.findAllByOrderByPriorityAscIdAsc();
    }

    @Override
    protected List<String> columns() {
        return List.of("Priority", "Code", "Name", "Aliases", "Paid", "Deducts balance");
    }

    @Override
    protected List<String> cells(PayrollLeaveType type) {
        return List.of(String.valueOf(type.getPriority()), type.getCode(), type.getName(), dash(type.getAliases()),
                type.isPaid() ? "Yes" : "No", type.isDeductsBalance() ? "Yes" : "No");
    }

    @Override
    protected List<MasterPage.Field> fields(PayrollLeaveType editing) {
        boolean edit = editing != null;
        return List.of(
                edit ? MasterPage.Field.readOnlyText("code", "Code", editing.getCode(), "Balances refer to the code.")
                        : MasterPage.Field.text("code", "Code", "", true, "For example EL."),
                MasterPage.Field.text("name", "Name", edit ? editing.getName() : "", true, null),
                MasterPage.Field.text("aliases", "Aliases", edit && editing.getAliases() != null ? editing.getAliases() : "",
                        false, "Comma separated leave type texts as used on applications."),
                MasterPage.Field.number("priority", "Priority", edit ? String.valueOf(editing.getPriority()) : "10", true, null),
                MasterPage.Field.checkbox("paid", "Paid", !edit || editing.isPaid(), null),
                MasterPage.Field.checkbox("deductsBalance", "Deducts balance", !edit || editing.isDeductsBalance(), null));
    }

    @Override
    protected PayrollLeaveType newEntity() {
        return new PayrollLeaveType();
    }

    @Override
    protected String idText(PayrollLeaveType entity) {
        return String.valueOf(entity.getId());
    }

    @Override
    protected Long parseId(String raw) {
        return Long.valueOf(raw);
    }

    @Override
    protected void apply(PayrollLeaveType type, Map<String, String> params) {
        if (type.getId() == null) {
            String code = required(params, "code", "Code").toUpperCase(Locale.ROOT);
            if (!CODE.matcher(code).matches()) {
                throw new IllegalArgumentException("Code must start with a letter and use only A-Z, 0-9 and _");
            }
            if (repository.findAllByOrderByPriorityAscIdAsc().stream().anyMatch(t -> t.getCode().equalsIgnoreCase(code))) {
                throw new IllegalArgumentException("Code " + code + " already exists");
            }
            type.setCode(code);
        }
        type.setName(required(params, "name", "Name"));
        type.setAliases(optional(params, "aliases"));
        type.setPriority(integer(params, "priority", "Priority", 10));
        type.setPaid(checked(params, "paid"));
        type.setDeductsBalance(checked(params, "deductsBalance"));
    }
}
