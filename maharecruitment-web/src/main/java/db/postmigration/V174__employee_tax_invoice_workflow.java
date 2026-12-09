package db.postmigration;

import java.sql.Statement;

import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;

/**
 * Tax invoices now go through generate, review and approve like proforma invoices. Invoices that already exist
 * count as approved; new ones start as pending review.
 */
public class V174__employee_tax_invoice_workflow extends BaseJavaMigration {

    @Override
    public void migrate(Context context) throws Exception {
        try (Statement statement = context.getConnection().createStatement()) {
            statement.execute("alter table employee_tax_invoice add column if not exists status varchar(20) not null default 'APPROVED'");
            statement.execute("alter table employee_tax_invoice add column if not exists last_remark varchar(1000)");
            statement.execute("create index if not exists idx_emp_tax_invoice_status on employee_tax_invoice (status)");
            statement.execute("""
                    create table if not exists employee_tax_invoice_action (
                        id bigserial primary key,
                        employee_tax_invoice_id bigint not null references employee_tax_invoice (id),
                        action varchar(30) not null,
                        to_status varchar(20) not null,
                        actor varchar(150) not null,
                        actor_level integer,
                        remark varchar(1000),
                        acted_on timestamp not null default current_timestamp
                    )""");
            statement.execute("create index if not exists idx_emp_tax_invoice_action_invoice on employee_tax_invoice_action (employee_tax_invoice_id)");
        }
    }
}
