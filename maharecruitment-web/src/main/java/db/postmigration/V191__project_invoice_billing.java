package db.postmigration;

import java.sql.Statement;

import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;

public class V191__project_invoice_billing extends BaseJavaMigration {

    @Override
    public void migrate(Context context) throws Exception {
        try (Statement statement = context.getConnection().createStatement()) {
            statement.execute("""
                    create table if not exists invoice_project_billing (
                        revision_id bigserial primary key,
                        project_id bigint not null references project_mst(project_id),
                        department_id bigint not null references department_mst(department_id),
                        bill_name varchar(200) not null,
                        billing_address varchar(2000) not null,
                        tan varchar(10),
                        gstin varchar(15),
                        updated_by varchar(255) not null,
                        updated_on timestamp not null default current_timestamp
                    )
                    """);
            statement.execute("create index if not exists idx_project_billing on invoice_project_billing(project_id, department_id, revision_id desc)");
            statement.execute("alter table department_tax_invoice add column if not exists client_tan varchar(10)");
            statement.execute("alter table department_tax_invoice alter column billing_address type varchar(2000)");
        }
    }
}
