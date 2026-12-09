package db.postmigration;

import java.sql.Statement;

import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;

/**
 * Adds the "Finance Management" sidebar menu with "Proforma Invoices" and, below it, "Tax Invoice". The old
 * stand-alone Proforma Invoices link and any "External Invoice" entry are replaced; their roles carry over, and
 * auditors always get both screens.
 */
public class V175__finance_management_menu extends BaseJavaMigration {

    @Override
    public void migrate(Context context) throws Exception {
        try (Statement statement = context.getConnection().createStatement()) {
            // Remember who could see the old entries before they are replaced.
            statement.execute("""
                    create temporary table finance_menu_roles (id bigint primary key) on commit drop
                    """);
            statement.execute("""
                    insert into finance_menu_roles (id)
                    select r.id from roles r where upper(r.name) = 'ROLE_AUDITOR'
                    """);
            statement.execute("""
                    insert into finance_menu_roles (id)
                    select distinct x.id from (
                        select mr.id from menu_role mr join mst_menu m on m.menu_id = mr.menu_id
                        where m.url = '/invoice/proforma'
                        union
                        select sr.id from sub_menu_role sr join sub_menu_mst s on s.sub_menu_id = sr.sub_menu_id
                        where upper(s.sub_menu_name_english) = 'EXTERNAL INVOICE'
                    ) x
                    on conflict do nothing
                    """);
            statement.execute("""
                    delete from sub_menu_role where sub_menu_id in (
                        select sub_menu_id from sub_menu_mst where upper(sub_menu_name_english) = 'EXTERNAL INVOICE')
                    """);
            statement.execute("delete from sub_menu_mst where upper(sub_menu_name_english) = 'EXTERNAL INVOICE'");
            statement.execute("delete from menu_role where menu_id in (select menu_id from mst_menu where url = '/invoice/proforma')");
            statement.execute("delete from mst_menu where url = '/invoice/proforma'");

            statement.execute("""
                    insert into mst_menu (menu_name_english, menu_name_marathi, is_active, icon, url, is_sub_menu)
                    select 'Finance Management', 'Finance Management', 'Y', 'fa-solid fa-indian-rupee-sign', '#', 0
                    where not exists (select 1 from mst_menu where menu_name_english = 'Finance Management')
                    """);
            statement.execute("""
                    insert into menu_role (menu_id, id)
                    select m.menu_id, f.id from mst_menu m cross join finance_menu_roles f
                    where m.menu_name_english = 'Finance Management'
                      and not exists (select 1 from menu_role mr where mr.menu_id = m.menu_id and mr.id = f.id)
                    """);
            // Inserted in this order so Proforma Invoices is listed above Tax Invoice.
            insertSubMenu(statement, "Proforma Invoices", "/invoice/proforma", "fa-solid fa-file-invoice");
            insertSubMenu(statement, "Tax Invoice", "/invoice/tax-invoices/generate/invoices",
                    "fa-solid fa-file-invoice-dollar");
        }
    }

    private static void insertSubMenu(Statement statement, String name, String url, String icon) throws Exception {
        statement.execute("""
                insert into sub_menu_mst (sub_menu_id, sub_menu_name_english, sub_menu_name_marathi, url, icon,
                                          is_active, menu_id)
                select nextval('mstsubmenu_seq'), '%s', '%s', '%s', '%s', 'Y', m.menu_id
                from mst_menu m
                where m.menu_name_english = 'Finance Management'
                  and not exists (select 1 from sub_menu_mst x where x.menu_id = m.menu_id and x.url = '%s')
                """.formatted(name, name, url, icon, url));
        statement.execute("""
                insert into sub_menu_role (sub_menu_id, id)
                select s.sub_menu_id, f.id
                from sub_menu_mst s join mst_menu m on m.menu_id = s.menu_id
                cross join finance_menu_roles f
                where m.menu_name_english = 'Finance Management' and s.url = '%s'
                  and not exists (select 1 from sub_menu_role x where x.sub_menu_id = s.sub_menu_id and x.id = f.id)
                """.formatted(url));
    }
}
