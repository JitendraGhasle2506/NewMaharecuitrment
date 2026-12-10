package db.postmigration;

import java.sql.Statement;

import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;

public class V177__invoice_igst_amounts extends BaseJavaMigration {
    @Override
    public void migrate(Context context) throws Exception {
        try (Statement statement = context.getConnection().createStatement()) {
            statement.execute("""
                    alter table department_tax_invoice
                        add column if not exists igst_rate numeric(8,4),
                        add column if not exists igst_amount numeric(14,2)
                    """);
        }
    }
}
