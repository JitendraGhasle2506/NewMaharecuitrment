package db.postmigration;

import java.sql.Statement;

import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;

/** Adds "My Assets" under the Asset Management parent menu (created if missing) for ROLE_EMPLOYEE. */
public class V199__employee_my_assets_menu extends BaseJavaMigration {

    @Override
    public void migrate(Context context) throws Exception {
        try (Statement sql = context.getConnection().createStatement()) {
            sql.execute("""
                    insert into mst_menu (menu_name_english, menu_name_marathi, is_active, icon, url, is_sub_menu)
                    select 'Asset Management', 'Asset Management', 'Y', 'fa-solid fa-laptop', '#', 0
                    where not exists (select 1 from mst_menu where lower(trim(menu_name_english)) = 'asset management')
                    """);
            sql.execute("""
                    insert into menu_role (menu_id, id)
                    select m.menu_id, r.id from mst_menu m cross join roles r
                    where lower(trim(m.menu_name_english)) = 'asset management' and upper(trim(r.name)) = 'ROLE_EMPLOYEE'
                      and not exists (select 1 from menu_role x where x.menu_id = m.menu_id and x.id = r.id)
                    """);
            sql.execute("""
                    insert into sub_menu_mst (sub_menu_id, sub_menu_name_english, sub_menu_name_marathi,
                                              url, icon, display_order, is_active, menu_id)
                    select nextval('mstsubmenu_seq'), 'My Assets', 'My Assets', '/employee/my-assets',
                           'fa-solid fa-laptop',
                           coalesce((select max(s.display_order) from sub_menu_mst s where s.menu_id = m.menu_id), 0) + 1,
                           'Y', m.menu_id
                    from mst_menu m
                    where lower(trim(m.menu_name_english)) = 'asset management'
                      and not exists (select 1 from sub_menu_mst x where x.url = '/employee/my-assets')
                    order by m.menu_id limit 1
                    """);
            sql.execute("""
                    insert into sub_menu_role (sub_menu_id, id)
                    select s.sub_menu_id, r.id from sub_menu_mst s cross join roles r
                    where s.url = '/employee/my-assets' and upper(trim(r.name)) = 'ROLE_EMPLOYEE'
                      and not exists (select 1 from sub_menu_role x where x.sub_menu_id = s.sub_menu_id and x.id = r.id)
                    """);
        }
    }
}
