package com.maharecruitment.gov.in.recruitment.repository;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.data.jpa.repository.support.JpaRepositoryFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.orm.jpa.LocalContainerEntityManagerFactoryBean;
import org.springframework.orm.jpa.vendor.HibernateJpaVendorAdapter;

class InternalVacancyApplicationCountsTest {
    @Test
    void countsActiveApplicationsAndUnreviewedSubmissionsForRequestedOpenings() {
        var source = new DriverManagerDataSource(
                "jdbc:h2:mem:" + UUID.randomUUID() + ";MODE=PostgreSQL;DB_CLOSE_DELAY=-1", "sa", "");
        new JdbcTemplate(source).execute("""
                create table recruitment_notification (recruitment_notification_id bigint, internal_vacancy_opening_id bigint);
                create table recruitment_interview_detail (recruitment_interview_detail_id bigint,
                    recruitment_notification_id bigint, is_active boolean, candidate_status varchar,
                    department_shortlisted_at timestamp, department_shortlisted_by_user_id bigint,
                    final_decision_status varchar, final_decision_at timestamp);
                insert into recruitment_notification values (1,10),(2,20);
                insert into recruitment_interview_detail values
                    (1,1,true,'SUBMITTED_BY_AGENCY',null,null,null,null),
                    (2,1,true,null,null,null,null,null),
                    (3,1,true,'SHORTLISTED_BY_DEPARTMENT',null,null,null,null),
                    (4,1,true,'REJECTED_BY_DEPARTMENT',null,null,null,null),
                    (5,1,true,'SUBMITTED_BY_AGENCY',null,5,null,null),
                    (6,1,true,null,null,null,'REJECTED',null),
                    (7,1,false,'SUBMITTED_BY_AGENCY',null,null,null,null),
                    (8,2,true,'SUBMITTED_BY_AGENCY',null,null,null,null);
                """);
        var factory = new LocalContainerEntityManagerFactoryBean();
        factory.setDataSource(source);
        factory.setJpaVendorAdapter(new HibernateJpaVendorAdapter());
        factory.setPackagesToScan("com.maharecruitment.gov.in");
        factory.setJpaPropertyMap(Map.of("hibernate.hbm2ddl.auto", "none", "hibernate.physical_naming_strategy",
                "org.hibernate.boot.model.naming.CamelCaseToUnderscoresNamingStrategy"));
        factory.afterPropertiesSet();
        try (var manager = factory.getObject().createEntityManager()) {
            var repository = new JpaRepositoryFactory(manager).getRepository(InternalVacancyOpeningRepository.class);
            assertThat(repository.countApplicationsByOpening(List.of(10L))).singleElement().satisfies(count -> {
                assertThat(count.getOpeningId()).isEqualTo(10L);
                assertThat(count.getTotalApplications()).isEqualTo(6L);
                assertThat(count.getNewApplications()).isEqualTo(2L);
            });
        } finally {
            factory.destroy();
        }
    }
}
