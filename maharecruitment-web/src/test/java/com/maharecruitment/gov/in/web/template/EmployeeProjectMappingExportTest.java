package com.maharecruitment.gov.in.web.template;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.Collections;

import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockServletContext;
import org.thymeleaf.context.WebContext;
import org.thymeleaf.spring6.SpringTemplateEngine;
import org.thymeleaf.web.servlet.JakartaServletWebApplication;

import com.maharecruitment.gov.in.web.service.hr.EmployeeProjectMappingExcelExporter;
import com.maharecruitment.gov.in.web.service.hr.EmployeeProjectMappingPageService;
import com.maharecruitment.gov.in.web.service.hr.model.EmployeeProjectMappingEmployeeView;
import com.maharecruitment.gov.in.web.service.hr.model.EmployeeProjectOptionView;

class EmployeeProjectMappingExportTest {
    @Test
    void writesAllFilteredPagesAsSpreadsheetText() throws Exception {
        var service = mock(EmployeeProjectMappingPageService.class);
        var project = new EmployeeProjectOptionView(12L, "IGR", "PRJ-123", 3L, null, "EXTERNAL", true);
        var row = new EmployeeProjectMappingEmployeeView(1L, "=Example", "example@test.org", "Assistant",
                "Finance", 3L, null, "EXTERNAL", project);
        var first = PageRequest.of(0, 500, Sort.by("fullName", "employeeId"));
        when(service.searchMappedEmployees(12L, "EXTERNAL", "Example", first))
                .thenReturn(new PageImpl<>(Collections.nCopies(500, row), first, 649));
        when(service.searchMappedEmployees(12L, "EXTERNAL", "Example", first.next()))
                .thenReturn(new PageImpl<>(Collections.nCopies(149, row), first.next(), 649));
        var output = new ByteArrayOutputStream();
        new EmployeeProjectMappingExcelExporter(service).write(12L, "EXTERNAL", "Example", output);
        try (var workbook = new XSSFWorkbook(new ByteArrayInputStream(output.toByteArray()))) {
            var sheet = workbook.getSheetAt(0);
            assertThat(sheet.getLastRowNum()).isEqualTo(649);
            assertThat(sheet.getRow(649).getCell(0).getNumericCellValue()).isEqualTo(649);
            assertThat(sheet.getRow(649).getCell(1).getStringCellValue()).isEqualTo("=Example");
            assertThat(sheet.getRow(649).getCell(5).getStringCellValue()).isEqualTo("IGR");
        }
    }

    @Test
    void backAndCancelKeepContextAndFilters() throws Exception {
        var servlet = new MockServletContext();
        var request = new MockHttpServletRequest(servlet);
        request.setContextPath("/maharecruitment");
        request.setRequestURI("/maharecruitment/hr/employee-project-mappings/3828");
        var exchange = JakartaServletWebApplication.buildApplication(servlet)
                .buildExchange(request, new MockHttpServletResponse());
        var context = new WebContext(exchange);
        String path = "/hr/employee-project-mappings/mapped?type=EXTERNAL&page=3&size=10&projectId=12&search=A%26B";
        context.setVariable("backUrl", path);
        var html = java.nio.file.Files.readString(java.nio.file.Path.of("src/main/resources/templates/hr/employee-project-mapping-form.html"));
        var links = java.util.regex.Pattern.compile("<a [^>]*backUrl[^>]*>").matcher(html);
        int count = 0;
        while (links.find()) {
            String rendered = new SpringTemplateEngine().process(links.group() + "</a>", context);
            assertThat(rendered.replace("&amp;", "&")).contains("/maharecruitment" + path);
            count++;
        }
        assertThat(count).isEqualTo(2);
    }
}
