package db.postmigration;

import java.sql.Statement;

import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;

public class V185__populate_attendance_approval_hierarchy extends BaseJavaMigration {

    @Override
    public void migrate(Context context) throws Exception {
        try (Statement statement = context.getConnection().createStatement()) {
            statement.execute("lock table attendance_approval_authority in share row exclusive mode");
            statement.execute("""
                    create temporary table attendance_hierarchy_backfill on commit drop as
                    with recursive latest as (
                        select distinct on (m.employee_id)
                               m.employee_id, m.manager_employee_id, m.attendance_manager_employee_id,
                               m.hod_user_id, m.attendance_hod_user_id, e.user_id,
                               upper(trim(e.recruitment_type)) in ('INTERNAL', 'MAHAIT') as use_overrides
                        from employee_reporting_mapping m
                        join employee_master e on e.employee_id = m.employee_id
                        where m.reporting_type = 'PRIMARY'
                        order by m.employee_id, m.mapping_id desc
                    ), reporting as (
                        select employee_id, user_id, manager_employee_id,
                               case when use_overrides then attendance_manager_employee_id end as attendance_manager,
                               case when use_overrides then coalesce(attendance_hod_user_id, hod_user_id)
                                    else hod_user_id end as hod
                        from latest
                    ), edges as (
                        select r.employee_id,
                               coalesce(manager.employee_id, hod_employee.employee_id) as parent_employee_id,
                               case when manager.employee_id is not null then manager.user_id
                                    else nullif(r.hod, r.user_id) end as approver_user_id
                        from reporting r
                        left join employee_master manager
                               on manager.employee_id = coalesce(r.attendance_manager, r.manager_employee_id)
                              and manager.employee_id <> r.employee_id
                        left join employee_master hod_employee on hod_employee.user_id = r.hod
                              and hod_employee.employee_id <> r.employee_id
                    ), chain as (
                        select edge.employee_id as subject_id, edge.parent_employee_id, edge.approver_user_id,
                               1 as depth, array[edge.employee_id, edge.parent_employee_id] as visited,
                               false as cycle
                        from edges edge
                        union all
                        select chain.subject_id, edge.parent_employee_id, edge.approver_user_id, chain.depth + 1,
                               array_append(chain.visited, edge.parent_employee_id),
                               coalesce(edge.parent_employee_id = any(chain.visited), false)
                        from chain
                        join edges edge on edge.employee_id = chain.parent_employee_id
                        where not chain.cycle
                    ), candidates as (
                        select subject_id, approver_user_id, depth from chain
                        union all
                        select reporting.employee_id, reporting.hod, max(chain.depth) + 1
                        from reporting
                        join chain on chain.subject_id = reporting.employee_id
                        group by reporting.employee_id, reporting.hod
                    ), distinct_approvers as (
                        select candidate.subject_id, candidate.approver_user_id, min(candidate.depth) as first_depth
                        from candidates candidate
                        join users approver on approver.id = candidate.approver_user_id and approver.is_active
                        join employee_master subject on subject.employee_id = candidate.subject_id
                        where candidate.approver_user_id is distinct from subject.user_id
                          and not exists (
                              select 1 from chain bad where bad.subject_id = candidate.subject_id and bad.cycle
                          )
                        group by candidate.subject_id, candidate.approver_user_id
                    ), previous_defaults as (
                        select r.employee_id,
                               case when manager.user_id is null or manager.user_id = hod.id then array[hod.id]
                                    else array[manager.user_id, hod.id] end as approvers
                        from reporting r
                        join users hod on hod.id = r.hod and hod.id is distinct from r.user_id
                        left join employee_master manager on manager.employee_id = r.attendance_manager
                        where r.attendance_manager is null
                           or (manager.user_id is not null and manager.employee_id <> r.employee_id
                               and manager.user_id is distinct from r.user_id)
                    ), existing as (
                        select employee_id, array_agg(approver_user_id order by approval_level desc) as approvers
                        from attendance_approval_authority
                        group by employee_id
                    )
                    select route.subject_id as employee_id, route.approver_user_id,
                           cast(row_number() over (partition by route.subject_id order by route.first_depth desc)
                               as integer) as approval_level
                    from distinct_approvers route
                    left join existing on existing.employee_id = route.subject_id
                    left join previous_defaults defaults on defaults.employee_id = route.subject_id
                    where existing.employee_id is null or existing.approvers = defaults.approvers
                    """);
            statement.execute("""
                    delete from attendance_approval_authority configured
                    using (select distinct employee_id from attendance_hierarchy_backfill) replacement
                    where configured.employee_id = replacement.employee_id
                    """);
            statement.execute("""
                    insert into attendance_approval_authority
                        (employee_id, approval_level, approver_user_id, stage_name)
                    select employee_id, approval_level, approver_user_id, cast(approval_level as varchar)
                    from attendance_hierarchy_backfill
                    """);
        }
    }
}
