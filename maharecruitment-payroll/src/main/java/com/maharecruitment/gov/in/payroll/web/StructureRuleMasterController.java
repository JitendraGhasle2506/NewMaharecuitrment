package com.maharecruitment.gov.in.payroll.web;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;
import java.time.LocalDate;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.RequestMapping;

import com.maharecruitment.gov.in.payroll.engine.ExpressionEvaluator;
import com.maharecruitment.gov.in.payroll.engine.SalaryCalculator.Rule;
import com.maharecruitment.gov.in.payroll.entity.CalcMethod;
import com.maharecruitment.gov.in.payroll.entity.PayComponent;
import com.maharecruitment.gov.in.payroll.entity.SalaryStructure;
import com.maharecruitment.gov.in.payroll.entity.StructureRule;
import com.maharecruitment.gov.in.payroll.repository.PayComponentRepository;
import com.maharecruitment.gov.in.payroll.repository.SalaryStructureRepository;
import com.maharecruitment.gov.in.payroll.repository.StructureRuleRepository;
import com.maharecruitment.gov.in.payroll.service.PayrollAccessService;

@Controller
@RequestMapping("/payroll/masters/rules")
public class StructureRuleMasterController extends AbstractMasterController<StructureRule, Long> {

    private static final Set<String> BUILT_IN = Set.of("INPUT", "CTC", "DAYS_IN_MONTH", "PAID_DAYS", "LOP_DAYS");

    private final StructureRuleRepository repository;
    private final SalaryStructureRepository structureRepository;
    private final PayComponentRepository componentRepository;

    public StructureRuleMasterController(PayrollAccessService access, StructureRuleRepository repository,
            SalaryStructureRepository structureRepository, PayComponentRepository componentRepository) {
        super(access);
        this.repository = repository;
        this.structureRepository = structureRepository;
        this.componentRepository = componentRepository;
    }

    @Override
    protected String basePath() {
        return "/payroll/masters/rules";
    }

    @Override
    protected String title() {
        return "Structure Rules";
    }

    @Override
    protected String subtitle() {
        return "How each component of a structure is calculated. Rules run in sequence order, and a rule can use "
                + "only components with a lower sequence number. Balancing rules run last.";
    }

    @Override
    protected String tab() {
        return "rules";
    }

    @Override
    protected String formHint() {
        return "FIXED: Value is the amount. PERCENT_OF_COMPONENTS: Value is the percent of Base codes (components, "
                + "INPUT or CTC). FORMULA: for example MIN(0.12*(BASIC+DA),3000); functions MIN, MAX, ABS, ROUND, FLOOR, "
                + "CEIL. SLAB: amount from the slab group for the sum of the Base codes. INPUT_MONTHLY: default Value, "
                + "overridable per employee. BALANCING: CTC minus the other earnings and employer contributions.";
    }

    @Override
    protected JpaRepository<StructureRule, Long> repository() {
        return repository;
    }

    @Override
    protected List<StructureRule> findAll() {
        return repository.findAllByOrderByStructureIdAscSequenceAscIdAsc();
    }

    @Override
    protected List<String> columns() {
        return List.of("Structure", "Seq", "Component", "Method", "Value", "Base codes", "Formula / slab", "Prorate",
                "Rounding", "From", "To");
    }

    @Override
    protected List<String> cells(StructureRule rule) {
        String detail = rule.getMethod() == CalcMethod.SLAB ? dash(rule.getSlabGroup()) : dash(rule.getFormula());
        return List.of(rule.getStructure().getName(), String.valueOf(rule.getSequence()), rule.getComponent().getCode(),
                rule.getMethod().name(), dash(plain(rule.getValue())), dash(rule.getBaseCodes()), detail,
                rule.isProrate() ? "Yes" : "No",
                (rule.getRoundingMode() == null ? "Half up" : rule.getRoundingMode())
                        + (rule.getRoundingScale() == null ? "" : " / " + rule.getRoundingScale() + " dp"),
                rule.getEffectiveFrom() == null ? "-" : rule.getEffectiveFrom().toString(),
                rule.getEffectiveTo() == null ? "-" : rule.getEffectiveTo().toString());
    }

