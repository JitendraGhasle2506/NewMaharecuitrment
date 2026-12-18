package com.maharecruitment.gov.in.payroll.service;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;

import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;

class PayrollSchemaRunnerTest {
    @Test
    void startupOnlyChecksLegacyConstraints() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);

        new PayrollSchemaRunner(jdbc).run(null);

        verify(jdbc).execute(any(ConnectionCallback.class));
        verify(jdbc).execute("alter table payroll_run drop constraint if exists payroll_run_status_check");
        verifyNoMoreInteractions(jdbc);
    }
}
