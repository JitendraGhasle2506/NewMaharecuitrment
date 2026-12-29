package com.maharecruitment.gov.in.web.config;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;

import javax.sql.DataSource;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.migration.JavaMigration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import db.postmigration.R__auth_reference_data;
import db.postmigration.R__common_mahait_profile_schema;
import db.postmigration.R__department_and_recruitment_reference_data;
import db.postmigration.R__department_and_recruitment_schema;
import db.postmigration.R__hr_employee_cell_mapping_navigation;
import db.postmigration.R__master_reference_data;
import db.postmigration.V7__recruitment_pre_onboarding_hr_columns_fix;
import db.postmigration.V11__pre_onboarding_interview_detail_nullable;
import db.postmigration.V16__project_scope_type_backfill;
import db.postmigration.V17__internal_vacancy_draft_status_support;
import db.postmigration.V18__recruitment_notification_internal_vacancy_support;
import db.postmigration.V20__internal_vacancy_interview_panel_support;
import db.postmigration.V21__internal_vacancy_interview_authority_support;
import db.postmigration.V22__auth_role_name_normalization;
import db.postmigration.V24__recruitment_assessment_internal_vacancy_support;
import db.postmigration.V25__internal_feedback_leadership_quality_marks;
import db.postmigration.V26__recruitment_internal_level_two_schedule_support;
import db.postmigration.V28__recruitment_internal_level_two_hr_workflow_support;
import db.postmigration.V30__recruitment_internal_level_two_panel_user_support;
import db.postmigration.V31__recruitment_internal_level_two_feedback_support;
import db.postmigration.V33__recruitment_internal_level_two_workflow_status_support;
import db.postmigration.V39__mahait_profile_cin_number_support;
import db.postmigration.V40__department_tax_invoice_support;
import db.postmigration.V49__attendance_internal_daily_audit_columns_support;
import db.postmigration.V50__pre_onboarding_onboarding_date_optional;
import db.postmigration.V52__attendance_holiday_soft_delete_support;
import db.postmigration.V53__attendance_week_off_working_day_support;
import db.postmigration.V54__auth_user_soft_delete_support;
import db.postmigration.V55__department_approved_payment_report_index_support;
import db.postmigration.V56__master_cell_master_support;
import db.postmigration.V57__project_cell_mapping_support;
import db.postmigration.V58__project_soft_delete_support;
import db.postmigration.V59__attendance_leave_compoff_support;
import db.postmigration.V66__attendance_internal_daily_unique_employee_date;
import db.postmigration.V67__pre_onboarding_company_payroll_proof;
import db.postmigration.V68__employee_master_mahait_onboarding_date;
import db.postmigration.V69__employee_master_company_payroll_more_than_three_months;
import db.postmigration.V71__master_wing_cell_mapping_support;
import db.postmigration.V73__agency_monthly_bill_stale_period_constraint_cleanup;
import db.postmigration.V75__team_management_hierarchy_support;
import db.postmigration.V76__team_master_cell_mapping_primary;
import db.postmigration.V77__position_master_level_mapping;
import db.postmigration.V78__position_master_project_optional;
import db.postmigration.V79__position_master_cell_mapping;
import db.postmigration.V80__sensitive_identity_data_encryption;
import db.postmigration.V81__otp_verification_state_support;
import db.postmigration.V82__master_location_master_support;
import db.postmigration.V83__master_location_office_name_support;
import db.postmigration.V84__employee_location_mapping_support;
import db.postmigration.V85__employee_location_mapping_audit_log_support;
import db.postmigration.V86__master_location_radius_meters_support;
import db.postmigration.V87__mobile_attendance_internal_daily_support;
import db.postmigration.V88__pre_onboarding_photo_embedding_support;
import db.postmigration.V89__employee_profile_support;
import db.postmigration.V90__employee_master_embedded_support;
import db.postmigration.V91__employee_fcm_token_support;
import db.postmigration.V92__auth_employee_user_mapping_hardening;
import db.postmigration.V94__acl_sms_transaction_log_support;
import db.postmigration.V95__mobile_attendance_time_only_columns;
import db.postmigration.V96__attendance_source_status_flags;
import db.postmigration.V97__employee_mobile_photo_support;
import db.postmigration.V98__attendance_status_flags_from_source_columns;
import db.postmigration.V99__password_reset_request_support;
import db.postmigration.V100__agency_master_audit_details_text;
import db.postmigration.V101__employee_master_department_id_support;
import db.postmigration.V102__employee_location_mapping_primary_support;
import db.postmigration.V104__employee_cell_mapping_support;
import db.postmigration.V105__cell_reporting_authority_mapping_support;
import db.postmigration.V106__project_master_department_mapping;
import db.postmigration.V107__otp_rate_limit_bucket_support;
import db.postmigration.V108__password_reset_otp_lock_support;
import db.postmigration.V109__auth_user_password_change_required;
import db.postmigration.V110__login_logout_audit_history;
import db.postmigration.V111__login_failure_audit_support;
import db.postmigration.V112__login_failure_legacy_constraint_cleanup;
import db.postmigration.V113__master_location_department_name_support;
import db.postmigration.V114__employee_profile_insert_compatibility;
import db.postmigration.V117__internal_vacancy_hiring_request_details;
import db.postmigration.V118__internal_vacancy_replacement_employee_mapping;
import db.postmigration.V119__internal_vacancy_multiple_replacement_employees;
import db.postmigration.V121__employee_profile_marriage_details;
import db.postmigration.V122__employee_birthday_wishes;
import db.postmigration.V123__manpower_designation_type;
import db.postmigration.V126__deactivate_internal_projects;
import db.postmigration.V127__delete_internal_projects;
import db.postmigration.V128__employee_tax_invoice_storage;
import db.postmigration.V129__employee_tax_invoice_line;
import db.postmigration.V130__cto_cfo_roles;
import db.postmigration.V131__cell_reporting_authority_levels;
import db.postmigration.V132__multiple_level_two_cell_authorities;
import db.postmigration.V133__employee_hierarchy_reporting_types;
import db.postmigration.V134__employee_onboarding_schema_reconciliation;
import db.postmigration.V135__pre_onboarding_schema_reconciliation;
import db.postmigration.V136__smtp_configuration;
import db.postmigration.V137__email_dispatch_log;
import db.postmigration.V138__internal_interview_optional_grade_recommendation;
import db.postmigration.V139__internal_level_two_feedback_optional_grade_recommendation;
import db.postmigration.V140__mahait_employee_leave_tour_approval_workflow;
import db.postmigration.V141__leave_tour_approval_history_indexes;
import db.postmigration.V142__employee_type_conversion_audit;
import db.postmigration.V143__internal_conversion_department_optional;
import db.postmigration.V144__employee_type_conversion_location_audit;
import db.postmigration.V145__employee_type_conversion_department_nullable_reconciliation;
import db.postmigration.V146__internal_vacancy_level_two_authority;
import db.postmigration.V147__asset_ownership_and_audit_log;
import db.postmigration.V148__asset_list_performance_indexes;
import db.postmigration.V150__asset_replacement_history;

