package db.postmigration;

import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;

/** Adds "Infra Asset Report" as a submenu of "Reports & MIS" for HR. Skipped when that parent menu does not exist. */
public class R__hr_infra_asset_report_navigation extends BaseJavaMigration {

    private static final String PARENT_NAME = "Reports & MIS";
    private static final String NAME = "Infra Asset Report";
    private static final String URL = "/hr/reports/infra-assets";
    private static final String ICON = "fa-solid fa-laptop-code";
    private static final String ROLE_HR = "ROLE_HR";

    @Override
    public void migrate(Context context) {
        JdbcTemplate jdbc = new JdbcTemplate(new SingleConnectionDataSource(context.getConnection(), true));
        if (!tableExists(jdbc, "mst_menu") || !tableExists(jdbc, "sub_menu_mst") || !tableExists(jdbc, "sub_menu_role")
                || !tableExists(jdbc, "roles")) {
            return;
        }
        Long roleId = jdbc.query("select id from roles where upper(name) = upper(?) fetch first 1 row only",
                rs -> rs.next() ? rs.getLong(1) : null, ROLE_HR);
        Long parentId = jdbc.query(
                "select menu_id from mst_menu where upper(trim(menu_name_english)) = upper(?) "
                        + "and coalesce(is_sub_menu, 0) = 0 order by menu_id fetch first 1 row only",
                rs -> rs.next() ? rs.getLong(1) : null, PARENT_NAME);
        if (roleId == null || parentId == null) {
            return;
        }
        Long subMenuId = jdbc.query("select sub_menu_id from sub_menu_mst where upper(url) = upper(?) "
                + "fetch first 1 row only", rs -> rs.next() ? rs.getLong(1) : null, URL);
        if (subMenuId == null) {
            jdbc.update("insert into sub_menu_mst (sub_menu_id, sub_menu_name_english, sub_menu_name_marathi, url, "
                    + "icon, is_active, menu_id) values (nextval('mstsubmenu_seq'), ?, ?, ?, ?, 'Y', ?)",
                    NAME, NAME, URL, ICON, parentId);
            subMenuId = jdbc.query("select sub_menu_id from sub_menu_mst where upper(url) = upper(?) "
                    + "fetch first 1 row only", rs -> rs.next() ? rs.getLong(1) : null, URL);
        } else {
            jdbc.update("update sub_menu_mst set sub_menu_name_english = ?, sub_menu_name_marathi = ?, icon = ?, "
                    + "is_active = 'Y', menu_id = ? where sub_menu_id = ?", NAME, NAME, ICON, parentId, subMenuId);
        }
        Integer linked = jdbc.queryForObject("select count(*) from sub_menu_role where sub_menu_id = ? and id = ?",
                Integer.class, subMenuId, roleId);
        if (linked != null && linked == 0) {
            jdbc.update("insert into sub_menu_role (sub_menu_id, id) values (?, ?)", subMenuId, roleId);
        }
    }

    private static boolean tableExists(JdbcTemplate jdbc, String table) {
        Integer count = jdbc.queryForObject(
                "select count(*) from information_schema.tables where lower(table_name) = lower(?)",
                Integer.class, table);
        return count != null && count > 0;
    }
}
