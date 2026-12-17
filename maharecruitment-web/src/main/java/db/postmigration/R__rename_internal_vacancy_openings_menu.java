package db.postmigration;

import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;

/** Renames the sidebar entry "Internal Vacancy Openings" to "Manpower Requisition" (menu and submenu rows). */
public class R__rename_internal_vacancy_openings_menu extends BaseJavaMigration {

    private static final String OLD_NAME = "Internal Vacancy Openings";
    private static final String NEW_NAME = "Manpower Requisition";

    @Override
    public void migrate(Context context) {
        JdbcTemplate jdbc = new JdbcTemplate(new SingleConnectionDataSource(context.getConnection(), true));
        if (tableExists(jdbc, "mst_menu")) {
            jdbc.update("update mst_menu set menu_name_english = ?, menu_name_marathi = ? "
                    + "where upper(trim(menu_name_english)) = upper(?)", NEW_NAME, NEW_NAME, OLD_NAME);
        }
        if (tableExists(jdbc, "sub_menu_mst")) {
            jdbc.update("update sub_menu_mst set sub_menu_name_english = ?, sub_menu_name_marathi = ? "
                    + "where upper(trim(sub_menu_name_english)) = upper(?)", NEW_NAME, NEW_NAME, OLD_NAME);
        }
    }

    private static boolean tableExists(JdbcTemplate jdbc, String table) {
        Integer count = jdbc.queryForObject(
                "select count(*) from information_schema.tables where lower(table_name) = lower(?)",
                Integer.class, table);
        return count != null && count > 0;
    }
}
