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

class AgencyVacancySummaryTest {
    @Test
    void countsOnlyCurrentAgencyApplicantsPerVacancyIncludingEmptyLevels() {
        var source = new DriverManagerDataSource(
                "jdbc:h2:mem:" + UUID.randomUUID() + ";MODE=PostgreSQL;DB_CLOSE_DELAY=-1", "sa", "");
        var jdbc = new JdbcTemplate(source);
        jdbc.execute("""
                create table manpower_designation_master (designation_id bigint, designation_name varchar, category varchar);
                create table designation_level_map (designation_id bigint, level_code varchar);
                create table resource_level_experience_mst (level_code varchar, level_name varchar);
                create table recruitment_designation_vacancy (recruitment_designation_vacancy_id bigint,
                    recruitment_notification_id bigint, designation_id bigint, level_code varchar, number_of_vacancy bigint);
                create table recruitment_interview_detail (recruitment_interview_detail_id bigint,
                    recruitment_designation_vacancy_id bigint, agency_id bigint, is_active boolean,
                    candidate_status varchar, final_decision_status varchar);
                create table employee_master (pre_onboarding_id bigint, status varchar);
                create table agency_candidate_pre_onboarding (pre_onboarding_id bigint, recruitment_interview_detail_id bigint);
                insert into manpower_designation_master values (1,'Trainer','IT'),(2,'Designer','IT'),(3,'Other','HR');
                insert into recruitment_designation_vacancy values
                    (10,1,1,'L1',1),(11,1,1,'L2',1),(12,1,2,'L1',1),(13,1,3,'L1',1);
                insert into recruitment_interview_detail values
                    (1,10,7,true,'SUBMITTED_BY_AGENCY',null),
                    (2,10,7,true,'REJECTED_BY_DEPARTMENT',null),
                    (3,10,7,true,'INTERVIEW_SCHEDULED_BY_AGENCY','REJECTED'),
                    (4,10,7,true,'INTERVIEW_SCHEDULED_BY_AGENCY','SELECTED'),
                    (5,11,8,true,'SUBMITTED_BY_AGENCY',null),
                    (6,11,7,false,'SUBMITTED_BY_AGENCY',null),
                    (7,12,7,true,'SHORTLISTED_BY_DEPARTMENT',null),
                    (8,12,7,true,'INTERVIEW_SCHEDULED_BY_AGENCY','SELECTED');
                insert into employee_master values (1,'RESIGNED');
                insert into agency_candidate_pre_onboarding values (1,8);
                """);
        var factory = new LocalContainerEntityManagerFactoryBean();
        factory.setDataSource(source);
        factory.setJpaVendorAdapter(new HibernateJpaVendorAdapter());
        factory.setPackagesToScan("com.maharecruitment.gov.in");
        factory.setJpaPropertyMap(Map.of("hibernate.hbm2ddl.auto", "none", "hibernate.physical_naming_strategy",
                "org.hibernate.boot.model.naming.CamelCaseToUnderscoresNamingStrategy"));
        factory.afterPropertiesSet();
        try (var manager = factory.getObject().createEntityManager()) {
            var repository = new JpaRepositoryFactory(manager).getRepository(RecruitmentDesignationVacancyRepository.class);
            assertThat(repository.findAgencyVacancies(List.of(1L), List.of("IT"), 7L))
                    .extracting("designationName", "levelName", "submittedApplicantCount", "rejectedCount", "inProcessCount")
                    .containsExactly(tuple("Trainer", "L1", 4L, 2L, 1L),
                            tuple("Trainer", "L2", 0L, 0L, 0L), tuple("Designer", "L1", 1L, 0L, 1L));
        } finally {
            factory.destroy();
        }
    }
}
