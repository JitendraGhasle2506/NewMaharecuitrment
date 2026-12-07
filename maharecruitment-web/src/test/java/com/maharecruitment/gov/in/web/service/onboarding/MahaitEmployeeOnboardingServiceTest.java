package com.maharecruitment.gov.in.web.service.onboarding;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import com.maharecruitment.gov.in.master.entity.DepartmentMst;
import com.maharecruitment.gov.in.master.entity.ProjectMst;
import com.maharecruitment.gov.in.master.entity.ProjectScopeType;
import com.maharecruitment.gov.in.master.repository.ProjectMstRepository;
import com.maharecruitment.gov.in.recruitment.entity.EmployeeEntity;
import com.maharecruitment.gov.in.recruitment.repository.EmployeeRepository;
import com.maharecruitment.gov.in.recruitment.service.ReportingManagerService;
import com.maharecruitment.gov.in.web.dto.hr.EmployeeImportRowResult;
import com.maharecruitment.gov.in.web.dto.hr.MahaitEmployeeOnboardingForm;
import com.maharecruitment.gov.in.web.service.hr.EmployeeImportService;
import com.maharecruitment.gov.in.web.service.hr.EmployeeProjectMappingPageService;

class MahaitEmployeeOnboardingServiceTest {

    private final EmployeeImportService employees = mock(EmployeeImportService.class);
    private final EmployeeRepository employeeRepository = mock(EmployeeRepository.class);
    private final ProjectMstRepository projectRepository = mock(ProjectMstRepository.class);
    private final EmployeeProjectMappingPageService projects = mock(EmployeeProjectMappingPageService.class);
    private final ReportingManagerService reporting = mock(ReportingManagerService.class);
    private final MahaitEmployeeOnboardingService service = new MahaitEmployeeOnboardingService(
            employees, employeeRepository, projectRepository, projects, reporting);

    @Test
    void assignsProjectDepartmentAndReportingToNewEmployee() {
        var form = form(5L, 6L, "PM:7", 2025, " Senior Analyst ");
        var project = mock(ProjectMst.class);
        var department = mock(DepartmentMst.class);
        var employee = mock(EmployeeEntity.class);
        when(project.getProjectId()).thenReturn(5L);
        when(project.getProjectScopeType()).thenReturn(ProjectScopeType.INTERNAL);
        when(project.getActiveFlag()).thenReturn("Y");
        when(project.getDepartmentId()).thenReturn(12L);
        when(project.getDepartment()).thenReturn(department);
        when(projectRepository.findById(5L)).thenReturn(Optional.of(project));
        when(employeeRepository.findById(1L)).thenReturn(Optional.of(employee));
        when(employees.onboardMahaitEmployee(form, "123456789012", "ABCDE1234F"))
                .thenReturn(new EmployeeImportRowResult(1, true, "CREATED", 1L, 2L,
                        "M100", "New Employee", "employee@example.com", "MAHAIT", null, null, "Created"));

        service.onboardMahaitEmployee(form, "123456789012", "ABCDE1234F");

        var ordered = inOrder(employee, projects, reporting);
        ordered.verify(employee).setPreviousDesignationYear(2025);
        ordered.verify(employee).setPreviousDesignation("Senior Analyst");
        ordered.verify(employee).setDepartment(department);
        ordered.verify(projects).updateMapping(1L, 5L);
        ordered.verify(reporting).assignProjectReporting(1L, 5L, 6L, "PM", 7L);
    }

    @Test
    void rejectsReportingWithoutProjectBeforeCreatingEmployee() {
        assertThatThrownBy(() -> service.onboardMahaitEmployee(
                form(null, 6L, null, null, null), "123456789012", "ABCDE1234F"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Select a project");
        verifyNoInteractions(employees, projects, reporting);
    }

    @Test
    void rejectsDesignationFromJoiningYearBeforeCreatingEmployee() {
        assertThatThrownBy(() -> service.onboardMahaitEmployee(
                form(null, null, null, 2026, "Analyst"), "123456789012", "ABCDE1234F"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("before the joining year");
        verifyNoInteractions(employees, projects, reporting);
    }

    private MahaitEmployeeOnboardingForm form(Long project, Long authority, String manager,
            Integer previousYear, String previousDesignation) {
        return new MahaitEmployeeOnboardingForm(null, null, null, null, null, LocalDate.of(2026, 1, 2), null, null,
                null, null, null, null, null, null, null, project, authority, manager, previousYear, previousDesignation);
    }
}
