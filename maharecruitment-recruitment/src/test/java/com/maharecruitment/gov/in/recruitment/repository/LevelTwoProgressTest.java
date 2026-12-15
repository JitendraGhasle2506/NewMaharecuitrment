package com.maharecruitment.gov.in.recruitment.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.data.jpa.repository.support.JpaRepositoryFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.orm.jpa.LocalContainerEntityManagerFactoryBean;
import org.springframework.orm.jpa.vendor.HibernateJpaVendorAdapter;

class LevelTwoProgressTest {
    @Test
    void countsRemainingReviewersPerCandidateWithoutMultiplyingJoinedRows() {
        var source = new DriverManagerDataSource(
                "jdbc:h2:mem:" + UUID.randomUUID() + ";MODE=PostgreSQL;DB_CLOSE_DELAY=-1", "sa", "");
        new JdbcTemplate(source).execute("""
                create table recruitment_internal_level_two_schedule (recruitment_internal_level_two_schedule_id bigint,
                    recruitment_interview_detail_id bigint, l2_workflow_status varchar, interview_date_time timestamp,
                    interview_time_slot varchar);
                create table recruitment_internal_level_two_panel_member (recruitment_internal_level_two_schedule_id bigint,
                    panel_user_id bigint);
                create table recruitment_internal_level_two_feedback (recruitment_internal_level_two_schedule_id bigint,
                    reviewer_user_id bigint);
                insert into recruitment_internal_level_two_schedule values
                    (1,72,'L2_UNDER_HR_REVIEW',current_timestamp,null),
                    (2,73,'READY_FOR_L2',null,null),(3,74,'L2_SCHEDULED',current_timestamp,null);
                insert into recruitment_internal_level_two_panel_member values (1,10),(1,11),(1,12);
                insert into recruitment_internal_level_two_feedback values (1,10),(1,11);
                """);
        var factory = new LocalContainerEntityManagerFactoryBean();
        factory.setDataSource(source);
        factory.setJpaVendorAdapter(new HibernateJpaVendorAdapter());
        factory.setPackagesToScan("com.maharecruitment.gov.in");
        factory.setJpaPropertyMap(Map.of("hibernate.hbm2ddl.auto", "none", "hibernate.physical_naming_strategy",
                "org.hibernate.boot.model.naming.CamelCaseToUnderscoresNamingStrategy"));
        factory.afterPropertiesSet();
        try (var manager = factory.getObject().createEntityManager()) {
            var repository = new JpaRepositoryFactory(manager).getRepository(InternalVacancyPanelAssessmentRepository.class);
            assertThat(repository.findLevelTwoProgress(List.of(72L, 73L)))
                    .extracting("candidateId", "assigned", "submitted", "remaining")
                    .containsExactlyInAnyOrder(tuple(72L, 3L, 2L, 1L), tuple(73L, 0L, 0L, 0L));
        } finally {
            factory.destroy();
        }
    }
}
