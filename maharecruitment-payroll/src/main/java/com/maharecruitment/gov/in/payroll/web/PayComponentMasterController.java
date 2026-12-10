package com.maharecruitment.gov.in.payroll.web;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.RequestMapping;

import com.maharecruitment.gov.in.payroll.entity.ComponentType;
import com.maharecruitment.gov.in.payroll.entity.PayComponent;
import com.maharecruitment.gov.in.payroll.repository.PayComponentRepository;
import com.maharecruitment.gov.in.payroll.service.PayrollAccessService;

@Controller
@RequestMapping("/payroll/masters/components")
public class PayComponentMasterController extends AbstractMasterController<PayComponent, Long> {

    private static final Pattern CODE = Pattern.compile("[A-Z][A-Z0-9_]{0,39}");
    private static final List<String> RESERVED = List.of("INPUT", "CTC", "DAYS_IN_MONTH", "PAID_DAYS", "LOP_DAYS");

    private final PayComponentRepository repository;

    public PayComponentMasterController(PayrollAccessService access, PayComponentRepository repository) {
        super(access);
        this.repository = repository;
    }

    @Override
    protected String basePath() {
        return "/payroll/masters/components";
    }

    @Override
    protected String title() {
        return "Pay Components";
    }

    @Override
    protected String subtitle() {
        return "Earnings, deductions and employer contributions that make up a salary. "
                + "A component's code is what formulas and percentage rules refer to.";
    }

    @Override
    protected String tab() {
        return "components";
    }

    @Override
    protected JpaRepository<PayComponent, Long> repository() {
        return repository;
    }

    @Override
    protected List<PayComponent> findAll() {
        return repository.findAllByOrderByDisplayOrderAscIdAsc();
    }

    @Override
    protected List<String> columns() {
        return List.of("Order", "Code", "Name", "Type", "On payslip");
    }

    @Override
    protected List<String> cells(PayComponent entity) {
        return List.of(String.valueOf(entity.getDisplayOrder()), entity.getCode(), entity.getName(),
                entity.getType().name(), entity.isShowOnPayslip() ? "Yes" : "No");
    }

    @Override
    protected List<MasterPage.Field> fields(PayComponent editing) {
        boolean edit = editing != null;
        return List.of(
                edit ? MasterPage.Field.readOnlyText("code", "Code", editing.getCode(),
                        "The code cannot change because salary rules refer to it.")
                        : MasterPage.Field.text("code", "Code", "", true,
                                "Capital letters, digits and underscore, for example BASIC or PF_ER."),
                MasterPage.Field.text("name", "Name", edit ? editing.getName() : "", true, "Shown on the payslip."),
                MasterPage.Field.select("type", "Type", edit ? editing.getType().name() : "EARNING", true,
                        "EARNING is paid; DEDUCTION reduces net; EMPLOYER_CONTRIBUTION counts in CTC only.",
                        Arrays.stream(ComponentType.class.getEnumConstants())
                                .map(t -> new MasterPage.Option(t.name(), t.name())).toList()),
                MasterPage.Field.number("displayOrder", "Display order", edit ? String.valueOf(editing.getDisplayOrder()) : "10",
                        true, "Order on the payslip."),
                MasterPage.Field.checkbox("showOnPayslip", "Show on payslip", !edit || editing.isShowOnPayslip(),
                        "Hide helper components such as the employer share."));
    }

    @Override
    protected PayComponent newEntity() {
        return new PayComponent();
    }

    @Override
    protected String idText(PayComponent entity) {
        return String.valueOf(entity.getId());
    }

    @Override
    protected Long parseId(String raw) {
        return Long.valueOf(raw);
    }

    @Override
    protected void apply(PayComponent entity, Map<String, String> params) {
        if (entity.getId() == null) {
            String code = required(params, "code", "Code").toUpperCase(Locale.ROOT);
            if (!CODE.matcher(code).matches()) {
                throw new IllegalArgumentException("Code must start with a letter and use only A-Z, 0-9 and _");
            }
            if (RESERVED.contains(code)) {
                throw new IllegalArgumentException(code + " is reserved for formulas");
            }
            if (repository.findByCodeIgnoreCase(code).isPresent()) {
                throw new IllegalArgumentException("Code " + code + " already exists");
            }
            entity.setCode(code);
        }
        entity.setName(required(params, "name", "Name"));
        try {
            entity.setType(ComponentType.valueOf(required(params, "type", "Type")));
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException("Type is not valid");
        }
        entity.setDisplayOrder(integer(params, "displayOrder", "Display order", 10));
        entity.setShowOnPayslip(checked(params, "showOnPayslip"));
    }
}
