package db.postmigration;

import java.sql.Statement;

import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;

public class V181__department_invoice_billing_history extends BaseJavaMigration {

    @Override
    public void migrate(Context context) throws Exception {
        try (Statement statement = context.getConnection().createStatement()) {
            statement.execute("""
                    create table if not exists invoice_department_billing_history (
                        history_id bigint generated always as identity primary key,
                        department_id bigint not null,
                        action varchar(10) not null,
                        old_gstin varchar(15),
                        old_billing_address varchar(2000),
                        new_gstin varchar(15),
                        new_billing_address varchar(2000) not null,
                        changed_by varchar(255) not null,
                        changed_on timestamp not null
                    )
                    """);
            statement.execute("""
                    create index if not exists invoice_department_billing_history_department_id_history_id_idx
                    on invoice_department_billing_history (department_id, history_id desc)
                    """);
            statement.execute("""
                    create or replace function record_department_billing_history() returns trigger
                    language plpgsql as $$
                    begin
                        if tg_op = 'INSERT' then
                            insert into invoice_department_billing_history
                                (department_id, action, new_gstin, new_billing_address, changed_by, changed_on)
                            values (new.department_id, 'Created', new.gstin, new.billing_address,
                                    new.updated_by, new.updated_on);
                        elsif (old.gstin, old.billing_address) is distinct from (new.gstin, new.billing_address) then
                            insert into invoice_department_billing_history
                                (department_id, action, old_gstin, old_billing_address, new_gstin,
                                 new_billing_address, changed_by, changed_on)
                            values (new.department_id, 'Updated', old.gstin, old.billing_address, new.gstin,
                                    new.billing_address, new.updated_by, new.updated_on);
                        end if;
                        return new;
                    end;
                    $$
                    """);
            statement.execute("""
                    drop trigger if exists department_billing_history on invoice_department_billing_master
                    """);
            statement.execute("""
                    create trigger department_billing_history
                    after insert or update on invoice_department_billing_master
                    for each row execute function record_department_billing_history()
                    """);
        }
    }
}
