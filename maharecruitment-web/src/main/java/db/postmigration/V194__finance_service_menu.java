package db.postmigration;

import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;

public class V194__finance_service_menu extends BaseJavaMigration {
    @Override
    public void migrate(Context context) throws Exception {
        try (var sql = context.getConnection().createStatement()) {
            sql.execute("""
                    insert into mst_menu (menu_name_english, menu_name_marathi, is_active, icon, url, is_sub_menu)
                    select 'Finance Service', 'Finance Service', 'Y', 'fa-solid fa-indian-rupee-sign', '#', 0
                    where not exists (select 1 from mst_menu where menu_name_english = 'Finance Service')
                    """);
            sql.execute("""
                    insert into menu_role (menu_id, id)
                    select m.menu_id, r.id from mst_menu m cross join roles r
                    where m.menu_name_english = 'Finance Service' and upper(trim(r.name)) = 'ROLE_FINANCE'
                      and not exists (select 1 from menu_role x where x.menu_id = m.menu_id and x.id = r.id)
                    """);
            sql.execute("""
                    insert into sub_menu_mst (sub_menu_id, sub_menu_name_english, sub_menu_name_marathi,
                                              url, icon, display_order, is_active, menu_id)
                    select nextval('mstsubmenu_seq'), item.label, item.label, item.url, item.icon, item.position, 'Y', m.menu_id
                    from mst_menu m cross join (values
                        ('Department Payments', '/auditor/department/payment/list', 'fa-solid fa-receipt', 1),
                        ('Proforma Invoices', '/invoice/proforma', 'fa-solid fa-file-invoice', 2),
                        ('Tax Invoice', '/invoice/tax-invoices/generate/invoices', 'fa-solid fa-file-invoice-dollar', 3),
                        ('Department Billing Master', '/auditor/department-billing-master', 'fa-solid fa-building', 4),
                        ('GST Master', '/auditor/gst-master', 'fa-solid fa-percent', 5),
                        ('Level settings', '/invoice/proforma/settings', 'fa-solid fa-sliders', 6)
                    ) as item(label, url, icon, position)
                    where m.menu_name_english = 'Finance Service'
                      and not exists (select 1 from sub_menu_mst x where x.menu_id = m.menu_id and x.url = item.url)
                    """);
            sql.execute("""
                    insert into sub_menu_role (sub_menu_id, id)
                    select s.sub_menu_id, r.id from sub_menu_mst s join mst_menu m on m.menu_id = s.menu_id
                    cross join roles r
                    where m.menu_name_english = 'Finance Service' and upper(trim(r.name)) = 'ROLE_FINANCE'
                      and s.url in ('/auditor/department/payment/list', '/invoice/proforma',
                          '/invoice/tax-invoices/generate/invoices', '/auditor/department-billing-master',
                          '/auditor/gst-master', '/invoice/proforma/settings')
                      and not exists (select 1 from sub_menu_role x where x.sub_menu_id = s.sub_menu_id and x.id = r.id)
                    """);
        }
    }
}
