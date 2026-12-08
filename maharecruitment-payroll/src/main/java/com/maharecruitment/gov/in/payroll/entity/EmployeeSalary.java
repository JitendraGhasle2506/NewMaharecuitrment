package com.maharecruitment.gov.in.payroll.entity;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "payroll_employee_salary", indexes = @Index(name = "idx_payroll_emp_salary_emp", columnList = "employee_id"))
public class EmployeeSalary extends PayrollBaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "employee_id", nullable = false)
    private Long employeeId;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "structure_id", nullable = false)
    private SalaryStructure structure;

    /** Variable INPUT in rules, for example the Basic scale. */
    @Column(name = "input_amount", precision = 18, scale = 2)
    private BigDecimal inputAmount;

    /** Variable CTC in rules (the Total shown on the sheet). */
    @Column(name = "ctc_amount", precision = 18, scale = 2)
    private BigDecimal ctcAmount;

    @Column(name = "effective_from", nullable = false)
    private LocalDate effectiveFrom;

    @Column(name = "effective_to")
    private LocalDate effectiveTo;

    /** Bill group this salary is billed in; the employee is attached to the group from the pay bill month. */
    @Column(name = "bill_group_id")
    private Long billGroupId;

    /** Per employee loss-of-pay proration for structure components, as "CODE:Y,CODE:N"; unlisted codes follow the rule. */
    @Column(name = "prorate_overrides", length = 500)
    private String prorateOverrides;

    public Map<String, Boolean> prorateOverrideMap() {
        Map<String, Boolean> map = new LinkedHashMap<>();
        if (prorateOverrides != null) {
            for (String part : prorateOverrides.split(",")) {
                String[] kv = part.trim().split(":");
                if (kv.length == 2 && !kv[0].isBlank()) {
                    map.put(kv[0].trim().toUpperCase(java.util.Locale.ROOT), "Y".equalsIgnoreCase(kv[1].trim()));
                }
            }
        }
        return map;
    }

    public void setProrateOverrideMap(Map<String, Boolean> map) {
        String text = map.entrySet().stream().map(e -> e.getKey() + ":" + (e.getValue() ? "Y" : "N"))
                .collect(java.util.stream.Collectors.joining(","));
        this.prorateOverrides = text.isEmpty() ? null : text;
    }

    /** Per employee component amounts that override the structure rule, for example health insurance. */
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "payroll_employee_salary_override", joinColumns = @JoinColumn(name = "salary_id"))
    @MapKeyColumn(name = "component_code", length = 40)
    @Column(name = "amount", precision = 18, scale = 2)
    private Map<String, BigDecimal> overrides = new LinkedHashMap<>();
}
