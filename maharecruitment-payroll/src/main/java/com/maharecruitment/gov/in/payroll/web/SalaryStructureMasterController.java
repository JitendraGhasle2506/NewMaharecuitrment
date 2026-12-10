package com.maharecruitment.gov.in.payroll.web;

import java.util.List;
import java.util.Map;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.RequestMapping;

import com.maharecruitment.gov.in.payroll.entity.SalaryStructure;
import com.maharecruitment.gov.in.payroll.repository.SalaryStructureRepository;
import com.maharecruitment.gov.in.payroll.service.PayrollAccessService;

@Controller
@RequestMapping("/payroll/masters/structures")
public class SalaryStructureMasterController extends AbstractMasterController<SalaryStructure, Long> {

    private final SalaryStructureRepository repository;

    public SalaryStructureMasterController(PayrollAccessService access, SalaryStructureRepository repository) {
        super(access);
        this.repository = repository;
    }

    @Override
    protected String basePath() {
        return "/payroll/masters/structures";
    }

    @Override
    protected String title() {
        return "Salary Structures";
    }

    @Override
    protected String subtitle() {
        return "A structure is a named set of component rules (see Structure Rules). "
                + "Assign a structure to employees under Employee Salary.";
    }

    @Override
    protected String tab() {
        return "structures";
    }

    @Override
    protected JpaRepository<SalaryStructure, Long> repository() {
        return repository;
    }

    @Override
    protected List<SalaryStructure> findAll() {
        return repository.findAllByOrderByNameAsc();
    }

    @Override
    protected List<String> columns() {
        return List.of("Name", "Description");
    }

    @Override
    protected List<String> cells(SalaryStructure entity) {
        return List.of(entity.getName(), dash(entity.getDescription()));
    }

    @Override
    protected List<MasterPage.Field> fields(SalaryStructure editing) {
        boolean edit = editing != null;
        return List.of(
                MasterPage.Field.text("name", "Name", edit ? editing.getName() : "", true, "For example MAHAIT Standard."),
                MasterPage.Field.textarea("description", "Description", edit && editing.getDescription() != null
                        ? editing.getDescription() : "", null));
    }

    @Override
    protected SalaryStructure newEntity() {
        return new SalaryStructure();
    }

    @Override
    protected String idText(SalaryStructure entity) {
        return String.valueOf(entity.getId());
    }

    @Override
    protected Long parseId(String raw) {
        return Long.valueOf(raw);
    }

    @Override
    protected void apply(SalaryStructure entity, Map<String, String> params) {
        String name = required(params, "name", "Name");
        repository.findByNameIgnoreCase(name).ifPresent(existing -> {
            if (!existing.getId().equals(entity.getId())) {
                throw new IllegalArgumentException("A structure named " + name + " already exists");
            }
        });
        entity.setName(name);
        entity.setDescription(optional(params, "description"));
    }
}