    @Override
    protected List<MasterPage.Field> fields(StructureRule editing) {
        boolean edit = editing != null;
        List<MasterPage.Option> structures = structureRepository.findAllByOrderByNameAsc().stream()
                .filter(SalaryStructure::isActive)
                .map(s -> new MasterPage.Option(String.valueOf(s.getId()), s.getName())).toList();
        List<MasterPage.Option> components = componentRepository.findAllByOrderByDisplayOrderAscIdAsc().stream()
                .filter(PayComponent::isActive)
                .map(c -> new MasterPage.Option(String.valueOf(c.getId()), c.getCode() + " - " + c.getName())).toList();
        List<MasterPage.Option> methods = Arrays.stream(CalcMethod.values())
                .map(m -> new MasterPage.Option(m.name(), m.name())).toList();
        return List.of(
                MasterPage.Field.select("structureId", "Structure", edit ? String.valueOf(editing.getStructure().getId()) : "",
                        true, null, structures),
                MasterPage.Field.select("componentId", "Component", edit ? String.valueOf(editing.getComponent().getId()) : "",
                        true, "One rule per component in a structure.", components),
                MasterPage.Field.select("method", "Method", edit ? editing.getMethod().name() : "FIXED", true, null, methods),
                MasterPage.Field.number("value", "Value", edit ? plain(editing.getValue()) : "", false,
                        "Amount, or percent for PERCENT_OF_COMPONENTS."),
                MasterPage.Field.text("baseCodes", "Base codes", edit && editing.getBaseCodes() != null ? editing.getBaseCodes() : "",
                        false, "Comma separated, for example BASIC or BASIC,DA."),
                MasterPage.Field.text("formula", "Formula", edit && editing.getFormula() != null ? editing.getFormula() : "",
                        false, "For FORMULA, for example MIN(0.12*(BASIC+DA),3000)."),
                MasterPage.Field.text("slabGroup", "Slab group", edit && editing.getSlabGroup() != null ? editing.getSlabGroup() : "",
                        false, "For SLAB; defined under Slabs."),
                MasterPage.Field.number("minAmount", "Minimum", edit ? plain(editing.getMinAmount()) : "", false, "Optional floor."),
                MasterPage.Field.number("maxAmount", "Maximum (cap)", edit ? plain(editing.getMaxAmount()) : "", false,
                        "Optional cap, for example a statutory ceiling."),
                MasterPage.Field.select("roundingMode", "Rounding", edit && editing.getRoundingMode() != null ? editing.getRoundingMode() : "",
                        false, "How this component is rounded; blank = round half up.",
                        List.of(new MasterPage.Option("HALF_UP", "Nearest (half up)"), new MasterPage.Option("UP", "Always up"),
                                new MasterPage.Option("DOWN", "Always down"), new MasterPage.Option("CEILING", "Ceiling"),
                                new MasterPage.Option("FLOOR", "Floor"))),
                MasterPage.Field.number("roundingScale", "Decimal places", edit && editing.getRoundingScale() != null
                        ? String.valueOf(editing.getRoundingScale()) : "", false,
                        "For this component only, for example 0 for whole rupees; blank = the global Amount decimals setting."),
                MasterPage.Field.date("effectiveFrom", "Effective from", edit && editing.getEffectiveFrom() != null
                        ? editing.getEffectiveFrom().toString() : "", false,
                        "Policy change: the rule applies from this month. Blank = always."),
                MasterPage.Field.date("effectiveTo", "Effective to", edit && editing.getEffectiveTo() != null
                        ? editing.getEffectiveTo().toString() : "", false, "Blank = open ended."),
                MasterPage.Field.number("sequence", "Sequence", edit ? String.valueOf(editing.getSequence()) : "10", true,
                        "Lower runs first."),
                MasterPage.Field.checkbox("prorate", "Prorate for loss of pay", !edit || editing.isProrate(),
                        "Applies to fixed, formula, override and balancing amounts."));
    }

    @Override
    protected StructureRule newEntity() {
        return new StructureRule();
    }

    @Override
    protected String idText(StructureRule entity) {
        return String.valueOf(entity.getId());
    }

    @Override
    protected Long parseId(String raw) {
        return Long.valueOf(raw);
    }

