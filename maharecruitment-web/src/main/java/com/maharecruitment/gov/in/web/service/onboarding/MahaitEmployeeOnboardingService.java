package com.maharecruitment.gov.in.web.service.onboarding;

import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import com.maharecruitment.gov.in.master.entity.ProjectMst;
import com.maharecruitment.gov.in.master.entity.ProjectScopeType;
import com.maharecruitment.gov.in.master.repository.ProjectMstRepository;
import com.maharecruitment.gov.in.recruitment.repository.EmployeeRepository;
import com.maharecruitment.gov.in.recruitment.service.ReportingManagerService;
import com.maharecruitment.gov.in.web.dto.hr.EmployeeImportRowResult;
import com.maharecruitment.gov.in.web.dto.hr.MahaitEmployeeOnboardingForm;
import com.maharecruitment.gov.in.web.service.hr.EmployeeImportService;
import com.maharecruitment.gov.in.web.service.hr.EmployeeProjectMappingPageService;
import com.maharecruitment.gov.in.web.service.hr.model.EmployeeProjectOptionView;

@Service
public class MahaitEmployeeOnboardingService {

    private final EmployeeImportService employees;
    private final EmployeeRepository employeeRepository;
    private final ProjectMstRepository projectRepository;
    private final EmployeeProjectMappingPageService projectMappings;
    private final ReportingManagerService reporting;

    public MahaitEmployeeOnboardingService(
            EmployeeImportService employees,
            EmployeeRepository employeeRepository,
            ProjectMstRepository projectRepository,
            EmployeeProjectMappingPageService projectMappings,
            ReportingManagerService reporting) {
        this.employees = employees;
        this.employeeRepository = employeeRepository;
        this.projectRepository = projectRepository;
        this.projectMappings = projectMappings;
        this.reporting = reporting;
    }

    public List<EmployeeProjectOptionView> projects() {
        return projectMappings.availableActiveProjects("MAHAIT").stream()
                .filter(project -> project.departmentId() != null || project.subDepartmentId() != null)
                .toList();
    }

    public List<Map<String, Object>> authorities() {
        return reporting.getReportingAuthorities();
    }

    public List<ManagerGroup> managers() {
        return List.of(
                new ManagerGroup("HOD", "Head of Department", reporting.getManagersByType("HOD")),
                new ManagerGroup("STM", "Senior Technical Manager", reporting.getManagersByType("STM")),
                new ManagerGroup("PM", "Project Manager", reporting.getManagersByType("PM")),
                new ManagerGroup("OTHER", "Other employee", reporting.getManagersByType("OTHER")));
    }

    @Transactional
    public EmployeeImportRowResult onboardMahaitEmployee(MahaitEmployeeOnboardingForm form, String aadhaar, String pan) {
        boolean hasPreviousDesignation = StringUtils.hasText(form.previousDesignation());
        Integer previousYear = form.previousDesignationYear();
        if (hasPreviousDesignation != (previousYear != null)) {
            throw new IllegalArgumentException("Enter both the previous designation and its year, or leave both blank.");
        }
        if (previousYear != null && previousYear >= form.joiningDate().getYear()) {
            throw new IllegalArgumentException("The previous designation year must be before the joining year.");
        }
        boolean hasManager = StringUtils.hasText(form.reportingManager());
        if (form.projectId() == null && (form.reportingAuthorityId() != null || hasManager)) {
            throw new IllegalArgumentException("Select a project before assigning reporting.");
        }
        if (hasManager && form.reportingAuthorityId() == null) {
            throw new IllegalArgumentException("Select a reporting authority before assigning a reporting manager.");
        }

        ProjectMst project = form.projectId() == null ? null : projectRepository.findById(form.projectId())
                .filter(candidate -> candidate.getProjectScopeType() == ProjectScopeType.INTERNAL)
                .filter(candidate -> "Y".equalsIgnoreCase(candidate.getActiveFlag()))
                .filter(candidate -> candidate.getDepartmentId() != null || candidate.getSubDepartmentId() != null)
                .orElseThrow(() -> new IllegalArgumentException("Select an active internal project with a department."));

        EmployeeImportRowResult result = employees.onboardMahaitEmployee(form, aadhaar, pan);
        if (project == null && !hasPreviousDesignation) {
            return result;
        }
        var employee = employeeRepository.findById(result.employeeId()).orElseThrow();
        if (hasPreviousDesignation) {
            employee.setPreviousDesignationYear(previousYear);
            employee.setPreviousDesignation(form.previousDesignation().trim());
        }
        if (project != null) {
            employee.setDepartment(project.getDepartment());
            employee.setSubDepartment(project.getSubDepartment());
            projectMappings.updateMapping(result.employeeId(), project.getProjectId());
            if (form.reportingAuthorityId() != null) {
                String[] manager = hasManager ? form.reportingManager().split(":", 2) : null;
                reporting.assignProjectReporting(result.employeeId(), project.getProjectId(),
                        form.reportingAuthorityId(), manager == null ? null : manager[0],
                        manager == null ? null : Long.valueOf(manager[1]));
            }
        }
        return result;
    }

    public record ManagerGroup(String type, String label, List<Map<String, Object>> options) {
    }
}
