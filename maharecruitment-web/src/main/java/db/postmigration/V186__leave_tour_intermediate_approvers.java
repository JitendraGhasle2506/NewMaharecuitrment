package db.postmigration;

import java.sql.Statement;

import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;

public class V186__leave_tour_intermediate_approvers extends BaseJavaMigration {

    @Override
    public void migrate(Context context) throws Exception {
        try (Statement statement = context.getConnection().createStatement()) {
            statement.execute("""
                    alter table leave_application add column if not exists remaining_intermediate_approvers text
                    """);
            statement.execute("""
                    alter table tour_application add column if not exists remaining_intermediate_approvers text
                    """);
        }
    }
}
