package db.postmigration;

import java.sql.Statement;

import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;

public class V187__limit_attendance_approval_authority_to_two_levels extends BaseJavaMigration {

    @Override
    public void migrate(Context context) throws Exception {
        try (Statement statement = context.getConnection().createStatement()) {
            statement.execute("lock table attendance_approval_authority in access exclusive mode");
            statement.execute("""
                    create temporary table attendance_approval_levels_to_keep on commit drop as
                    select employee_id, approver_user_id,
                           cast(row_number() over (
                               partition by employee_id order by approval_level asc
                           ) as integer) as approval_level,
                           stage_name
                    from (
                        select employee_id, approver_user_id, approval_level, stage_name,
                               row_number() over (
                                   partition by employee_id order by approval_level desc
                               ) as approval_order,
                               max(approval_level) over (partition by employee_id) as highest_level
                        from attendance_approval_authority
                    ) ranked
                    where highest_level > 2 and approval_order <= 2
                    """);
            statement.execute("""
                    delete from attendance_approval_authority authority
                    using (select distinct employee_id from attendance_approval_levels_to_keep) replacement
                    where authority.employee_id = replacement.employee_id
                    """);
            statement.execute("""
                    insert into attendance_approval_authority
                        (employee_id, approval_level, approver_user_id, stage_name)
                    select employee_id, approval_level, approver_user_id,
                           case when stage_name ~ '^[0-9]+$' then cast(approval_level as varchar)
                                else stage_name end
                    from attendance_approval_levels_to_keep
                    """);
            // safe to re-run: the constraint may already exist (added by hand or by an earlier partial run)
            statement.execute("""
                    do $$
                    begin
                        if not exists (
                            select 1 from pg_constraint
                            where conname = 'chk_attendance_approval_authority_two_levels'
                              and conrelid = 'attendance_approval_authority'::regclass
                        ) then
                            alter table attendance_approval_authority
                                add constraint chk_attendance_approval_authority_two_levels
                                check (approval_level between 1 and 2);
                        end if;
                    end
                    $$
                    """);
        }
    }
}
