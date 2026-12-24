package db.postmigration;

import java.sql.Statement;

import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;

/** Removes the duplicate top-level "Employee Relieving" menu once seeded by V197; Employee Services already lists it. */
public class V198__remove_duplicate_relieving_menu extends BaseJavaMigration {

    @Override
    public void migrate(Context context) throws Exception {
        try (Statement sql = context.getConnection().createStatement()) {
            String target = "select menu_id from mst_menu where upper(url) = upper('/hr/relieving') "
                    + "and menu_name_english = 'Employee Relieving' "
                    + "and not exists (select 1 from sub_menu_mst s where s.menu_id = mst_menu.menu_id)";
            sql.execute("delete from menu_role where menu_id in (" + target + ")");
            sql.execute("delete from mst_menu where menu_id in (" + target + ")");
        }
    }
}
