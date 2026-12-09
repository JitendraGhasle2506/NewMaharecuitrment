package db.postmigration;

import java.sql.Statement;

import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;

/** Records which tax invoice was generated from an approved proforma invoice. */
public class V168__proforma_invoice_tax_invoice_link extends BaseJavaMigration {

    @Override
    public void migrate(Context context) throws Exception {
        try (Statement statement = context.getConnection().createStatement()) {
            statement.execute("alter table employee_proforma_invoice add column if not exists tax_invoice_id bigint");
        }
    }
}
