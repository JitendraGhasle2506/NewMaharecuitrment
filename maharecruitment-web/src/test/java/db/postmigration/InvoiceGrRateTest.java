package db.postmigration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.math.RoundingMode;
import org.flywaydb.core.api.migration.Context;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

import com.maharecruitment.gov.in.invoice.service.GrRateService;

class InvoiceGrRateTest {
    @Test
    void migrationSeedsSettingsAndValidatesTheEffectiveDesignationRate() throws Exception {
        var source = new DriverManagerDataSource("jdbc:h2:mem:gr;MODE=PostgreSQL;DB_CLOSE_DELAY=-1");
        var jdbc = new JdbcTemplate(source);
        jdbc.execute("create table manpower_designation_master(designation_id bigint, designation_name varchar(100))");
        jdbc.execute("""
                create table manpower_designation_rate(rate_id bigint primary key, designation_id bigint,
                    level_code varchar(20), effective_from date, gross_monthly_ctc numeric(12,2), active_flag char)
                """);
        jdbc.update("insert into manpower_designation_master values(10,'Developer')");
        jdbc.update("insert into manpower_designation_rate values(1,10,'L2',current_date,24199,'Y')");
        try (var connection = source.getConnection()) {
            var context = mock(Context.class);
            when(context.getConnection()).thenReturn(connection);
            new V195__invoice_gr_rates().migrate(context);
        }
        var service = new GrRateService(jdbc);
        var schedule = service.schedule();
        assertThat(schedule.config().gst()).isEqualByComparingTo("18");
        assertThat(service.rows(schedule).getFirst().calculated().rate()).isEqualByComparingTo("33274");
        jdbc.update("insert into designation_approved_gr_rate values(1,33273,true)");
        assertThat(service.rows(service.schedule()).getFirst().approval().override()).isTrue();
        service.save(new GrRateService.Config(new BigDecimal("75"), BigDecimal.TEN,
                new BigDecimal("5"), new BigDecimal("12"), 2, RoundingMode.DOWN));
        try (var connection = source.getConnection()) {
            var context = mock(Context.class);
            when(context.getConnection()).thenReturn(connection);
            new V195__invoice_gr_rates().migrate(context);
        }
        assertThat(service.rows(service.schedule()).getFirst().approval().override()).isTrue();
        assertThat(service.schedule().config().gst()).isEqualByComparingTo("12");
        assertThat(service.schedule().config().mode()).isEqualTo(RoundingMode.DOWN);
        assertThat(schedule.config().gst()).isEqualByComparingTo("18");
    }
}