    @Override
    protected void apply(StructureRule rule, Map<String, String> params) {
        SalaryStructure structure = structureRepository.findById(Long.valueOf(required(params, "structureId", "Structure")))
                .orElseThrow(() -> new IllegalArgumentException("Structure not found"));
        PayComponent component = componentRepository.findById(Long.valueOf(required(params, "componentId", "Component")))
                .orElseThrow(() -> new IllegalArgumentException("Component not found"));
        CalcMethod method;
        try {
            method = CalcMethod.valueOf(required(params, "method", "Method"));
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException("Method is not valid");
        }
        int sequence = integer(params, "sequence", "Sequence", 10);
        BigDecimal value = decimal(params, "value", "Value", false);
        String baseCodes = optional(params, "baseCodes");
        String formula = optional(params, "formula");
        String slabGroup = optional(params, "slabGroup");

        LocalDate effectiveFrom = date(params, "effectiveFrom", "Effective from", false);
        LocalDate effectiveTo = date(params, "effectiveTo", "Effective to", false);
        if (effectiveFrom != null && effectiveTo != null && effectiveTo.isBefore(effectiveFrom)) {
            throw new IllegalArgumentException("Effective to cannot be before Effective from");
        }
        String roundingMode = optional(params, "roundingMode");
        if (roundingMode != null && !List.of("HALF_UP", "UP", "DOWN", "CEILING", "FLOOR").contains(roundingMode.toUpperCase(Locale.ROOT))) {
            throw new IllegalArgumentException("Rounding is not valid");
        }
        Integer roundingScale = null;
        String scaleText = optional(params, "roundingScale");
        if (scaleText != null) {
            try {
                roundingScale = Integer.valueOf(scaleText.trim());
            } catch (NumberFormatException ex) {
                throw new IllegalArgumentException("Decimal places must be a whole number");
            }
            if (roundingScale < 0 || roundingScale > 4) {
                throw new IllegalArgumentException("Decimal places must be between 0 and 4");
            }
        }
        for (StructureRule other : repository.findByStructureIdAndActiveTrueOrderBySequenceAscIdAsc(structure.getId())) {
            if (other.getComponent().getId().equals(component.getId()) && !other.getId().equals(rule.getId())
                    && periodsOverlap(other.getEffectiveFrom(), other.getEffectiveTo(), effectiveFrom, effectiveTo)) {
                throw new IllegalArgumentException("Structure " + structure.getName() + " already has a rule for "
                        + component.getCode() + " in that period. Give the old rule an Effective to date first.");
            }
        }

        switch (method) {
            case FIXED:
            case INPUT_MONTHLY:
                if (value == null) {
                    throw new IllegalArgumentException("Value is required for " + method);
                }
                break;
            case PERCENT_OF_COMPONENTS:
                if (value == null) {
                    throw new IllegalArgumentException("Value (the percent) is required");
                }
                checkReferences(Rule.splitCodes(baseCodes), structure, sequence, rule, "Base codes");
                if (Rule.splitCodes(baseCodes).isEmpty()) {
                    throw new IllegalArgumentException("Base codes are required for PERCENT_OF_COMPONENTS");
                }
                break;
            case SLAB:
                if (slabGroup == null || Rule.splitCodes(baseCodes).isEmpty()) {
                    throw new IllegalArgumentException("Slab group and base codes are required for SLAB");
                }
                checkReferences(Rule.splitCodes(baseCodes), structure, sequence, rule, "Base codes");
                break;
            case FORMULA:
                if (formula == null) {
                    throw new IllegalArgumentException("Formula is required for FORMULA");
                }
                try {
                    checkReferences(ExpressionEvaluator.variablesOf(formula).stream().toList(), structure, sequence, rule,
                            "Formula");
                } catch (IllegalArgumentException ex) {
                    throw new IllegalArgumentException("Formula: " + ex.getMessage());
                }
                break;
            case BALANCING:
                break;
            default:
                break;
        }

        rule.setStructure(structure);
        rule.setComponent(component);
        rule.setMethod(method);
        rule.setValue(value);
        rule.setBaseCodes(baseCodes == null ? null : String.join(",", Rule.splitCodes(baseCodes)));
        rule.setFormula(formula);
        rule.setSlabGroup(slabGroup);
        rule.setMinAmount(decimal(params, "minAmount", "Minimum", false));
        rule.setMaxAmount(decimal(params, "maxAmount", "Maximum", false));
        rule.setSequence(sequence);
        rule.setProrate(checked(params, "prorate"));
        rule.setRoundingMode(roundingMode == null ? null : roundingMode.toUpperCase(Locale.ROOT));
        rule.setRoundingScale(roundingScale);
        rule.setEffectiveFrom(effectiveFrom);
        rule.setEffectiveTo(effectiveTo);
    }

    private static boolean periodsOverlap(LocalDate aFrom, LocalDate aTo, LocalDate bFrom, LocalDate bTo) {
        boolean aStartsBeforeBEnds = aFrom == null || bTo == null || !aFrom.isAfter(bTo);
        boolean bStartsBeforeAEnds = bFrom == null || aTo == null || !bFrom.isAfter(aTo);
        return aStartsBeforeBEnds && bStartsBeforeAEnds;
    }

    /** A rule may only use built-in variables and components that exist and run earlier in the same structure. */
    private void checkReferences(List<String> codes, SalaryStructure structure, int sequence, StructureRule self,
            String label) {
        List<StructureRule> existing = repository.findByStructureIdAndActiveTrueOrderBySequenceAscIdAsc(structure.getId());
        for (String code : codes) {
            String upper = code.toUpperCase(Locale.ROOT);
            if (BUILT_IN.contains(upper)) {
                continue;
            }
            if (componentRepository.findByCodeIgnoreCase(upper).isEmpty()) {
                throw new IllegalArgumentException(label + ": " + upper + " is not a pay component");
            }
            StructureRule used = existing.stream()
                    .filter(r -> r.getComponent().getCode().equalsIgnoreCase(upper) && !r.getId().equals(self.getId()))
                    .findFirst().orElse(null);
            if (used == null) {
                throw new IllegalArgumentException(label + ": add a rule for " + upper + " in this structure first");
            }
            if (used.getMethod() == CalcMethod.BALANCING) {
                throw new IllegalArgumentException(label + ": " + upper + " is a balancing component and cannot be used by other rules");
            }
            if (used.getSequence() >= sequence) {
                throw new IllegalArgumentException(label + ": " + upper + " has sequence " + used.getSequence()
                        + "; it must be lower than " + sequence);
            }
        }
    }
}
