package db.postmigration;

import java.sql.Statement;

import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;

/** Seeds sidebar menus for the resignation flow: employee (submit) and approvers (V196); HR relieving already has a menu. */
public class V197__resignation_menus extends BaseJavaMigration {

    @Override
    public void migrate(Context context) throws Exception {
        menu(context, "Resignation", "fa-solid fa-person-walking-arrow-right", "/employee/resignation", "'ROLE_EMPLOYEE'");
    }

    private void menu(Context context, String name, String icon, String url, String roles) throws Exception {
        try (Statement sql = context.getConnection().createStatement()) {
            sql.execute("insert into mst_menu (menu_name_english, menu_name_marathi, is_active, icon, url, is_sub_menu) "
                    + "select '" + name + "', '" + name + "', 'Y', '" + icon + "', '" + url + "', 1 "
                    + "where not exists (select 1 from mst_menu where upper(url) = upper('" + url + "'))");
            sql.execute("insert into menu_role (menu_id, id) select m.menu_id, r.id from mst_menu m "
                    + "join roles r on upper(r.name) in (" + roles + ") where upper(m.url) = upper('" + url + "') "
                    + "and not exists (select 1 from menu_role mr where mr.menu_id = m.menu_id and mr.id = r.id)");
        }
    }
}
