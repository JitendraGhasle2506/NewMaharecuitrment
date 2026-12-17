package com.maharecruitment.gov.in.web.service.hr.model;

import java.util.List;

public record EmployeeProjectMappingEditView(
        EmployeeProjectMappingEmployeeView employee,
        List<EmployeeProjectOptionView> availableProjects,
        EmployeeProjectOptionView selectedProject,
        String requiredScope,
        List<DepartmentOption> departments,
        List<SubDepartmentOption> subDepartments,
        List<EmployeeProjectOptionView> externalProjects) {

    public record DepartmentOption(Long id, String name) {}
    public record SubDepartmentOption(Long id, Long departmentId, String name) {}
}
