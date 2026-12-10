package com.maharecruitment.gov.in.payroll.service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.time.format.DateTimeFormatter;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Component;

import com.maharecruitment.gov.in.payroll.service.SalaryChangeService.ComponentChange;
import com.maharecruitment.gov.in.payroll.service.SalaryChangeService.EmployeeChange;
import com.maharecruitment.gov.in.payroll.service.SalaryChangeService.Statement;

/** Writes the salary change statement to an .xlsx workbook, one block of rows per employee. */
@Component
public class SalaryChangeExcelExporter {

    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("dd-MM-yyyy HH:mm");

    public byte[] export(Statement statement) throws IOException {
        try (XSSFWorkbook workbook = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = workbook.createSheet("Salary change");
            CellStyle header = style(workbook, IndexedColors.GREY_25_PERCENT, true);
            CellStyle up = style(workbook, IndexedColors.LIGHT_GREEN, false);
            CellStyle down = style(workbook, IndexedColors.ROSE, false);
            CellStyle added = style(workbook, IndexedColors.LIGHT_CORNFLOWER_BLUE, false);
            CellStyle removed = style(workbook, IndexedColors.LIGHT_ORANGE, false);
            CellStyle bold = style(workbook, IndexedColors.WHITE, true);

            int r = 0;
            Row title = sheet.createRow(r++);
            title.createCell(0).setCellValue("Monthly salary change statement: " + statement.previousLabel() + " to "
                    + statement.currentLabel());
            title.getCell(0).setCellStyle(bold);
            if (statement.message() != null) {
                sheet.createRow(r++).createCell(0).setCellValue(statement.message());
            }
            Row head = sheet.createRow(r++);
            String[] titles = { "Employee code", "Employee name", "Department", "Designation", "Payroll month",
                    "Component", "Type", statement.previousLabel(), statement.currentLabel(), "Difference", "Change",
                    "Reason", "Updated by", "Updated on" };
            for (int i = 0; i < titles.length; i++) {
                Cell cell = head.createCell(i);
                cell.setCellValue(titles[i]);
                cell.setCellStyle(header);
            }
            for (EmployeeChange employee : statement.employees()) {
                for (ComponentChange row : employee.rows()) {
                    Row line = sheet.createRow(r++);
                    identity(line, employee, statement);
                    line.createCell(5).setCellValue(row.name());
                    line.createCell(6).setCellValue(row.type().name());
                    number(line, 7, row.previous());
                    number(line, 8, row.current());
                    number(line, 9, row.difference());
                    Cell change = line.createCell(10);
                    change.setCellValue(row.change());
                    switch (row.change()) {
                        case SalaryChangeService.INCREASED -> change.setCellStyle(up);
                        case SalaryChangeService.DECREASED -> change.setCellStyle(down);
                        case SalaryChangeService.NEW -> change.setCellStyle(added);
                        case SalaryChangeService.REMOVED -> change.setCellStyle(removed);
                        default -> { }
                    }
                }
                Row earnings = sheet.createRow(r++);
                identity(earnings, employee, statement);
                earnings.createCell(5).setCellValue("Total Earnings");
                number(earnings, 7, employee.previousEarnings());
                number(earnings, 8, employee.currentEarnings());
                number(earnings, 9, employee.earningsDifference());
                Row net = sheet.createRow(r++);
                identity(net, employee, statement);
                net.createCell(5).setCellValue("Net Salary");
                number(net, 7, employee.previousNet());
                number(net, 8, employee.currentNet());
                number(net, 9, employee.netDifference());
                net.createCell(10).setCellValue(employee.percentChange() == null ? "" : employee.percentChange().toPlainString() + "%");
                net.createCell(11).setCellValue(employee.reason() == null ? "" : employee.reason());
                net.createCell(12).setCellValue(employee.updatedBy() == null ? "" : employee.updatedBy());
                net.createCell(13).setCellValue(employee.updatedAt() == null ? "" : employee.updatedAt().format(STAMP));
                for (Row total : new Row[] { earnings, net }) {
                    total.getCell(5).setCellStyle(bold);
                }
            }
            for (int i = 0; i < titles.length; i++) {
                sheet.autoSizeColumn(i);
            }
            workbook.write(out);
            return out.toByteArray();
        }
    }

    private static void identity(Row row, EmployeeChange employee, Statement statement) {
        row.createCell(0).setCellValue(employee.employeeCode() == null ? "" : employee.employeeCode());
        row.createCell(1).setCellValue(employee.employeeName() == null ? "" : employee.employeeName());
        row.createCell(2).setCellValue(employee.department() == null ? "" : employee.department());
        row.createCell(3).setCellValue(employee.designation() == null ? "" : employee.designation());
        row.createCell(4).setCellValue(statement.currentLabel());
    }

    private static void number(Row row, int column, BigDecimal value) {
        row.createCell(column).setCellValue(value == null ? 0 : value.doubleValue());
    }

    private static CellStyle style(XSSFWorkbook workbook, IndexedColors color, boolean bold) {
        CellStyle style = workbook.createCellStyle();
        style.setFillForegroundColor(color.getIndex());
        style.setFillPattern(color == IndexedColors.WHITE ? FillPatternType.NO_FILL : FillPatternType.SOLID_FOREGROUND);
        if (bold) {
            Font font = workbook.createFont();
            font.setBold(true);
            style.setFont(font);
        }
        return style;
    }
}
