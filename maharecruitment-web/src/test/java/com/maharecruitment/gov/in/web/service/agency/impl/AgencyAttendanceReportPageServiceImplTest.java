package com.maharecruitment.gov.in.web.service.agency.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import com.maharecruitment.gov.in.attendance.service.AttendanceRegisterService;
import com.maharecruitment.gov.in.attendance.service.InternalEmployeeAttendanceReportService;
import com.maharecruitment.gov.in.attendance.service.model.InternalAttendanceReportFilter;
import com.maharecruitment.gov.in.attendance.service.model.InternalAttendanceReportView;
import com.maharecruitment.gov.in.web.service.agency.AgencyAccessService;
import com.maharecruitment.gov.in.web.service.agency.AgencyUserContext;

class AgencyAttendanceReportPageServiceImplTest {
    @Test
    void requestsOnlyActiveEmployeesEvenWhenViewingPastMonths() {
        var access = mock(AgencyAccessService.class);
        var internal = mock(InternalEmployeeAttendanceReportService.class);
        var external = mock(AttendanceRegisterService.class);
        when(access.requireActiveAgencyContext("agency")).thenReturn(new AgencyUserContext(1L, 7L, "Agency"));
        when(internal.buildReport(any())).thenReturn(new InternalAttendanceReportView());

        new AgencyAttendanceReportPageServiceImpl(external, internal, access)
                .getAttendanceReport("agency", 3, 2025, "ALL", null);

        var filter = ArgumentCaptor.forClass(InternalAttendanceReportFilter.class);
        verify(internal).buildReport(filter.capture());
        assertThat(filter.getValue().getAgencyId()).isEqualTo(7L);
        assertThat(filter.getValue().getEmployeeStatus()).isEqualTo("ACTIVE");
        verify(external).getExternalAttendanceReportData(null, 7L, 3, 2025, null);
    }
}
