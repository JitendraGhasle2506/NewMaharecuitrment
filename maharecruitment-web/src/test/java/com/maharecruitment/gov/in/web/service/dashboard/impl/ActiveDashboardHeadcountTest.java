package com.maharecruitment.gov.in.web.service.dashboard.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;

import com.maharecruitment.gov.in.attendance.repository.AttendanceRegisterRepo;
import com.maharecruitment.gov.in.attendance.repository.DailyAttendanceInternalRepository;
import com.maharecruitment.gov.in.department.repository.DepartmentProjectApplicationRepository;
import com.maharecruitment.gov.in.master.repository.CellMasterRepository;
import com.maharecruitment.gov.in.master.repository.ProjectMstRepository;
import com.maharecruitment.gov.in.recruitment.repository.EmployeeRepository;
import com.maharecruitment.gov.in.recruitment.repository.RecruitmentDesignationVacancyRepository;

class ActiveDashboardHeadcountTest {
    @Test
    void executiveAndMdUseTheSameActiveWorkforce() {
        var employees = mock(EmployeeRepository.class);
        var projects = mock(ProjectMstRepository.class);
        when(employees.count()).thenReturn(25L);
        when(employees.countByStatusIgnoreCase("ACTIVE")).thenReturn(20L);
        when(employees.countByRecruitmentTypeAndStatusIgnoreCase("INTERNAL", "ACTIVE")).thenReturn(10L);
        when(employees.countByRecruitmentTypeAndStatusIgnoreCase("MAHAIT", "ACTIVE")).thenReturn(4L);
        when(employees.countByRecruitmentTypeAndStatusIgnoreCase("EXTERNAL", "ACTIVE")).thenReturn(6L);

        var coo = new ExecutiveDashboardServiceImpl(employees, projects, mock(CellMasterRepository.class)).getDashboard();
        var md = new MDDashboardServiceImpl(projects, employees, mock(RecruitmentDesignationVacancyRepository.class),
                mock(DepartmentProjectApplicationRepository.class), mock(DailyAttendanceInternalRepository.class),
                mock(AttendanceRegisterRepo.class)).getDashboard();

        assertEquals(20, coo.totalEmployees());
        assertEquals(10, coo.internalEmployees());
        assertEquals(4, coo.mahaitEmployees());
        assertEquals(6, coo.externalEmployees());
        assertEquals(coo.totalEmployees(), md.totalEmployees());
        assertEquals(coo.internalEmployees(), md.internalEmployees());
        assertEquals(coo.mahaitEmployees(), md.mahaitEmployees());
        assertEquals(coo.externalEmployees(), md.externalEmployees());
    }
}
