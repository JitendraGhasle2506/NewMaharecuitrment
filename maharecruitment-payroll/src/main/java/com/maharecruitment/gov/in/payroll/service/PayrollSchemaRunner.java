package com.maharecruitment.gov.in.payroll.service;

import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
@Order(200)
public class PayrollSchemaRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(PayrollSchemaRunner.class);
    private final JdbcTemplate jdbcTemplate;

    public PayrollSchemaRunner(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public void run(ApplicationArguments args) {
        try {
            dropOneRunPerMonthConstraint();
        } catch (RuntimeException ex) {
            log.warn("Could not drop the old one-run-per-month constraint of payroll_run: {}", ex.getMessage());
        }
        try {
            // Hibernate once generated a CHECK on status listing the old values only; CANCELLED would be refused
            jdbcTemplate.execute("alter table payroll_run drop constraint if exists payroll_run_status_check");
        } catch (RuntimeException ex) {
            log.warn("Could not drop the old status check of payroll_run: {}", ex.getMessage());
        }
    }

    /**
     * Earlier versions allowed one payroll run per month through a unique constraint. Regular, supplementary and
     * arrears bills of the same month now live side by side, so that constraint is removed when found.
     */
    private void dropOneRunPerMonthConstraint() {
        java.util.Set<String> names = new java.util.HashSet<>();
        jdbcTemplate.execute((java.sql.Connection connection) -> {
            java.util.Map<String, java.util.Set<String>> columnsByIndex = new java.util.HashMap<>();
            for (String table : List.of("payroll_run", "PAYROLL_RUN")) {
                try (java.sql.ResultSet rs = connection.getMetaData().getIndexInfo(null, null, table, true, false)) {
                    while (rs.next()) {
                        String name = rs.getString("INDEX_NAME");
                        String column = rs.getString("COLUMN_NAME");
                        if (name != null && column != null) {
                            columnsByIndex.computeIfAbsent(name, k -> new java.util.HashSet<>()).add(column.toLowerCase());
                        }
                    }
                }
            }
            columnsByIndex.forEach((name, columns) -> {
                if (columns.equals(java.util.Set.of("year_val", "month_val"))) {
                    names.add(name);
                }
            });
            return null;
        });
        for (String name : names) {
            String quoted = "\"" + name.replace("\"", "") + "\"";
            try {
                jdbcTemplate.execute("alter table payroll_run drop constraint if exists " + quoted);
            } catch (RuntimeException ignored) {
                // not a constraint: it may be a plain unique index
            }
            try {
                jdbcTemplate.execute("drop index if exists " + quoted);
            } catch (RuntimeException ignored) {
                // already gone with the constraint
            }
            log.info("Dropped the one-run-per-month unique index {} of payroll_run", name);
        }
    }
}
