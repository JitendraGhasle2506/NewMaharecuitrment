package com.maharecruitment.gov.in.workorder.service.model;

import java.time.LocalDate;
import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class WorkOrderEmployeeView {

    private Long employeeId;
    private String employeeCode;
    private String employeeName;
    private String designationName;
    private String levelCode;
    private LocalDate joiningDate;
    private String employmentStatus;
    private java.math.BigDecimal monthlyRate;
    private java.math.BigDecimal agencyCommissionAmount;
    private java.math.BigDecimal gstAmount;
    private java.math.BigDecimal totalAmount;

    public static List<DeploymentLine> deploymentLines(List<WorkOrderEmployeeView> employees, LocalDate from) {
        if (employees == null) {
            return List.of();
        }
        Map<Deployment, Integer> resources = new LinkedHashMap<>();
        for (WorkOrderEmployeeView employee : employees) {
            LocalDate start = employee.joiningDate != null && employee.joiningDate.isAfter(from)
                    ? employee.joiningDate : from;
            Deployment deployment = new Deployment(employee.designationName, employee.levelCode, start,
                    employee.monthlyRate, employee.agencyCommissionAmount, employee.gstAmount, employee.totalAmount);
            resources.merge(deployment, 1, Integer::sum);
        }
        return resources.entrySet().stream()
                .map(entry -> new DeploymentLine(entry.getKey(), entry.getValue()))
                .toList();
    }

    public record Deployment(String designationName, String levelCode, LocalDate start,
                             BigDecimal monthlyRate, BigDecimal commission, BigDecimal gst, BigDecimal total) {
    }

    public record DeploymentLine(Deployment deployment, int resources) {
    }

    public java.math.BigDecimal monthlyRate() {
        return monthlyRate;
    }

    public java.math.BigDecimal agencyCommissionAmount() {
        return agencyCommissionAmount;
    }

    public java.math.BigDecimal gstAmount() {
        return gstAmount;
    }

    public java.math.BigDecimal totalAmount() {
        return totalAmount;
    }

    public Long employeeId() {
        return employeeId;
    }

    public String employeeCode() {
        return employeeCode;
    }

    public String employeeName() {
        return employeeName;
    }

    public String designationName() {
        return designationName;
    }

    public String levelCode() {
        return levelCode;
    }

    public LocalDate joiningDate() {
        return joiningDate;
    }

    public String employmentStatus() {
        return employmentStatus;
    }
}
