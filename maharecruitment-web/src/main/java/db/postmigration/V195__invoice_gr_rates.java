package db.postmigration;

import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;

public class V195__invoice_gr_rates extends BaseJavaMigration {
    @Override
    public void migrate(Context context) throws Exception {
        try (var sql = context.getConnection().createStatement()) {
            sql.execute("""
                    create table if not exists invoice_gr_config (
                        id smallint primary key check (id = 1),
                        salary_pct numeric(7,4) not null check (salary_pct > 0 and salary_pct <= 100),
                        agency_pct numeric(7,4) not null check (agency_pct between 0 and 100),
                        mahait_pct numeric(7,4) not null check (mahait_pct between 0 and 100),
                        gst_pct numeric(6,3) not null check (gst_pct between 0 and 100),
                        rounding_scale smallint not null check (rounding_scale between 0 and 2),
                        rounding_mode varchar(16) not null check (rounding_mode in
                            ('UP','DOWN','CEILING','FLOOR','HALF_UP','HALF_DOWN','HALF_EVEN'))
                    )
                    """);
            sql.execute("""
                    insert into invoice_gr_config
                        (id, salary_pct, agency_pct, mahait_pct, gst_pct, rounding_scale, rounding_mode)
                    select 1,80,20,10,18,0,'HALF_UP'
                    where not exists (select 1 from invoice_gr_config where id = 1)
                    """);
            sql.execute("""
                    create table if not exists designation_approved_gr_rate (
                        rate_id bigint primary key references manpower_designation_rate(rate_id),
                        approved_rate numeric(14,2) not null check (approved_rate > 0),
                        use_override boolean not null default false
                    )
                    """);
        }
    }
}
