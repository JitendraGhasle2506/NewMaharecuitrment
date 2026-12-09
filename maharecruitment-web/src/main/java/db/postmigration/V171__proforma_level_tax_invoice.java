package db.postmigration;

import java.sql.Statement;

import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;

/** Lets Level 1 decide which auditor levels may generate tax invoices (default: all levels, as before). */
public class V171__proforma_level_tax_invoice extends BaseJavaMigration {

    @Override
    public void migrate(Context context) throws Exception {
        try (Statement statement = context.getConnection().createStatement()) {
            statement.execute(
                    "alter table proforma_level_stage add column if not exists tax_invoice_enabled boolean not null default true");
        }
    }
}
