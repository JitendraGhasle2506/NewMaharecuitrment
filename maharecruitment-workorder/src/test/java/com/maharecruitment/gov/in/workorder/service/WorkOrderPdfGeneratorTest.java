package com.maharecruitment.gov.in.workorder.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.maharecruitment.gov.in.workorder.service.model.WorkOrderDocumentContext;
import com.maharecruitment.gov.in.workorder.service.model.WorkOrderEmployeeView;

class WorkOrderPdfGeneratorTest {

    @Test
    void separatesEmployeesOfTheSameDesignationByTheirEffectiveStart() {
        LocalDate from = LocalDate.of(2026, 12, 1);
        LocalDate to = LocalDate.of(2026, 12, 31);
        LocalDate laterStart = LocalDate.of(2026, 12, 10);
        List<WorkOrderEmployeeView> employees =
                List.of(employee(from.minusDays(1)), employee(laterStart), employee(null));

        var lines = WorkOrderEmployeeView.deploymentLines(employees, from);
        assertEquals(2, lines.size());
        assertEquals(from, lines.get(0).deployment().start());
        assertEquals(2, lines.get(0).resources());
        assertEquals(laterStart, lines.get(1).deployment().start());
        assertEquals(1, lines.get(1).resources());

        var document = new WorkOrderPdfGenerator().generate(WorkOrderDocumentContext.builder()
                .workOrderNumber("WO-1126-00393")
                .referenceNumber("\u0908-\u092e\u0947\u0932 3507347")
                .referenceText("Empanelment of Agency")
                .agencyName("ABM Knowledgeware Limited")
                .agencyAddress("ABM House\nPIN: 400050")
                .effectiveFrom(from)
                .effectiveTo(to)
                .employees(employees)
                .build());

        String pdf = new String(document.bytes(), StandardCharsets.US_ASCII);
        assertTrue(pdf.contains("(01/12/2026)"));
        assertTrue(pdf.contains("(10/12/2026)"));
        assertTrue(pdf.contains("(31/12/2026)"));
        assertTrue(pdf.contains("(Reference: Empanelment of Agency)"));
        assertTrue(pdf.contains("/ActualText <FEFF"));
        assertTrue(pdf.contains("(PIN: 400050)"));
    }

    private WorkOrderEmployeeView employee(LocalDate joiningDate) {
        return WorkOrderEmployeeView.builder()
                .designationName("Business Analyst")
                .levelCode("L1")
                .joiningDate(joiningDate)
                .build();
    }
}
