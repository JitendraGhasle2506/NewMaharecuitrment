package com.maharecruitment.gov.in.payroll.web;

import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.RequestMapping;

import com.maharecruitment.gov.in.payroll.entity.PayrollBank;
import com.maharecruitment.gov.in.payroll.entity.PayrollBankBranch;
import com.maharecruitment.gov.in.payroll.repository.PayrollBankBranchRepository;
import com.maharecruitment.gov.in.payroll.repository.PayrollBankRepository;
import com.maharecruitment.gov.in.payroll.service.PayrollAccessService;

@Controller
@RequestMapping("/payroll/masters/bank-branches")
public class PayrollBankBranchMasterController extends AbstractMasterController<PayrollBankBranch, Long> {

    /** Four letters, a zero, then six letters or digits. */
    private static final Pattern IFSC = Pattern.compile("[A-Z]{4}0[A-Z0-9]{6}");

    private final PayrollBankBranchRepository repository;
    private final PayrollBankRepository bankRepository;

    public PayrollBankBranchMasterController(PayrollAccessService access, PayrollBankBranchRepository repository,
            PayrollBankRepository bankRepository) {
        super(access);
        this.repository = repository;
        this.bankRepository = bankRepository;
    }

    @Override
    protected String basePath() {
        return "/payroll/masters/bank-branches";
    }

    @Override
    protected String title() {
        return "Bank Branch Master";
    }

    @Override
    protected String subtitle() {
        return "Branches of the banks, identified by their IFSC code. Add the bank first on Bank master.";
    }

    @Override
    protected String tab() {
        return "bank-branches";
    }

    @Override
    protected JpaRepository<PayrollBankBranch, Long> repository() {
        return repository;
    }

    @Override
    protected List<PayrollBankBranch> findAll() {
        return repository.findAllByOrderByBankNameAscBranchNameAsc();
    }

    @Override
    protected List<String> columns() {
        return List.of("Bank", "Branch", "IFSC", "Address");
    }

    @Override
    protected List<String> cells(PayrollBankBranch branch) {
        return List.of(branch.getBank().getName(), branch.getBranchName(), branch.getIfsc(), dash(branch.getAddress()));
    }

    @Override
    protected List<MasterPage.Field> fields(PayrollBankBranch editing) {
        boolean edit = editing != null;
        List<MasterPage.Option> banks = bankRepository.findByActiveTrueOrderByNameAsc().stream()
                .map(b -> new MasterPage.Option(String.valueOf(b.getId()), b.getName())).toList();
        return List.of(
                MasterPage.Field.select("bankId", "Bank", edit ? String.valueOf(editing.getBank().getId()) : "", true, null, banks),
                MasterPage.Field.text("branchName", "Branch name", edit ? editing.getBranchName() : "", true, null),
                MasterPage.Field.text("ifsc", "IFSC code", edit ? editing.getIfsc() : "", true,
                        "11 characters, for example SBIN0000300."),
                MasterPage.Field.textarea("address", "Address", edit && editing.getAddress() != null ? editing.getAddress() : "", null));
    }

    @Override
    protected PayrollBankBranch newEntity() {
        return new PayrollBankBranch();
    }

    @Override
    protected String idText(PayrollBankBranch entity) {
        return String.valueOf(entity.getId());
    }

    @Override
    protected Long parseId(String raw) {
        return Long.valueOf(raw);
    }

    @Override
    protected void apply(PayrollBankBranch branch, Map<String, String> params) {
        PayrollBank bank = bankRepository.findById(Long.valueOf(required(params, "bankId", "Bank")))
                .orElseThrow(() -> new IllegalArgumentException("Bank not found"));
        String ifsc = required(params, "ifsc", "IFSC code").toUpperCase();
        if (!IFSC.matcher(ifsc).matches()) {
            throw new IllegalArgumentException("IFSC must be 11 characters: four letters, a zero, then six letters or digits");
        }
        boolean duplicate = repository.findAllByOrderByBankNameAscBranchNameAsc().stream()
                .anyMatch(b -> b.getIfsc().equalsIgnoreCase(ifsc) && !b.getId().equals(branch.getId()));
        if (duplicate) {
            throw new IllegalArgumentException("IFSC " + ifsc + " already exists");
        }
        branch.setBank(bank);
        branch.setBranchName(required(params, "branchName", "Branch name"));
        branch.setIfsc(ifsc);
        branch.setAddress(optional(params, "address"));
    }
}
