package com.maharecruitment.gov.in.payroll.web;

import java.util.List;
import java.util.Map;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.RequestMapping;

import com.maharecruitment.gov.in.payroll.entity.PayrollBank;
import com.maharecruitment.gov.in.payroll.repository.PayrollBankRepository;
import com.maharecruitment.gov.in.payroll.service.PayrollAccessService;

@Controller
@RequestMapping("/payroll/masters/banks")
public class PayrollBankMasterController extends AbstractMasterController<PayrollBank, Long> {

    private final PayrollBankRepository repository;

    public PayrollBankMasterController(PayrollAccessService access, PayrollBankRepository repository) {
        super(access);
        this.repository = repository;
    }

    @Override
    protected String basePath() {
        return "/payroll/masters/banks";
    }

    @Override
    protected String title() {
        return "Bank Master";
    }

    @Override
    protected String subtitle() {
        return "Banks in which employee salary accounts are held. Add the branches of each bank on Bank branches.";
    }

    @Override
    protected String tab() {
        return "banks";
    }

    @Override
    protected JpaRepository<PayrollBank, Long> repository() {
        return repository;
    }

    @Override
    protected List<PayrollBank> findAll() {
        return repository.findAllByOrderByNameAsc();
    }

    @Override
    protected List<String> columns() {
        return List.of("Bank", "Short code");
    }

    @Override
    protected List<String> cells(PayrollBank bank) {
        return List.of(bank.getName(), dash(bank.getShortCode()));
    }

    @Override
    protected List<MasterPage.Field> fields(PayrollBank editing) {
        boolean edit = editing != null;
        return List.of(
                MasterPage.Field.text("name", "Bank name", edit ? editing.getName() : "", true, "For example State Bank of India."),
                MasterPage.Field.text("shortCode", "Short code", edit && editing.getShortCode() != null ? editing.getShortCode() : "",
                        false, "For example SBIN."));
    }

    @Override
    protected PayrollBank newEntity() {
        return new PayrollBank();
    }

    @Override
    protected String idText(PayrollBank entity) {
        return String.valueOf(entity.getId());
    }

    @Override
    protected Long parseId(String raw) {
        return Long.valueOf(raw);
    }

    @Override
    protected void apply(PayrollBank bank, Map<String, String> params) {
        String name = required(params, "name", "Bank name");
        boolean duplicate = repository.findAllByOrderByNameAsc().stream()
                .anyMatch(b -> b.getName().equalsIgnoreCase(name) && !b.getId().equals(bank.getId()));
        if (duplicate) {
            throw new IllegalArgumentException("Bank " + name + " already exists");
        }
        bank.setName(name);
        String code = optional(params, "shortCode");
        bank.setShortCode(code == null ? null : code.toUpperCase());
    }
}
