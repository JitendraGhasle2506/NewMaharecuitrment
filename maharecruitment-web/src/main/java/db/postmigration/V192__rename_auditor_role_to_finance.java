package db.postmigration;

import java.sql.SQLException;

import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;

public class V192__rename_auditor_role_to_finance extends BaseJavaMigration {
    @Override
    public void migrate(Context context) throws SQLException {
        try (var statement = context.getConnection().createStatement()) {
            // Preserve the role ID and all existing user and menu associations.
            try (var roles = statement.executeQuery("""
                    select count(*) from roles
                    where upper(trim(name)) in ('ROLE_AUDITOR', 'ROLE_FINANCE')
                    """)) {
                if (roles.next() && roles.getInt(1) > 1) {
                    throw new SQLException("Conflicting Auditor and Finance roles require manual reconciliation");
                }
            }
            statement.executeUpdate("""
                    update roles set name = 'ROLE_FINANCE'
                    where upper(trim(name)) = 'ROLE_AUDITOR'
                    """);
        }
    }
}
