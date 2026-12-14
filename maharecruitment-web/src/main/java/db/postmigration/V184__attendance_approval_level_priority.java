package db.postmigration;

import java.sql.Statement;

import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;

public class V184__attendance_approval_level_priority extends BaseJavaMigration {

    @Override
    public void migrate(Context context) throws Exception {
        try (Statement statement = context.getConnection().createStatement()) {
            statement.execute("lock table attendance_approval_authority in share row exclusive mode");
            // Existing chains assigned level 1 to the first approver. Reverse the numbering to keep the same sequence.
            statement.execute("""
                    with previous as (
                        delete from attendance_approval_authority
                        returning employee_id, approval_level, approver_user_id
                    ), ranked as (
                        select employee_id, approver_user_id,
                               cast(row_number() over (partition by employee_id order by approval_level desc) as integer)
                                   as priority_level
                        from previous
                    )
                    insert into attendance_approval_authority (employee_id, approval_level, approver_user_id, stage_name)
                    select employee_id, priority_level, approver_user_id, cast(priority_level as varchar)
                    from ranked
                    """);
        }
    }
}
