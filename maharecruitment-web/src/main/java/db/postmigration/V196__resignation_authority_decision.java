package db.postmigration;

import java.sql.Statement;

import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;

/**
 * Adds the reporting-authority decision columns to employee_relieving and seeds the
 * "Resignation Approvals" sidebar menu (roles are maintained afterwards via menu management).
 */
public class V196__resignation_authority_decision extends BaseJavaMigration {

    @Override
    public void migrate(Context context) throws Exception {
        try (Statement sql = context.getConnection().createStatement()) {
            sql.execute("ALTER TABLE employee_relieving ADD COLUMN IF NOT EXISTS approved_last_working_date DATE");
            sql.execute("ALTER TABLE employee_relieving ADD COLUMN IF NOT EXISTS authority_remarks VARCHAR(500)");
            sql.execute("ALTER TABLE employee_relieving ADD COLUMN IF NOT EXISTS authority_user_id BIGINT");
            sql.execute("ALTER TABLE employee_relieving ADD COLUMN IF NOT EXISTS authority_decided_at TIMESTAMP");
            sql.execute("""
                    insert into mst_menu (menu_name_english, menu_name_marathi, is_active, icon, url, is_sub_menu)
                    select 'Resignation Approvals', 'Resignation Approvals', 'Y', 'fa-solid fa-user-minus',
                           '/reporting-manager/resignations', 1
                    where not exists (
                        select 1 from mst_menu where upper(url) = upper('/reporting-manager/resignations'))
                    """);
            sql.execute("""
                    insert into menu_role (menu_id, id)
                    select m.menu_id, r.id
                    from mst_menu m
                    join roles r on upper(r.name) in ('ROLE_HOD', 'ROLE_PM', 'ROLE_STM', 'ROLE_COO', 'ROLE_CTO', 'ROLE_CFO', 'ROLE_MD')
                    where upper(m.url) = upper('/reporting-manager/resignations')
                      and not exists (
                          select 1 from menu_role mr where mr.menu_id = m.menu_id and mr.id = r.id)
                    """);
        }
    }
}
