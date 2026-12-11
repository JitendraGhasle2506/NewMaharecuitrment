package db.postmigration;

import java.sql.Statement;

import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;

public class V180__attendance_reporting_approvers extends BaseJavaMigration {

    @Override
    public void migrate(Context context) throws Exception {
        try (Statement statement = context.getConnection().createStatement()) {
            statement.execute("""
                    alter table employee_reporting_mapping
                        add column if not exists attendance_manager_employee_id bigint,
                        add column if not exists attendance_hod_user_id bigint
                    """);
        }
    }
}
