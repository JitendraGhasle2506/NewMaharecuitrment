package db.postmigration;

import java.sql.Statement;

import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;

/** Tax invoices are deleted softly, so who deleted what, when and why stays on record. */
public class V176__employee_tax_invoice_delete_log extends BaseJavaMigration {

    @Override
    public void migrate(Context context) throws Exception {
        try (Statement statement = context.getConnection().createStatement()) {
            statement.execute("alter table employee_tax_invoice add column if not exists deleted_on timestamp");
            statement.execute("alter table employee_tax_invoice add column if not exists deleted_by varchar(255)");
            statement.execute("alter table employee_tax_invoice add column if not exists delete_reason varchar(1000)");
            statement.execute("create index if not exists idx_emp_tax_invoice_deleted on employee_tax_invoice (deleted_on)");
        }
    }
}
