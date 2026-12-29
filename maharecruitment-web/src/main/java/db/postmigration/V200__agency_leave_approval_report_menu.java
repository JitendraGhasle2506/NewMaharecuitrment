package db.postmigration;

import java.sql.Statement;
import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;

/** Adds a dedicated agency-only sidebar entry for the consolidated leave report. */
public class V200__agency_leave_approval_report_menu extends BaseJavaMigration {
    @Override
    public void migrate(Context context) throws Exception {
        try (Statement sql = context.getConnection().createStatement()) {
            sql.execute("""
                    insert into mst_menu (menu_name_english, menu_name_marathi, is_active, icon, url, is_sub_menu)
                    select 'Leave Approval Report', 'रजा मंजुरी अहवाल', 'Y', 'fa-solid fa-file-circle-check',
                           '/agency/leave-approval-report', 1
                    where not exists (select 1 from mst_menu where url = '/agency/leave-approval-report')
                    """);
            sql.execute("""
                    insert into menu_role (menu_id, id)
                    select m.menu_id, r.id from mst_menu m cross join roles r
                    where m.url = '/agency/leave-approval-report' and upper(trim(r.name)) = 'ROLE_AGENCY'
                      and not exists (select 1 from menu_role x where x.menu_id = m.menu_id and x.id = r.id)
                    """);
        }
    }
}
