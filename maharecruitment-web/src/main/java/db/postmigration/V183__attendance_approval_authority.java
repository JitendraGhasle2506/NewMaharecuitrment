package db.postmigration;

import java.sql.Statement;

import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;

public class V183__attendance_approval_authority extends BaseJavaMigration {

    @Override
    public void migrate(Context context) throws Exception {
        // Some databases recorded the payroll formula update as version 182.
        new V182__attendance_reporting_approvers().migrate(context);
        try (Statement statement = context.getConnection().createStatement()) {
            statement.execute("""
                    create table if not exists attendance_approval_authority (
                        employee_id bigint not null references employee_master(employee_id) on delete cascade,
                        approval_level integer not null check (approval_level > 0),
                        approver_user_id bigint not null references users(id),
                        stage_name varchar(80),
                        primary key (employee_id, approval_level),
                        unique (employee_id, approver_user_id)
                    )
                    """);
            statement.execute("""
                    create index if not exists idx_attendance_approval_authority_approver
                        on attendance_approval_authority (approver_user_id)
                    """);
            statement.execute("""
                    with latest_mapping as (
                        select distinct on (employee_id) employee_id, attendance_manager_employee_id,
                               attendance_hod_user_id, hod_user_id
                        from employee_reporting_mapping
                        where reporting_type = 'PRIMARY'
                        order by employee_id, mapping_id desc
                    ), configured as (
                        select employee.employee_id, employee.user_id,
                               case when upper(trim(employee.recruitment_type)) in ('INTERNAL', 'MAHAIT')
                                    then mapping.attendance_manager_employee_id end as manager_employee_id,
                               case when upper(trim(employee.recruitment_type)) in ('INTERNAL', 'MAHAIT')
                                    then coalesce(mapping.attendance_hod_user_id, mapping.hod_user_id)
                                    else mapping.hod_user_id end as hod_user_id
                        from latest_mapping mapping
                        join employee_master employee on employee.employee_id = mapping.employee_id
                    ), valid_routes as (
                        select configured.employee_id, hod.id as hod_user_id,
                               nullif(manager.user_id, hod.id) as manager_user_id
                        from configured
                        join users hod on hod.id = configured.hod_user_id
                        left join employee_master manager on manager.employee_id = configured.manager_employee_id
                        where hod.id is distinct from configured.user_id
                          and (configured.manager_employee_id is null
                               or (manager.user_id is not null
                                   and manager.employee_id <> configured.employee_id
                                   and manager.user_id is distinct from configured.user_id))
                    )
                    insert into attendance_approval_authority
                        (employee_id, approval_level, approver_user_id, stage_name)
                    select route.employee_id, step.approval_level, step.approver_user_id, step.stage_name
                    from valid_routes route
                    cross join lateral (values
                        (1, route.manager_user_id, 'Manager'),
                        (case when route.manager_user_id is null then 1 else 2 end, route.hod_user_id, 'HOD')
                    ) as step(approval_level, approver_user_id, stage_name)
                    where step.approver_user_id is not null
                      and not exists (
                          select 1 from attendance_approval_authority existing
                          where existing.employee_id = route.employee_id
                      )
                    """);
        }
    }
}
