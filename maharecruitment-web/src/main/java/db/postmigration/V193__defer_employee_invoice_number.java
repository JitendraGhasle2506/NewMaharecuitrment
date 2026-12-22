package db.postmigration;

import java.sql.Statement;

import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;

/** Pending invoices have no number. The existing unique constraint still protects issued numbers. */
public class V193__defer_employee_invoice_number extends BaseJavaMigration {

    @Override
    public void migrate(Context context) throws Exception {
        try (Statement statement = context.getConnection().createStatement()) {
            statement.execute("alter table employee_tax_invoice alter column ti_number drop not null");
        }
    }
}
