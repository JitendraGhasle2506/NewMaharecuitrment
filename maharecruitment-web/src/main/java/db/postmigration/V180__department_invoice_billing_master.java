package db.postmigration;

import java.sql.Statement;

import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;

public class V180__department_invoice_billing_master extends BaseJavaMigration {

    @Override
    public void migrate(Context context) throws Exception {
        try (Statement statement = context.getConnection().createStatement()) {
            statement.execute("""
                    create table if not exists invoice_department_billing_master (
                        department_id bigint primary key references department_mst (department_id),
                        gstin varchar(15),
                        billing_address varchar(2000) not null,
                        updated_by varchar(255) not null,
                        updated_on timestamp not null default current_timestamp
                    )
                    """);
            statement.execute("""
                    insert into sub_menu_mst (sub_menu_id, sub_menu_name_english, sub_menu_name_marathi,
                                              url, icon, is_active, menu_id)
                    select nextval('mstsubmenu_seq'), 'Department Billing Master', 'Department Billing Master',
                           '/auditor/department-billing-master', 'fa-solid fa-building', 'Y', m.menu_id
                    from mst_menu m
                    where m.menu_name_english = 'Finance Management'
                      and not exists (select 1 from sub_menu_mst s where s.menu_id = m.menu_id
                                      and s.url = '/auditor/department-billing-master')
                    """);
            statement.execute("""
                    insert into sub_menu_role (sub_menu_id, id)
                    select s.sub_menu_id, r.id
                    from sub_menu_mst s cross join roles r
                    where s.url = '/auditor/department-billing-master' and upper(r.name) = 'ROLE_AUDITOR'
                      and not exists (select 1 from sub_menu_role sr where sr.sub_menu_id = s.sub_menu_id
                                      and sr.id = r.id)
                    """);
        }
    }
}
