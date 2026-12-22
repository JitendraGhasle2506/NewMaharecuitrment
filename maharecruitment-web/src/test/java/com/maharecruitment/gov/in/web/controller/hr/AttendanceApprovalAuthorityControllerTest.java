package com.maharecruitment.gov.in.web.controller.hr;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;

import java.sql.DriverManager;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import com.maharecruitment.gov.in.web.controller.hr.ReportingManagerMappingController.AttendanceLevels;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import com.maharecruitment.gov.in.recruitment.service.ReportingManagerService;
import org.mockito.ArgumentCaptor;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;
import org.springframework.web.servlet.mvc.support.RedirectAttributesModelMap;

import com.maharecruitment.gov.in.web.service.AttendanceAuthorityService;
import com.project.notification.dto.NotificationCreateRequest;
import com.project.notification.service.NotificationService;

class AttendanceApprovalAuthorityControllerTest {
    @Test
    void reportingChangesUseSameOrSeparateApproverAndRollBackOnFailure() throws Exception {
        try (var connection = DriverManager.getConnection("jdbc:h2:mem:;MODE=PostgreSQL")) {
            var source = new SingleConnectionDataSource(connection, true);
            var jdbc = new org.springframework.jdbc.core.JdbcTemplate(source);
            jdbc.execute("create table changes(id bigint)");
            var reporting = mock(ReportingManagerService.class);
            var attendance = mock(AttendanceAuthorityService.class);
            var controller = new ReportingManagerMappingController();
            ReflectionTestUtils.setField(controller, "reportingManagerService", reporting);
            ReflectionTestUtils.setField(controller, "attendance", attendance);
            ReflectionTestUtils.setField(controller, "transactions",
                    new TransactionTemplate(new DataSourceTransactionManager(source)));
            var flash = new RedirectAttributesModelMap();
            controller.changeReportingAuthority(1L, 7L, null, null, true, 8L, AttendanceLevels.KEEP, null, flash);
            verify(attendance).replaceRoute(List.of(1L), 7L, null);
            controller.changeReportingAuthority(1L, 7L, "PM", 20L, true, null, AttendanceLevels.KEEP, null, flash);
            verify(attendance).replaceRoute(List.of(1L), 7L, 20L);
            controller.changeReportingAuthority(1L, 7L, null, null, false, 8L, AttendanceLevels.TWO, 30L, flash);
            verify(attendance).replaceRoute(List.of(1L), 8L, 30L);
            var ids = List.of(1L, 2L);
            controller.changeReportingAuthorities(ids, 7L, null, null, false, 8L, AttendanceLevels.KEEP, null, flash);
            verify(attendance).changeFinalApprover(ids, 8L);
            controller.changeReportingAuthority(1L, 7L, null, null, false, null, AttendanceLevels.KEEP, null, flash);
            verifyNoMoreInteractions(attendance);

            org.mockito.Mockito.when(reporting.changeReportingAuthorities(ids, 7L, null, null))
                    .thenAnswer(call -> jdbc.update("insert into changes values (1)"));
            org.mockito.Mockito.doThrow(new IllegalArgumentException("Invalid attendance approver"))
                    .when(attendance).replaceRoute(ids, 7L, null);
            controller.changeReportingAuthorities(ids, 7L, null, null, true, null, AttendanceLevels.KEEP, null, flash);
            assertThat(flash.getFlashAttributes()).containsKey("errorMessage");
            assertThat(jdbc.queryForObject("select count(*) from changes", Integer.class)).isZero();
        }
    }

    @Test
    void changesOnlyPendingCorrectionsAndNotifiesOncePerChange() throws Exception {
        try (var connection = DriverManager.getConnection("jdbc:h2:mem:;MODE=PostgreSQL");
                var sql = connection.createStatement()) {
            var jdbc = new NamedParameterJdbcTemplate(new SingleConnectionDataSource(connection, true)) {
                @Override
                public <T> List<T> query(String query, Map<String, ?> params, RowMapper<T> mapper) {
                    // H2 does not support PostgreSQL's shared row locks.
                    return super.query(query.replace("for share", ""), params, mapper);
                }
            };
            sql.execute("create table users(id bigint, name varchar, email varchar, is_active boolean)");
            sql.execute("insert into users values (21,'Asha',null,true),(31,'Ravi',null,true)");
            sql.execute("create table employee_master(employee_id bigint, user_id bigint, employee_code varchar, full_name varchar, recruitment_type varchar, status varchar)");
            sql.execute("insert into employee_master values(10,11,'E1','Employee','INTERNAL','ACTIVE'),(20,21,'E2','Asha','INTERNAL','ACTIVE')");
            sql.execute("create table attendance_approval_authority(employee_id bigint, approval_level int, approver_user_id bigint, stage_name varchar)");
            sql.execute("insert into attendance_approval_authority values(10,1,99,'1')");
            sql.execute("create table manual_attendance_requests(id int, user_id bigint, manager_id bigint, hod_id bigint, manager_status varchar, hod_status varchar, updated_at timestamp)");
            sql.execute("""
                    insert into manual_attendance_requests values
                    (1,10,88,99,'PENDING','PENDING',null),
                    (2,10,88,99,'APPROVED','PENDING',null),
                    (3,10,null,99,'APPROVED','PENDING',null),
                    (4,10,88,99,'APPROVED','APPROVED',null),
                    (5,10,88,99,'REJECTED','REJECTED',null),
                    (6,12,88,99,'PENDING','PENDING',null)
                    """);
            var notifications = mock(NotificationService.class);
            var service = new AttendanceAuthorityService(jdbc, notifications);
            var controller = new AttendanceApprovalAuthorityController(jdbc, service);
            var redirect = new RedirectAttributesModelMap();
            assertThat(service.activeApprovers()).hasSize(2);
            service.replaceRoute(List.of(10L), 31L, 20L);
            controller.save(10, List.of(21L, 31L), redirect);
            var message = ArgumentCaptor.forClass(NotificationCreateRequest.class);
            verify(notifications).createNotification(message.capture());
            verifyNoMoreInteractions(notifications);
            assertThat(message.getValue().getUserIds()).containsExactly(11L);
            assertThat(message.getValue().getMessage()).contains("Asha", "Ravi", "No need to resubmit");
            String routes = "select coalesce(manager_id,0) || '/' || hod_id || '/' || manager_status from manual_attendance_requests order by id";
            assertThat(jdbc.getJdbcTemplate().queryForList(routes, String.class)).containsExactly(
                    "20/31/PENDING", "88/31/APPROVED", "20/31/PENDING",
                    "88/99/APPROVED", "88/99/REJECTED", "88/99/PENDING");
            sql.execute("insert into users values (41,'New approver',null,true)");
            service.changeFinalApprover(List.of(10L), 41L);
            assertThat(jdbc.getJdbcTemplate().queryForList(
                    "select approver_user_id from attendance_approval_authority order by approval_level desc",
                    Long.class)).containsExactly(21L, 41L);
            org.assertj.core.api.Assertions.assertThatThrownBy(() -> service.changeFinalApprover(List.of(10L), 21L))
                    .isInstanceOf(IllegalArgumentException.class);
            service.replaceRoute(List.of(10L), 21L, null);
            assertThat(jdbc.getJdbcTemplate().queryForList(routes, String.class)).containsExactly(
                    "0/21/APPROVED", "88/21/APPROVED", "0/21/APPROVED",
                    "88/99/APPROVED", "88/99/REJECTED", "88/99/PENDING");
        }
    }
}
