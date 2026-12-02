package db.postmigration;

import java.sql.Statement;

import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;

public class V164__mahait_admin_attendance extends BaseJavaMigration {

    @Override
    public void migrate(Context context) throws Exception {
        try (Statement statement = context.getConnection().createStatement()) {
            statement.execute("""
                    insert into roles (name)
                    select 'ROLE_MAHAIT_ADMIN'
                    where not exists (select 1 from roles where upper(name) = 'ROLE_MAHAIT_ADMIN')
                    """);
            statement.execute("""
                    insert into mst_menu (menu_name_english, menu_name_marathi, is_active, icon, url, is_sub_menu)
                    select 'MahaIT Attendance Report', 'MahaIT Attendance Report', 'Y',
                           'fa-solid fa-calendar-check', '/mahait-admin/attendance-report', 1
                    where not exists (select 1 from mst_menu where url = '/mahait-admin/attendance-report')
                    """);
            statement.execute("""
                    insert into menu_role (menu_id, id)
                    select m.menu_id, r.id
                    from mst_menu m
                    join roles r on upper(r.name) = 'ROLE_MAHAIT_ADMIN'
                    where m.url = '/mahait-admin/attendance-report'
                      and not exists (select 1 from menu_role mr where mr.menu_id = m.menu_id and mr.id = r.id)
                    """);
        }
    }
}
