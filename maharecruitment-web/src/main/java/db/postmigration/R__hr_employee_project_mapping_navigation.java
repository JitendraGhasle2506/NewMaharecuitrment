package db.postmigration;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;

public class R__hr_employee_project_mapping_navigation extends BaseJavaMigration {

    private static final String ROLE_HR = "ROLE_HR";
    private static final String MENU_NAME = "Employee Project Mapping";
    private static final String MENU_URL = "/hr/employee-project-mappings";
    private static final String MENU_ICON = "fa-solid fa-diagram-project";

    @Override
    public void migrate(Context context) {
        Connection connection = context.getConnection();
        if (!tableExists(connection, "roles")
                || !tableExists(connection, "mst_menu")
                || !tableExists(connection, "sub_menu_mst")
                || !tableExists(connection, "sub_menu_role")
                || !tableExists(connection, "menu_role")) {
            return;
        }
        JdbcTemplate jdbc = new JdbcTemplate(new SingleConnectionDataSource(connection, true));
        Long roleId = jdbc.query(
                "select id from roles where upper(name) = upper(?) fetch first 1 row only",
                rs -> rs.next() ? rs.getLong(1) : null,
                ROLE_HR);
        if (roleId == null) {
            return;
        }

        Long parent = jdbc.query("""
                select menu_id from mst_menu
                where lower(trim(menu_name_english)) in ('employee services', 'employee service')
                order by is_active desc, menu_id limit 1
                """, rs -> rs.next() ? rs.getLong(1) : null);
        if (parent == null) {
            parent = jdbc.queryForObject("""
                    insert into mst_menu (menu_name_english, menu_name_marathi, is_active, icon, url, is_sub_menu)
                    values ('Employee Services', 'Employee Services', 'Y', 'fa-solid fa-users', '#', 0)
                    returning menu_id
                    """, Long.class);
        } else {
            jdbc.update("update mst_menu set is_active = 'Y', is_sub_menu = 0 where menu_id = ?", parent);
        }
        jdbc.update("""
                insert into menu_role (menu_id, id)
                select menu_id, ? from mst_menu m where menu_id = ?
                  and not exists (select 1 from menu_role x where x.menu_id = m.menu_id and x.id = ?)
                """, roleId, parent, roleId);

        int updated = jdbc.update("""
                update sub_menu_mst set menu_id = ?, sub_menu_name_english = ?, icon = ?, is_active = 'Y'
                where url = ?
                """, parent, MENU_NAME, MENU_ICON, MENU_URL);
        if (updated == 0) {
            jdbc.update("""
                    insert into sub_menu_mst (sub_menu_id, sub_menu_name_english, sub_menu_name_marathi,
                                              url, icon, display_order, is_active, menu_id)
                    select nextval('mstsubmenu_seq'), ?, ?, ?, ?, coalesce(max(display_order), 0) + 1, 'Y', ?
                    from sub_menu_mst where menu_id = ?
                    """, MENU_NAME, MENU_NAME, MENU_URL, MENU_ICON, parent, parent);
        }
        jdbc.update("""
                insert into sub_menu_role (sub_menu_id, id)
                select s.sub_menu_id, ? from sub_menu_mst s where s.url = ?
                  and not exists (select 1 from sub_menu_role x where x.sub_menu_id = s.sub_menu_id and x.id = ?)
                """, roleId, MENU_URL, roleId);

        // Preserve any other roles assigned to the old standalone link.
        jdbc.update("""
                delete from menu_role where id = ? and menu_id in
                    (select menu_id from mst_menu where lower(url) = lower(?) and is_sub_menu = 1)
                """, roleId, MENU_URL);
        jdbc.update("""
                delete from mst_menu m where lower(m.url) = lower(?) and m.is_sub_menu = 1
                  and not exists (select 1 from menu_role r where r.menu_id = m.menu_id)
                  and not exists (select 1 from sub_menu_mst s where s.menu_id = m.menu_id)
                """, MENU_URL);
    }

    @Override
    public Integer getChecksum() {
        return 1;
    }
    private boolean tableExists(Connection connection, String tableName) {
        try (ResultSet result = connection.getMetaData().getTables(null, null, tableName, null)) {
            if (result.next()) {
                return true;
            }
        } catch (SQLException ex) {
            return false;
        }
        try (Statement statement = connection.createStatement();
                ResultSet result = statement.executeQuery(
                        "select 1 from information_schema.tables where lower(table_name) = lower('"
                                + tableName + "')")) {
            return result.next();
        } catch (SQLException ex) {
            return false;
        }
    }
}
