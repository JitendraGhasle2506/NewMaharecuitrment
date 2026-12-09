package db.postmigration;

import java.sql.Statement;

import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;

/** Which proforma workflow step (generate, review, approve) each auditor level performs; editable by Level 1. */
public class V169__proforma_level_stage extends BaseJavaMigration {

    @Override
    public void migrate(Context context) throws Exception {
        try (Statement statement = context.getConnection().createStatement()) {
            statement.execute("""
                    create table if not exists proforma_level_stage (
                        level_no integer primary key,
                        stage varchar(20) not null,
                        updated_by varchar(255),
                        updated_on timestamp,
                        constraint chk_proforma_level_stage check (stage in ('GENERATE', 'REVIEW', 'APPROVE', 'NONE'))
                    )
                    """);
            statement.execute("""
                    insert into proforma_level_stage (level_no, stage) values
                        (1, 'APPROVE'), (2, 'REVIEW'), (3, 'GENERATE'), (4, 'GENERATE'), (5, 'GENERATE')
                    on conflict (level_no) do nothing
                    """);
        }
    }
}
