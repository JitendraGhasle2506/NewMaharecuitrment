package db.postmigration;

import java.sql.Statement;

import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;

public class V165__mahait_admin_dashboard_menu extends BaseJavaMigration {

    @Override
    public void migrate(Context context) throws Exception {
        try (Statement statement = context.getConnection().createStatement()) {
            statement.execute("""
                    insert into mst_menu (menu_name_english, menu_name_marathi, is_active, icon, url, is_sub_menu)
                    select 'MahaIT Attendance Dashboard', 'MahaIT Attendance Dashboard', 'Y',
                           'fa-solid fa-gauge', '/mahait-admin/dashboard', 1
                    where not exists (select 1 from mst_menu where url = '/mahait-admin/dashboard')
                    """);
            statement.execute("""
                    insert into menu_role (menu_id, id)
                    select m.menu_id, r.id
                    from mst_menu m
                    join roles r on upper(r.name) = 'ROLE_MAHAIT_ADMIN'
                    where m.url = '/mahait-admin/dashboard'
                      and not exists (select 1 from menu_role mr where mr.menu_id = m.menu_id and mr.id = r.id)
                    """);
        }
    }
}
