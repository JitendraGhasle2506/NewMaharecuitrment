package com.maharecruitment.gov.in.attendance.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.maharecruitment.gov.in.attendance.service.InternalAttendanceReportPdfGenerator;
import com.maharecruitment.gov.in.attendance.service.InternalAttendanceReportTimeCsvGenerator;
import com.maharecruitment.gov.in.attendance.service.InternalEmployeeAttendanceReportService;
import com.maharecruitment.gov.in.attendance.service.model.GeneratedAttendanceReportDocument;
import com.maharecruitment.gov.in.attendance.service.model.InternalAttendanceReportFilter;
import com.maharecruitment.gov.in.attendance.service.model.InternalAttendanceReportView;
import com.maharecruitment.gov.in.master.repository.AgencyMasterRepository;
import com.maharecruitment.gov.in.master.repository.ProjectMstRepository;

class MahaitAttendanceReportControllerTest {

    @ParameterizedTest
    @ValueSource(strings = {"", "/download/pdf", "/download/time-csv"})
    void appliesMahaitScopeToThePageAndDownloads(String suffix) throws Exception {
        var service = mock(InternalEmployeeAttendanceReportService.class);
        when(service.buildReport(any())).thenAnswer(invocation -> {
            InternalAttendanceReportFilter filter = invocation.getArgument(0);
            assertThat(filter.isMahaitOnly()).isTrue();
            assertThat(filter.getAgencyId()).isNull();
            assertThat(filter.getEmployeeStatus()).isEqualTo("ALL");
            var report = new InternalAttendanceReportView();
            report.setFilter(filter);
            report.setRows(List.of());
            return report;
        });
        var pdf = mock(InternalAttendanceReportPdfGenerator.class);
        var csv = mock(InternalAttendanceReportTimeCsvGenerator.class);
        var document = mock(GeneratedAttendanceReportDocument.class);
        when(document.originalFileName()).thenReturn("report.txt");
        when(document.contentType()).thenReturn("text/plain");
        when(document.bytes()).thenReturn(new byte[0]);
        when(pdf.generate(any())).thenReturn(document);
        when(csv.generate(any())).thenReturn(document);
        var controller = new InternalAttendanceReportController(
                service, pdf, csv, mock(AgencyMasterRepository.class), mock(ProjectMstRepository.class));

        MockMvcBuilders.standaloneSetup(controller).build()
                .perform(get(InternalAttendanceReportController.MAHAIT_PATH + suffix)
                        .param("mahaitOnly", "false").param("agencyId", "8").param("employeeStatus", "ACTIVE"))
                .andExpect(status().isOk());
    }
}