@Component
@ConditionalOnClass(name = "org.flywaydb.core.Flyway")
@ConditionalOnProperty(name = "app.post-schema-flyway.enabled", havingValue = "true", matchIfMissing = true)
public class PostSchemaFlywayRunner {

    private static final Logger LOGGER = LoggerFactory.getLogger(PostSchemaFlywayRunner.class);

    private final DataSource dataSource;

    @Value("${app.post-schema-flyway.before-hibernate:false}")
    private boolean beforeHibernate;

    @Value("${app.post-schema-flyway.repair-on-validation-error:true}")
    private boolean repairOnValidationError;

    public PostSchemaFlywayRunner(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void onApplicationReady() {
        if (!beforeHibernate) migrate(createFlyway());
    }

    Flyway createFlyway() {
        return Flyway.configure()
                .dataSource(new MigrationLockTimeoutDataSource(dataSource))
                .baselineOnMigrate(true)
                .table("flyway_post_schema_history")
                .ignoreMigrationPatterns("*:missing")
                .javaMigrations(migrations().toArray(JavaMigration[]::new))
                .load();
    }

    void migrate(Flyway flyway) {
        LOGGER.info("Running controlled Flyway migrations with a 5-second lock timeout");

        if (hasFailedPostSchemaMigration()) {
            if (!repairOnValidationError) {
                throw new IllegalStateException("Failed migration history requires review before schema validation.");
            }
            LOGGER.warn(
                    "Detected failed entries in flyway_post_schema_history. Repairing the post-schema history before retrying.");
            flyway.repair();
        }

        try {
            flyway.migrate();
        } catch (org.flywaydb.core.api.exception.FlywayValidateException ex) {
            if (!repairOnValidationError) throw ex;
            LOGGER.warn(
                    "Flyway validation failed (possibly due to deleted or modified migrations). Attempting repair and retrying migrate: {}",
                    ex.getMessage());
            flyway.repair();
            flyway.migrate();
        }
        LOGGER.info("Post-schema Flyway migrations completed");
    }

    private List<JavaMigration> migrations() {
        return List.of(
                new R__department_and_recruitment_schema(),
                new R__master_reference_data(),
                new R__department_and_recruitment_reference_data(),
                new R__auth_reference_data(),
                new R__common_mahait_profile_schema(),
                new V7__recruitment_pre_onboarding_hr_columns_fix(),
                new V11__pre_onboarding_interview_detail_nullable(),
                new V16__project_scope_type_backfill(),
                new V17__internal_vacancy_draft_status_support(),
                new V18__recruitment_notification_internal_vacancy_support(),
                new V20__internal_vacancy_interview_panel_support(),
                new V21__internal_vacancy_interview_authority_support(),
                new V22__auth_role_name_normalization(),
                new V24__recruitment_assessment_internal_vacancy_support(),
                new V25__internal_feedback_leadership_quality_marks(),
                new V26__recruitment_internal_level_two_schedule_support(),
                new V28__recruitment_internal_level_two_hr_workflow_support(),
                new V30__recruitment_internal_level_two_panel_user_support(),
                new V31__recruitment_internal_level_two_feedback_support(),
                new V33__recruitment_internal_level_two_workflow_status_support(),
                new V39__mahait_profile_cin_number_support(),
                new V40__department_tax_invoice_support(),
                new V49__attendance_internal_daily_audit_columns_support(),
                new V50__pre_onboarding_onboarding_date_optional(),
                new V52__attendance_holiday_soft_delete_support(),
                new V53__attendance_week_off_working_day_support(),
                new V54__auth_user_soft_delete_support(),
                new V55__department_approved_payment_report_index_support(),
                new V56__master_cell_master_support(),
                new V57__project_cell_mapping_support(),
                new V58__project_soft_delete_support(),
                new V59__attendance_leave_compoff_support(),
                new V66__attendance_internal_daily_unique_employee_date(),
                new V67__pre_onboarding_company_payroll_proof(),
                new V68__employee_master_mahait_onboarding_date(),
                new V69__employee_master_company_payroll_more_than_three_months(),
                new V71__master_wing_cell_mapping_support(),
                new V73__agency_monthly_bill_stale_period_constraint_cleanup(),
                new V75__team_management_hierarchy_support(),
                new V76__team_master_cell_mapping_primary(),
                new V77__position_master_level_mapping(),
                new V78__position_master_project_optional(),
                new V79__position_master_cell_mapping(),
                new V80__sensitive_identity_data_encryption(),
                new V81__otp_verification_state_support(),
                new V82__master_location_master_support(),
                new V83__master_location_office_name_support(),
                new V84__employee_location_mapping_support(),
                new V85__employee_location_mapping_audit_log_support(),
                new V86__master_location_radius_meters_support(),
                new V87__mobile_attendance_internal_daily_support(),
                new V88__pre_onboarding_photo_embedding_support(),
                new V89__employee_profile_support(),
                new V90__employee_master_embedded_support(),
                new V91__employee_fcm_token_support(),
                new V92__auth_employee_user_mapping_hardening(),
                new V94__acl_sms_transaction_log_support(),
                new V95__mobile_attendance_time_only_columns(),
                new V96__attendance_source_status_flags(),
                new V97__employee_mobile_photo_support(),
                new V98__attendance_status_flags_from_source_columns(),
                new V99__password_reset_request_support(),
                new V100__agency_master_audit_details_text(),
                new V101__employee_master_department_id_support(),
                new V102__employee_location_mapping_primary_support(),
                new V104__employee_cell_mapping_support(),
                new V105__cell_reporting_authority_mapping_support(),
                new V106__project_master_department_mapping(),
                new V107__otp_rate_limit_bucket_support(),
                new V108__password_reset_otp_lock_support(),
                new V109__auth_user_password_change_required(),
                new V110__login_logout_audit_history(),
                new V111__login_failure_audit_support(),
                new V112__login_failure_legacy_constraint_cleanup(),
                new V113__master_location_department_name_support(),
                new V114__employee_profile_insert_compatibility(),
                new V117__internal_vacancy_hiring_request_details(),
                new V118__internal_vacancy_replacement_employee_mapping(),
                new V119__internal_vacancy_multiple_replacement_employees(),
                new V121__employee_profile_marriage_details(),
                new V122__employee_birthday_wishes(),
                new V123__manpower_designation_type(),
                new V126__deactivate_internal_projects(),
                new V127__delete_internal_projects(),
                new V128__employee_tax_invoice_storage(),
                new V129__employee_tax_invoice_line(),
                new V130__cto_cfo_roles(),
                new V131__cell_reporting_authority_levels(),
                new V132__multiple_level_two_cell_authorities(),
                new V133__employee_hierarchy_reporting_types(),
                new V134__employee_onboarding_schema_reconciliation(),
                new V135__pre_onboarding_schema_reconciliation(),
                new V136__smtp_configuration(),
                new V137__email_dispatch_log(),
                new V138__internal_interview_optional_grade_recommendation(),
                new V139__internal_level_two_feedback_optional_grade_recommendation(),
                new V140__mahait_employee_leave_tour_approval_workflow(),
                new V141__leave_tour_approval_history_indexes(),
                new V142__employee_type_conversion_audit(),
                new V143__internal_conversion_department_optional(),
                new V144__employee_type_conversion_location_audit(),
                new V145__employee_type_conversion_department_nullable_reconciliation(),
                new V146__internal_vacancy_level_two_authority(),
                new V147__asset_ownership_and_audit_log(),
                new V148__asset_list_performance_indexes(),
                new V150__asset_replacement_history(),
                new db.postmigration.V151__employee_additional_charge(),
                new db.postmigration.V152__additional_charge_replacement_team(),
                new db.postmigration.V153__additional_charge_approval_audit(),
                new db.postmigration.V154__additional_charge_optional_cell(),
                new db.postmigration.V155__audit_client_ip_support(),
                new db.postmigration.V156__employee_pip_reviews(),
                new db.postmigration.V157__employee_pip_reason(),
                new db.postmigration.V158__attendance_request_audit_log(),
                new db.postmigration.V159__manage_resources_menu(),
                new db.postmigration.V160__internal_approver_roles(),
                new db.postmigration.V161__hr_internal_approver_roles_menu(),
                new db.postmigration.V162__internal_vacancy_job_description_document(),
                new db.postmigration.V163__internal_vacancy_cell_selection(),
                new db.postmigration.V164__mahait_admin_attendance(),
                new db.postmigration.V165__mahait_admin_dashboard_menu(),
                new db.postmigration.V166__employee_previous_designation(),
                new db.postmigration.V167__auditor_proforma_invoice(),
                new db.postmigration.V168__proforma_invoice_tax_invoice_link(),
                new db.postmigration.V169__proforma_level_stage(),
                new db.postmigration.V170__auditor_level_support(),
                new db.postmigration.V171__proforma_level_tax_invoice(),
                new db.postmigration.V172__proforma_number_prefix(),
                new db.postmigration.V173__proforma_list_indexes(),
                new db.postmigration.V174__employee_tax_invoice_workflow(),
                new db.postmigration.V175__finance_management_menu(),
                new db.postmigration.V176__employee_tax_invoice_delete_log(),
                new db.postmigration.V177__invoice_igst_amounts(),
                new db.postmigration.V178__preserve_proforma_tax_invoice_link(),
                new db.postmigration.V179__employee_tax_invoice_deletion_token_length(),
                new db.postmigration.V180__department_invoice_billing_master(),
                new db.postmigration.V181__department_invoice_billing_history(),

                new db.postmigration.V182__attendance_reporting_approvers(),
                new db.postmigration.V183__attendance_approval_authority(),
                new db.postmigration.V184__attendance_approval_level_priority(),
                new db.postmigration.V185__populate_attendance_approval_hierarchy(),
                new db.postmigration.V186__leave_tour_intermediate_approvers(),
                new db.postmigration.V187__limit_attendance_approval_authority_to_two_levels(),
                new db.postmigration.V188__pf_employer_formula_twelve_percent(),
                new db.postmigration.V189__internal_interview_ratings(),
                new db.postmigration.V190__internal_level_two_ratings(),
                new db.postmigration.V191__project_invoice_billing(),
                new db.postmigration.V192__rename_auditor_role_to_finance(),
                new db.postmigration.V193__defer_employee_invoice_number(),
                new db.postmigration.V194__finance_service_menu(),
                new db.postmigration.V195__invoice_gr_rates(),
                new db.postmigration.V196__resignation_authority_decision(),
                new db.postmigration.V197__resignation_menus(),
                new db.postmigration.V198__remove_duplicate_relieving_menu(),
                new db.postmigration.V199__employee_my_assets_menu(),
                new db.postmigration.V200__agency_leave_approval_report_menu(),
                new db.postmigration.V201__hr_leave_approval_report_menu(),

                new R__hr_employee_cell_mapping_navigation(),
                new db.postmigration.R__hr_employee_project_mapping_navigation(),
                new db.postmigration.R__hr_infra_asset_report_navigation());
    }

    private boolean hasFailedPostSchemaMigration() {
        try (Connection connection = new MigrationLockTimeoutDataSource(dataSource).getConnection();
                Statement statement = connection.createStatement();
                ResultSet rs = statement.executeQuery(
                        "select 1 from flyway_post_schema_history where success = false limit 1")) {
            return rs.next();
        } catch (SQLException ex) {
            return false;
        }
    }
}
