package db.postmigration;

import java.sql.Statement;

import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;

public class V166__employee_previous_designation extends BaseJavaMigration {

    @Override
    public void migrate(Context context) throws Exception {
        try (Statement statement = context.getConnection().createStatement()) {
            statement.execute("alter table if exists employee_master add column if not exists previous_designation_year integer");
            statement.execute("alter table if exists employee_master add column if not exists previous_designation varchar(200)");
        }
    }
}
