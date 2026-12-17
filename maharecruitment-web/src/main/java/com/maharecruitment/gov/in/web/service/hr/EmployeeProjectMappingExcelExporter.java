package com.maharecruitment.gov.in.web.service.hr;

import java.io.IOException;
import java.io.OutputStream;

import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.streaming.SXSSFWorkbook;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

@Service
public class EmployeeProjectMappingExcelExporter {
    private static final String[] HEADERS = {"No.", "Employee", "Email", "Designation", "Department", "Mapped Project"};
    private static final int[] WIDTHS = {9, 32, 38, 36, 50, 60};
    private final EmployeeProjectMappingPageService mappings;

    public EmployeeProjectMappingExcelExporter(EmployeeProjectMappingPageService mappings) {
        this.mappings = mappings;
    }

    public void write(Long projectId, String type, String search, OutputStream output) throws IOException {
        var workbook = new SXSSFWorkbook(100);
        workbook.setCompressTempFiles(true);
        try (workbook) {
            var sheet = workbook.createSheet("Mapped Employees");
            sheet.createFreezePane(0, 1);
            var header = sheet.createRow(0);
            var font = workbook.createFont();
            font.setBold(true);
            font.setColor(IndexedColors.WHITE.getIndex());
            var style = workbook.createCellStyle();
            style.setFont(font);
            style.setFillForegroundColor(IndexedColors.DARK_TEAL.getIndex());
            style.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            for (int i = 0; i < HEADERS.length; i++) {
                sheet.setColumnWidth(i, WIDTHS[i] * 256);
                var cell = header.createCell(i);
                cell.setCellValue(HEADERS[i]);
                cell.setCellStyle(style);
            }
            var text = workbook.createCellStyle();
            text.setWrapText(true);
            var request = PageRequest.of(0, 500, Sort.by("fullName", "employeeId"));
            int number = 0;
            while (true) {
                var page = mappings.searchMappedEmployees(projectId, type, search, request);
                for (var employee : page) {
                    var row = sheet.createRow(++number);
                    row.createCell(0).setCellValue(number);
                    String[] values = {employee.fullName(), employee.email(), employee.designation(),
                            employee.department(), employee.mappedProject() == null ? "" : employee.mappedProject().projectName()};
                    for (int i = 0; i < values.length; i++) {
                        var cell = row.createCell(i + 1);
                        cell.setCellValue(values[i]);
                        cell.setCellStyle(text);
                    }
                }
                if (!page.hasNext()) {
                    break;
                }
                request = request.next();
            }
            sheet.setAutoFilter(new CellRangeAddress(0, number, 0, HEADERS.length - 1));
            workbook.write(output);
        } finally {
            workbook.dispose();
        }
    }
}
