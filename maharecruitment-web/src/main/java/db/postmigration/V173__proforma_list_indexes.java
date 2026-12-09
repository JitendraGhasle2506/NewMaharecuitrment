package db.postmigration;

import java.sql.Statement;

import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;

/** Indexes for the proforma invoice list, its filters and download. */
public class V173__proforma_list_indexes extends BaseJavaMigration {

    @Override
    public void migrate(Context context) throws Exception {
        try (Statement statement = context.getConnection().createStatement()) {
            statement.execute("create index if not exists idx_epi_owner_action on employee_proforma_invoice "
                    + "(generated_by, last_action_on desc, id desc)");
            statement.execute("create index if not exists idx_epi_status_action on employee_proforma_invoice "
                    + "(status, last_action_on desc, id desc)");
            statement.execute("create index if not exists idx_epi_pi_date on employee_proforma_invoice (pi_date)");
        }
    }
}
