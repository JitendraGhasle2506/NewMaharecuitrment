package com.maharecruitment.gov.in.recruitment.service;

import java.util.List;
import java.util.Map;

import com.maharecruitment.gov.in.recruitment.entity.EmployeeReportingMappingEntity;

public interface ReportingManagerService {
    List<Map<String, Object>> getHodUsers();

    List<Map<String, Object>> getReportingAuthorities();

    List<Map<String, Object>> getCellAuthorityUsers();
    
    List<Map<String, Object>> getManagersByType(String type);
    
    List<Map<String, Object>> getProjects();
    
    List<Map<String, Object>> getInternalEmployees(
            Long includeEmployeeId, Long hodUserId, String managerType, Long managerEmployeeId);
    
    List<Map<String, Object>> getAllMappings();

    List<Map<String, Object>> getEmployeeReportingAssignments();

    List<Map<String, Object>> getCellReportingMappings();
    
    void saveMapping(Long hodUserId, String managerType, Long managerEmployeeId, Long projectId, List<Long> employeeIds);

    void assignProjectReporting(Long employeeId, Long projectId, Long authorityUserId,
            String managerType, Long managerEmployeeId);

    void updateMapping(Long mappingId, Long hodUserId, String managerType, Long managerEmployeeId,
            Long projectId, Long employeeId);

    int changeReportingAuthorities(List<Long> employeeIds, Long authorityUserId,
            String managerType, Long managerEmployeeId);

    void changeReportingAuthority(
            Long employeeId, Long authorityUserId, String managerType, Long managerEmployeeId);

    void saveCellReportingMapping(
            Long mappingId, Long cellId, Integer authorityLevel, Long authorityUserId);

    List<Long> getEffectiveEmployeeIdsForAuthority(Long authorityUserId);

    /**
     * Employees under the authority at any level: the direct authority employees plus every descendant
     * through stored PRIMARY reporting. The authority's own employee record is never included.
     * Users holding ROLE_CFO, ROLE_COO, ROLE_CTO, ROLE_HOD or ROLE_MD get only their direct reports.
     */
    List<Long> getTeamEmployeeIdsForAuthority(Long authorityUserId);

    Long resolveDirectReportingUserId(EmployeeReportingMappingEntity mapping);
}
