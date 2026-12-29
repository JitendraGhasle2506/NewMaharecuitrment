package db.postmigration;

import java.sql.Statement;
import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;

/** Adds an HR-only agency-filtered leave approval report without changing the agency menu. */
public class V201__hr_leave_approval_report_menu extends BaseJavaMigration {
    @Override
    public void migrate(Context context) throws Exception {
        try (Statement sql = context.getConnection().createStatement()) {
            sql.execute("""
                    insert into mst_menu (menu_name_english, menu_name_marathi, is_active, icon, url, is_sub_menu)
                    select 'Leave Approval Report (Agency-wise)', '\u0930\u091c\u093e \u092e\u0902\u091c\u0941\u0930\u0940 \u0905\u0939\u0935\u093e\u0932', 'Y', 'fa-solid fa-file-circle-check',
                           '/hr/leave-approval-report', 1
                    where not exists (select 1 from mst_menu where url = '/hr/leave-approval-report')
                    """);
            sql.execute("""
                    insert into menu_role (menu_id, id)
                    select m.menu_id, r.id from mst_menu m cross join roles r
                    where m.url = '/hr/leave-approval-report' and upper(trim(r.name)) = 'ROLE_HR'
                      and not exists (select 1 from menu_role x where x.menu_id = m.menu_id and x.id = r.id)
                    """);
        }
    }
}
