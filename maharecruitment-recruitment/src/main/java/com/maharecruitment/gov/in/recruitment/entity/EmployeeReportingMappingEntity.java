package com.maharecruitment.gov.in.recruitment.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "employee_reporting_mapping")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class EmployeeReportingMappingEntity extends RecruitmentAuditable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "mapping_id")
    private Long mappingId;

    @Column(name = "hod_user_id", nullable = false)
    private Long hodUserId;

    @Column(name = "manager_type", nullable = false, length = 10)
    private String managerType; // HOD, STM, PM or OTHER

    @Column(name = "manager_employee_id")
    private Long managerEmployeeId; // The selected manager's Employee ID

    @Column(name = "attendance_manager_employee_id")
    private Long attendanceManagerEmployeeId;

    @Column(name = "attendance_hod_user_id")
    private Long attendanceHodUserId;

    @Column(name = "project_id")
    private Long projectId;

    @Column(name = "employee_id", nullable = false)
    private Long employeeId; // The Assigned Internal Employee ID

    @org.hibernate.annotations.ColumnDefault("'PRIMARY'")
    @Column(name = "reporting_type", nullable = false, length = 30)
    private String reportingType = "PRIMARY";

}
