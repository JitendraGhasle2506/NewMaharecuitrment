package com.maharecruitment.gov.in.payroll.web;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.maharecruitment.gov.in.payroll.entity.PayrollRunEmployee;

class PayrollRunProblemSummaryTest {

    private static PayrollRunEmployee line(String status, String message) {
        PayrollRunEmployee line = new PayrollRunEmployee();
        line.setLineStatus(status);
        line.setMessage(message);
        return line;
    }

    @Test
    void manyErrorLinesReadAsAFewReasonsWithCounts() {
        List<PayrollRunEmployee> lines = new ArrayList<>();
        for (int i = 0; i < 40; i++) {
            lines.add(line("ERROR", "Nothing to pay: no salary and no components are assigned for this month"));
        }
        for (int i = 0; i < 7; i++) {
            lines.add(line("ERROR", "No attendance found for this employee in 11/2026 (not in the attendance report or not synced), so every amount is 0"));
        }
        lines.add(line("ERROR", "INPUT amount (for example the Basic scale) is empty; 2 LOP day(s)"));
        lines.add(line("WARNING", "5 LOP day(s)"));   // warnings are not errors
        lines.add(line("OK", null));

        var summary = PayrollRunController.summariseProblems(lines);

        assertThat(summary).extracting(PayrollRunController.ProblemCount::employees).startsWith(40L, 7L);
        assertThat(summary.get(0).reason()).startsWith("Nothing to pay");
        assertThat(summary.get(1).reason()).contains("No attendance found").contains("in #");   // month and year folded into one placeholder
        assertThat(summary).extracting(PayrollRunController.ProblemCount::reason)
                .anyMatch(r -> r.contains("INPUT amount"))
                .noneMatch(r -> r.contains("LOP day(s)") && r.startsWith("5"));
        assertThat(summary.stream().mapToLong(PayrollRunController.ProblemCount::employees).sum())
                .as("40 + 7 + 1 + 1 (second reason of the last error)").isEqualTo(49L);
    }

    @Test
    void noErrorsGivesNoSummary() {
        assertThat(PayrollRunController.summariseProblems(List.of(line("OK", null), line("WARNING", "1 LOP day(s)")))).isEmpty();
    }
}
