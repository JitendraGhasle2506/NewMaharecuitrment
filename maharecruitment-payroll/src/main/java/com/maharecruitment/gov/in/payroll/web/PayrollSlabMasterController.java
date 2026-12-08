package com.maharecruitment.gov.in.payroll.web;

import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.RequestMapping;

import com.maharecruitment.gov.in.payroll.entity.PayrollSlab;
import com.maharecruitment.gov.in.payroll.repository.PayrollSlabRepository;
import com.maharecruitment.gov.in.payroll.service.PayrollAccessService;

@Controller
@RequestMapping("/payroll/masters/slabs")
public class PayrollSlabMasterController extends AbstractMasterController<PayrollSlab, Long> {

    private final PayrollSlabRepository repository;

    public PayrollSlabMasterController(PayrollAccessService access, PayrollSlabRepository repository) {
        super(access);
        this.repository = repository;
    }

    @Override
    protected String basePath() {
        return "/payroll/masters/slabs";
    }

    @Override
    protected String title() {
        return "Slabs (Professional Tax and similar)";
    }

    @Override
    protected String subtitle() {
        return "Amount by range of a basis. A SLAB rule picks the slab whose range contains the sum of its base components.";
    }

    @Override
    protected String tab() {
        return "slabs";
    }

    @Override
    protected JpaRepository<PayrollSlab, Long> repository() {
        return repository;
    }

    @Override
    protected List<PayrollSlab> findAll() {
        return repository.findAllByOrderBySlabGroupAscFromAmountAsc();
    }

    @Override
    protected List<String> columns() {
        return List.of("Slab group", "From", "To (inclusive)", "Amount");
    }

    @Override
    protected List<String> cells(PayrollSlab slab) {
        return List.of(slab.getSlabGroup(), plain(slab.getFromAmount()),
                slab.getToAmount() == null ? "No limit" : plain(slab.getToAmount()), plain(slab.getAmount()));
    }

    @Override
    protected List<MasterPage.Field> fields(PayrollSlab editing) {
        boolean edit = editing != null;
        return List.of(
                MasterPage.Field.text("slabGroup", "Slab group", edit ? editing.getSlabGroup() : "", true,
                        "For example PT_MAHARASHTRA. Used by the SLAB rule."),
                MasterPage.Field.number("fromAmount", "From", edit ? plain(editing.getFromAmount()) : "0", true, null),
                MasterPage.Field.number("toAmount", "To (inclusive)", edit ? plain(editing.getToAmount()) : "", false,
                        "Leave empty for no upper limit."),
                MasterPage.Field.number("amount", "Amount", edit ? plain(editing.getAmount()) : "", true, null));
    }

    @Override
    protected PayrollSlab newEntity() {
        return new PayrollSlab();
    }

    @Override
    protected String idText(PayrollSlab entity) {
        return String.valueOf(entity.getId());
    }

    @Override
    protected Long parseId(String raw) {
        return Long.valueOf(raw);
    }

    @Override
    protected void apply(PayrollSlab slab, Map<String, String> params) {
        BigDecimal from = decimal(params, "fromAmount", "From", true);
        BigDecimal to = decimal(params, "toAmount", "To", false);
        if (to != null && to.compareTo(from) < 0) {
            throw new IllegalArgumentException("To must not be below From");
        }
        slab.setSlabGroup(required(params, "slabGroup", "Slab group").toUpperCase(Locale.ROOT));
        slab.setFromAmount(from);
        slab.setToAmount(to);
        slab.setAmount(decimal(params, "amount", "Amount", true));
    }
}
