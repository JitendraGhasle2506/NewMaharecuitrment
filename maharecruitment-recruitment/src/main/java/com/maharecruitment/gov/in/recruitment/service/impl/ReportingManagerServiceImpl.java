package com.maharecruitment.gov.in.recruitment.service.impl;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Autowired;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.maharecruitment.gov.in.auth.entity.User;
import com.maharecruitment.gov.in.auth.repository.UserRepository;
import com.maharecruitment.gov.in.master.entity.CellMaster;
import com.maharecruitment.gov.in.master.entity.ProjectMst;
import com.maharecruitment.gov.in.master.repository.CellMasterRepository;
import com.maharecruitment.gov.in.master.repository.ProjectMstRepository;
import com.maharecruitment.gov.in.recruitment.entity.CellReportingAuthorityMappingEntity;
import com.maharecruitment.gov.in.recruitment.entity.EmployeeCellMappingEntity;
import com.maharecruitment.gov.in.recruitment.entity.EmployeeEntity;
import com.maharecruitment.gov.in.recruitment.dto.organization.EmployeeReportingType;
import com.maharecruitment.gov.in.recruitment.entity.EmployeeReportingMappingEntity;
import com.maharecruitment.gov.in.recruitment.entity.organization.OrganizationRecordStatus;
import com.maharecruitment.gov.in.recruitment.entity.organization.PositionStatus;
import com.maharecruitment.gov.in.recruitment.repository.CellReportingAuthorityMappingRepository;
import com.maharecruitment.gov.in.recruitment.repository.EmployeeCellCountProjection;
import com.maharecruitment.gov.in.recruitment.repository.EmployeeCellMappingRepository;
import com.maharecruitment.gov.in.recruitment.repository.EmployeeHierarchyRepository;
import com.maharecruitment.gov.in.recruitment.repository.EmployeeReportingHodProjection;
import com.maharecruitment.gov.in.recruitment.repository.EmployeeReportingMappingRepository;
import com.maharecruitment.gov.in.recruitment.repository.EmployeeRepository;
import com.maharecruitment.gov.in.recruitment.repository.organization.PositionMasterRepository;
import com.maharecruitment.gov.in.recruitment.service.ReportingManagerService;

@Service
public class ReportingManagerServiceImpl implements ReportingManagerService {

    private static final Logger log = LoggerFactory.getLogger(ReportingManagerServiceImpl.class);
    private static final String TYPE_COO = "COO";
    private static final String TYPE_HOD = "HOD";
    private static final String TYPE_STM = "STM";
    private static final String TYPE_PM = "PM";
    private static final String TYPE_OTHER = "OTHER";
    private static final String ROLE_HOD = "ROLE_HOD";
    private static final String ROLE_COO = "ROLE_COO";
    private static final String ROLE_STM = "ROLE_STM";
    private static final String ROLE_PM = "ROLE_PM";
    private static final String ACTIVE = "ACTIVE";
    private static final String ACTIVE_FLAG_Y = "Y";
    private static final String INTERNAL = "INTERNAL";
    private static final String MAHAIT = "MAHAIT";
    private static final String EXTERNAL = "EXTERNAL";
    private static final Set<String> REPORTING_EMPLOYEE_RECRUITMENT_TYPES = Set.of(INTERNAL, MAHAIT);
    /** Types HR may assign a reporting authority to from the bulk / single "change authority" screen. */
    private static final Set<String> ASSIGNABLE_EMPLOYEE_RECRUITMENT_TYPES = Set.of(INTERNAL, MAHAIT, EXTERNAL);
    /** Holders of any of these roles approve leave and tour only for their direct reports. */
    private static final Set<String> DIRECT_REPORT_APPROVER_ROLES = Set.of(
            "ROLE_CFO",
            "ROLE_COO",
            "ROLE_CTO",
            "ROLE_HOD",
            "ROLE_MD");
    private static final Set<String> CELL_AUTHORITY_ROLES = Set.of(
            "ROLE_EMPLOYEE",
            "ROLE_FINANCE",
            "ROLE_CFO",
            "ROLE_COO",
            "ROLE_CTO",
            "ROLE_HOD",
            "ROLE_HR",
            "ROLE_INFRA",
            "ROLE_MD",
            "ROLE_PM",
            "ROLE_STM",
            "ROLE_ADMIN");
    private static final Set<String> HOD_DESIGNATION_NAMES = Set.of(
            "HOD",
            "HEAD OF DEPARTMENT",
            "HEAD OF DEPARTMENT (HOD)");
    private static final Set<String> STM_DESIGNATION_NAMES = Set.of(
            "STM",
            "SENIOR TECHNICAL MANAGER",
            "SENIOR TECHNICAL MANAGER (STM)");
    private static final Set<String> PM_DESIGNATION_NAMES = Set.of(
            "PM",
            "PROJECT MANAGER",
            "PROJECT MANAGER (PM)");
    private static final String HOD_MANAGER_NAME_PATTERN = "%HEAD%OF%DEPARTMENT%";
    private static final String STM_MANAGER_NAME_PATTERN = "%SENIOR%TECHNICAL%MANAGER%";
    private static final String PM_MANAGER_NAME_PATTERN = "%PROJECT%MANAGER%";

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private EmployeeRepository employeeRepository;

    @Autowired
    private PositionMasterRepository positionRepository;

    @Autowired
    private ProjectMstRepository projectRepository;

    @Autowired
    private CellMasterRepository cellMasterRepository;

    @Autowired
    private EmployeeCellMappingRepository employeeCellMappingRepository;

    @Autowired
    private CellReportingAuthorityMappingRepository cellAuthorityMappingRepository;

    @Autowired
    private EmployeeReportingMappingRepository mappingRepository;

    @Autowired
    private EmployeeHierarchyRepository hierarchyRepository;

    @Override
    public List<Map<String, Object>> getHodUsers() {
        Map<Long, String> authorityTypesByUserId = new LinkedHashMap<>();
        addAuthorityUsers(
                authorityTypesByUserId,
                userRepository.findDistinctUserIdsByRoleName(ROLE_HOD),
                TYPE_HOD);
        return toAuthorityOptions(authorityTypesByUserId);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Map<String, Object>> getReportingAuthorities() {
        return toAuthorityOptions(loadReportingAuthorityTypes());
    }

    @Override
    @Transactional(readOnly = true)
    public List<Map<String, Object>> getCellAuthorityUsers() {
        List<EmployeeEntity> employees = employeeRepository
                .findActiveCellAuthorityEmployees(REPORTING_EMPLOYEE_RECRUITMENT_TYPES);
        Map<String, User> usersByEmail = loadActiveUsersByEmployeeEmail(employees);
        Map<String, User> usersByMobile = loadActiveUsersByEmployeeMobile(employees);
        Map<Long, Map.Entry<EmployeeEntity, User>> eligibleUsers = new LinkedHashMap<>();
        for (EmployeeEntity employee : employees) {
            User user = employee.getUser();
            if (user == null) {
                user = usersByEmail.get(normalizeEmail(employee.getEmail()));
            }
            if (user == null) {
                user = usersByMobile.get(normalizeMobileNumber(employee.getMobile()));
            }
            if (user != null && user.getId() != null
                    && Boolean.TRUE.equals(user.getActive())
                    && hasAnyRole(user, CELL_AUTHORITY_ROLES)) {
                eligibleUsers.putIfAbsent(user.getId(), Map.entry(employee, user));
            }
        }
        return eligibleUsers.values().stream()
                .map(entry -> {
                    EmployeeEntity employee = entry.getKey();
                    User user = entry.getValue();
                    Map<String, Object> option = new LinkedHashMap<>();
                    option.put("id", user.getId());
                    option.put("name", employee.getFullName() == null
                            ? user.getName() == null ? "" : user.getName().trim()
                            : employee.getFullName().trim());
                    option.put("roles", formatUserRoles(user));
                    return option;
                })
                .toList();
    }

    private Map<String, User> loadActiveUsersByEmployeeEmail(List<EmployeeEntity> employees) {
        Set<String> emails = employees.stream()
                .filter(employee -> employee.getUser() == null)
                .map(EmployeeEntity::getEmail)
                .map(this::normalizeEmail)
                .filter(email -> !email.isEmpty())
                .collect(Collectors.toSet());
        if (emails.isEmpty()) {
            return Map.of();
        }
        return userRepository.findActiveUsersByNormalizedEmailIn(emails).stream()
                .collect(Collectors.toMap(
                        user -> normalizeEmail(user.getEmail()),
                        user -> user,
                        (first, ignored) -> first));
    }

    private Map<String, User> loadActiveUsersByEmployeeMobile(List<EmployeeEntity> employees) {
        Set<String> mobiles = employees.stream()
                .filter(employee -> employee.getUser() == null)
                .map(EmployeeEntity::getMobile)
                .map(this::normalizeMobileNumber)
                .filter(mobile -> !mobile.isEmpty())
                .collect(Collectors.toSet());
        if (mobiles.isEmpty()) {
            return Map.of();
        }
        return userRepository.findActiveUsersByMobileNumberIn(mobiles).stream()
                .collect(Collectors.toMap(
                        user -> normalizeMobileNumber(user.getMobileNo()),
                        user -> user,
                        (first, ignored) -> first));
    }

    private boolean hasAnyRole(User user, Set<String> roleNames) {
        return user.getRoles() != null && user.getRoles().stream()
                .map(role -> role.getName() == null ? "" : role.getName().trim().toUpperCase(Locale.ROOT))
                .anyMatch(roleNames::contains);
    }

    private String formatUserRoles(User user) {
        if (user.getRoles() == null || user.getRoles().isEmpty()) {
            return "USER";
        }
        String roles = user.getRoles().stream()
                .map(role -> role.getName() == null ? "" : role.getName().trim())
                .filter(role -> !role.isEmpty())
                .map(role -> role.toUpperCase(Locale.ROOT))
                .filter(CELL_AUTHORITY_ROLES::contains)
                .map(role -> role.replaceFirst("^ROLE_", ""))
                .distinct()
                .sorted()
                .collect(Collectors.joining(", "));
        return roles.isEmpty() ? "USER" : roles;
    }

    private Map<Long, String> loadReportingAuthorityTypes() {
        Map<Long, String> authorityTypesByUserId = new LinkedHashMap<>();
        addAuthorityUsers(
                authorityTypesByUserId,
                userRepository.findDistinctUserIdsByRoleName(ROLE_COO),
                TYPE_COO);
        addAuthorityUsers(
                authorityTypesByUserId,
                userRepository.findDistinctUserIdsByRoleName(ROLE_HOD),
                TYPE_HOD);
        addAuthorityUsers(
                authorityTypesByUserId,
                userRepository.findDistinctUserIdsByRoleName(ROLE_STM),
                TYPE_STM);
        addAuthorityUsers(
                authorityTypesByUserId,
                userRepository.findDistinctUserIdsByRoleName(ROLE_PM),
                TYPE_PM);
        addDirectManagerAuthorities(authorityTypesByUserId);
        addOtherEmployeeAuthorities(authorityTypesByUserId);
        return authorityTypesByUserId;
    }

    private void addDirectManagerAuthorities(Map<Long, String> authorityTypesByUserId) {
        addAuthorityEmployees(
                authorityTypesByUserId,
                getActiveManagers(ROLE_STM, STM_DESIGNATION_NAMES, STM_MANAGER_NAME_PATTERN),
                TYPE_STM);
        addAuthorityEmployees(
                authorityTypesByUserId,
                getActiveManagers(ROLE_PM, PM_DESIGNATION_NAMES, PM_MANAGER_NAME_PATTERN),
                TYPE_PM);
    }

    /**
     * Active internal employees with an active account may be assigned as a
     * direct reporting authority even when they do not hold a manager role.
     * Role-based authorities are added first so their more specific type is
     * retained in the selector.
     */
    private void addOtherEmployeeAuthorities(Map<Long, String> authorityTypesByUserId) {
        addAuthorityEmployees(
                authorityTypesByUserId,
                employeeRepository.findActiveCellAuthorityEmployees(REPORTING_EMPLOYEE_RECRUITMENT_TYPES),
                TYPE_OTHER);
    }

    private void addAuthorityUsers(
            Map<Long, String> authorityTypesByUserId,
            List<Long> userIds,
            String authorityType) {
        if (userIds == null) {
            return;
        }
        userIds.stream()
                .filter(userId -> userId != null)
                .forEach(userId -> authorityTypesByUserId.putIfAbsent(userId, authorityType));
    }

    private void addAuthorityEmployees(
            Map<Long, String> authorityTypesByUserId,
            List<EmployeeEntity> employees,
            String authorityType) {
        if (employees == null || employees.isEmpty()) {
            return;
        }

        List<EmployeeEntity> employeesWithoutLinkedUsers = new ArrayList<>();
        for (EmployeeEntity employee : employees) {
            if (employee == null) {
                continue;
            }
            User linkedUser = employee.getUser();
            if (linkedUser != null && linkedUser.getId() != null) {
                authorityTypesByUserId.putIfAbsent(linkedUser.getId(), authorityType);
            } else {
                employeesWithoutLinkedUsers.add(employee);
            }
        }
        if (employeesWithoutLinkedUsers.isEmpty()) {
            return;
        }

        Map<String, User> activeUsersByEmail = new HashMap<>();
        Set<String> normalizedEmails = employeesWithoutLinkedUsers.stream()
                .map(EmployeeEntity::getEmail)
                .map(this::normalizeEmail)
                .filter(email -> !email.isEmpty())
                .collect(Collectors.toSet());
        if (!normalizedEmails.isEmpty()) {
            userRepository.findActiveUsersByNormalizedEmailIn(normalizedEmails)
                    .forEach(user -> activeUsersByEmail.putIfAbsent(
                            normalizeEmail(user.getEmail()),
                            user));
        }

        Map<String, User> activeUsersByMobile = new HashMap<>();
        Set<String> mobileNumbers = employeesWithoutLinkedUsers.stream()
                .map(EmployeeEntity::getMobile)
                .map(this::normalizeMobileNumber)
                .filter(mobile -> !mobile.isEmpty())
                .collect(Collectors.toSet());
        if (!mobileNumbers.isEmpty()) {
            userRepository.findActiveUsersByMobileNumberIn(mobileNumbers)
                    .forEach(user -> activeUsersByMobile.putIfAbsent(
                            normalizeMobileNumber(user.getMobileNo()),
                            user));
        }

        int unresolvedEmployees = 0;
        for (EmployeeEntity employee : employeesWithoutLinkedUsers) {
            User matchedUser = activeUsersByEmail.get(normalizeEmail(employee.getEmail()));
            if (matchedUser == null) {
                matchedUser = activeUsersByMobile.get(normalizeMobileNumber(employee.getMobile()));
            }
            if (matchedUser != null && matchedUser.getId() != null) {
                authorityTypesByUserId.putIfAbsent(matchedUser.getId(), authorityType);
            } else {
                unresolvedEmployees++;
            }
        }
        if (unresolvedEmployees > 0) {
            log.debug("Excluded {} {} employee(s) without a linked or matching active user account.",
                    unresolvedEmployees, authorityType);
        }
    }

    private String normalizeEmail(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }

    private String normalizeMobileNumber(String mobileNumber) {
        return mobileNumber == null ? "" : mobileNumber.trim();
    }

    private List<Map<String, Object>> toAuthorityOptions(Map<Long, String> authorityTypesByUserId) {
        if (authorityTypesByUserId == null || authorityTypesByUserId.isEmpty()) {
            return List.of();
        }
        return userRepository.findAllById(authorityTypesByUserId.keySet()).stream()
                .filter(user -> Boolean.TRUE.equals(user.getActive()))
                .sorted(Comparator
                        .comparingInt((User user) ->
                                authorityTypeRank(authorityTypesByUserId.get(user.getId())))
                        .thenComparing(user -> user.getName() == null ? "" : user.getName(),
                                String.CASE_INSENSITIVE_ORDER))
                .map(user -> {
                    String authorityType = authorityTypesByUserId.get(user.getId());
                    Map<String, Object> option = new HashMap<>();
                    option.put("id", user.getId());
                    option.put("name", formatAuthorityName(user));
                    option.put("authorityType", authorityType);
                    return option;
                })
                .toList();
    }

    private int authorityTypeRank(String authorityType) {
        return switch (authorityType) {
            case TYPE_COO -> 0;
            case TYPE_HOD -> 1;
            case TYPE_STM -> 2;
            case TYPE_PM -> 3;
            case TYPE_OTHER -> 4;
            default -> Integer.MAX_VALUE;
        };
    }

    private String formatAuthorityName(User user) {
        String name = user.getName() == null ? "" : user.getName();
        return user.getEmail() == null || user.getEmail().isBlank()
                ? name
                : name + " (" + user.getEmail() + ")";
    }

    @Override
    public List<Map<String, Object>> getManagersByType(String type) {
        if (type == null || type.isBlank()) {
            throw new IllegalArgumentException("Manager type is required.");
        }

        String normalizedType = normalizeManagerType(type);
        List<EmployeeEntity> managers = getManagersForType(normalizedType);

        Map<Long, User> mappedHodsByEmployeeId = TYPE_PM.equals(normalizedType)
                ? getMappedHodsByEmployeeId(managers)
                : Map.of();
        Map<Long, EmployeeReportingMappingEntity> reportingMappingsByEmployeeId =
                getLatestReportingMappingsByEmployeeId(managers);
        
        return managers.stream()
                .map(e -> {
                    User mappedHod = mappedHodsByEmployeeId.get(e.getEmployeeId());
                    EmployeeReportingMappingEntity reportingMapping =
                            reportingMappingsByEmployeeId.get(e.getEmployeeId());
                    Map<String, Object> map = new HashMap<>();
                    map.put("id", e.getEmployeeId());
                    map.put("name", buildManagerDisplayName(e, mappedHod));
                    if (mappedHod != null) {
                        map.put("mappedHodUserId", mappedHod.getId());
                        map.put("mappedHodName", mappedHod.getName());
                    }
                    map.put("mapped", reportingMapping != null);
                    if (reportingMapping != null) {
                        map.put("mappedAuthorityUserId", reportingMapping.getHodUserId());
                        map.put("mappedManagerType", reportingMapping.getManagerType());
                    }
                    return map;
                }).collect(Collectors.toList());
    }

    private Map<Long, EmployeeReportingMappingEntity> getLatestReportingMappingsByEmployeeId(
            List<EmployeeEntity> employees) {
        Set<Long> employeeIds = employees.stream()
                .map(EmployeeEntity::getEmployeeId)
                .filter(id -> id != null)
                .collect(Collectors.toSet());
        if (employeeIds.isEmpty()) {
            return Map.of();
        }

        return getLatestReportingMappingsByEmployeeId(mappingRepository.findByEmployeeIdIn(employeeIds));
    }

    private Map<Long, EmployeeReportingMappingEntity> getLatestReportingMappingsByEmployeeId(
            Iterable<EmployeeReportingMappingEntity> mappings) {
        Map<Long, EmployeeReportingMappingEntity> mappingsByEmployeeId = new HashMap<>();
        for (EmployeeReportingMappingEntity mapping : mappings) {
            if (mapping == null || mapping.getEmployeeId() == null) {
                continue;
            }
            mappingsByEmployeeId.merge(
                    mapping.getEmployeeId(),
                    mapping,
                    (existing, current) -> isLaterMapping(current, existing) ? current : existing);
        }
        return mappingsByEmployeeId;
    }

    private boolean isLaterMapping(
            EmployeeReportingMappingEntity current,
            EmployeeReportingMappingEntity existing) {
        if (current.getMappingId() == null) {
            return false;
        }
        return existing.getMappingId() == null
                || current.getMappingId() > existing.getMappingId();
    }

    private List<EmployeeEntity> getManagersForType(String normalizedType) {
        return switch (normalizedType) {
            case TYPE_HOD -> getActiveManagers(ROLE_HOD, HOD_DESIGNATION_NAMES, HOD_MANAGER_NAME_PATTERN);
            case TYPE_STM -> getActiveManagers(ROLE_STM, STM_DESIGNATION_NAMES, STM_MANAGER_NAME_PATTERN);
            case TYPE_PM -> getActiveManagers(ROLE_PM, PM_DESIGNATION_NAMES, PM_MANAGER_NAME_PATTERN);
            case TYPE_OTHER -> employeeRepository.findActiveEmployeesNotMappedAsReportingManagers();
            default -> throw new IllegalArgumentException("Unsupported manager type: " + normalizedType);
        };
    }

    private String buildManagerDisplayName(EmployeeEntity employee, User mappedHod) {
        String displayName = employee.getFullName() + " (" + employee.getEmployeeCode() + ")";
        if (mappedHod != null) {
            displayName += " - Mapped HOD: " + mappedHod.getName();
        }
        return displayName;
    }

    private Map<Long, User> getMappedHodsByEmployeeId(List<EmployeeEntity> managers) {
        try {
            return loadMappedHodsByEmployeeId(managers);
        } catch (RuntimeException ex) {
            log.warn("Unable to enrich PM manager options with mapped HOD details.", ex);
            return Map.of();
        }
    }

    private Map<Long, User> loadMappedHodsByEmployeeId(List<EmployeeEntity> managers) {
        Set<Long> managerEmployeeIds = managers.stream()
                .map(EmployeeEntity::getEmployeeId)
                .filter(id -> id != null)
                .collect(Collectors.toSet());
        if (managerEmployeeIds.isEmpty()) {
            return Map.of();
        }

        Map<Long, EmployeeReportingHodProjection> latestMappingsByEmployeeId =
                latestMappingsByEmployeeId(mappingRepository.findHodReferencesByEmployeeIdIn(managerEmployeeIds));
        if (latestMappingsByEmployeeId.isEmpty()) {
            return Map.of();
        }

        Set<Long> hodUserIds = latestMappingsByEmployeeId.values().stream()
                .map(EmployeeReportingHodProjection::getHodUserId)
                .collect(Collectors.toSet());
        Map<Long, User> hodUsersById = userRepository.findAllById(hodUserIds).stream()
                .collect(Collectors.toMap(User::getId, user -> user));

        Map<Long, User> mappedHodsByEmployeeId = new HashMap<>();
        latestMappingsByEmployeeId.forEach((employeeId, mapping) -> {
            User hod = hodUsersById.get(mapping.getHodUserId());
            if (hod != null) {
                mappedHodsByEmployeeId.put(employeeId, hod);
            }
        });
        return mappedHodsByEmployeeId;
    }

    private Map<Long, EmployeeReportingHodProjection> latestMappingsByEmployeeId(
            List<EmployeeReportingHodProjection> mappings) {
        if (mappings == null || mappings.isEmpty()) {
            return Map.of();
        }

        Map<Long, EmployeeReportingHodProjection> latestMappingsByEmployeeId = new HashMap<>();
        for (EmployeeReportingHodProjection mapping : mappings) {
            if (mapping == null || mapping.getEmployeeId() == null || mapping.getHodUserId() == null) {
                continue;
            }
            latestMappingsByEmployeeId.merge(
                    mapping.getEmployeeId(),
                    mapping,
                    (existing, current) -> isAfter(current, existing) ? current : existing);
        }
        return latestMappingsByEmployeeId;
    }

    private boolean isAfter(EmployeeReportingHodProjection current, EmployeeReportingHodProjection existing) {
        Long currentId = current.getMappingId();
        Long existingId = existing.getMappingId();
        if (currentId == null) {
            return false;
        }
        if (existingId == null) {
            return true;
        }
        return currentId > existingId;
    }

    private List<EmployeeEntity> getActiveManagers(
            String roleName,
            Set<String> managerNames,
            String managerNamePattern) {
        List<EmployeeEntity> roleOrDesignationManagers =
                findActiveRoleOrDesignationManagers(roleName, managerNames, managerNamePattern);
        List<EmployeeEntity> positionManagers =
                findFilledActivePositionManagers(roleName, managerNames, managerNamePattern);

        Map<Long, EmployeeEntity> uniqueManagers = new HashMap<>();
        addManagers(uniqueManagers, roleOrDesignationManagers);
        addManagers(uniqueManagers, positionManagers);
        return uniqueManagers.values().stream()
                .sorted(Comparator
                        .<EmployeeEntity, String>comparing(
                                e -> e.getFullName() == null ? "" : e.getFullName(),
                                String.CASE_INSENSITIVE_ORDER)
                        .thenComparing(EmployeeEntity::getEmployeeId))
                .toList();
    }

    private List<EmployeeEntity> findActiveRoleOrDesignationManagers(
            String roleName,
            Set<String> managerNames,
            String managerNamePattern) {
        try {
            return employeeRepository.findActiveEmployeesByRoleNameOrDesignationNames(
                    roleName, managerNames, managerNamePattern);
        } catch (RuntimeException ex) {
            log.warn("Unable to load managers from role/designation source for roleName={}.", roleName, ex);
            return List.of();
        }
    }

    private List<EmployeeEntity> findFilledActivePositionManagers(
            String roleName,
            Set<String> managerNames,
            String managerNamePattern) {
        try {
            return positionRepository.findFilledActiveEmployeesByManagerNames(
                    managerNames,
                    managerNamePattern,
                    roleName,
                    OrganizationRecordStatus.ACTIVE,
                    PositionStatus.FILLED,
                    ACTIVE);
        } catch (RuntimeException ex) {
            log.warn("Unable to load managers from organization position source.", ex);
            return List.of();
        }
    }

    private void addManagers(Map<Long, EmployeeEntity> uniqueManagers, List<EmployeeEntity> managers) {
        if (managers == null) {
            return;
        }
        for (EmployeeEntity manager : managers) {
            if (manager != null && manager.getEmployeeId() != null) {
                uniqueManagers.putIfAbsent(manager.getEmployeeId(), manager);
            }
        }
    }

    @Override
    public List<Map<String, Object>> getProjects() {
        List<ProjectMst> projects = projectRepository.findByActiveFlagIgnoreCaseOrderByProjectNameAsc(ACTIVE_FLAG_Y);
        return projects.stream().map(p -> {
            Map<String, Object> map = new HashMap<>();
            map.put("id", p.getProjectId());
            map.put("name", p.getProjectName());
            return map;
        }).collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<Map<String, Object>> getInternalEmployees(
            Long includeEmployeeId,
            Long hodUserId,
            String managerType,
            Long managerEmployeeId) {
        if (TYPE_OTHER.equalsIgnoreCase(managerType) && hodUserId == null) {
            throw new IllegalArgumentException(
                    "Please select a reporting authority before selecting Other Employees.");
        }

        Long authorityEmployeeId = null;
        if (hodUserId != null) {
            requireReportingAuthority(hodUserId);
            authorityEmployeeId = employeeRepository.findByUser_Id(hodUserId)
                    .map(EmployeeEntity::getEmployeeId)
                    .orElse(null);
        }

        List<EmployeeEntity> employees = employeeRepository
                .findActiveEmployeesByRecruitmentTypes(REPORTING_EMPLOYEE_RECRUITMENT_TYPES);
        Map<Long, EmployeeReportingMappingEntity> mappingsByEmployeeId =
                getLatestReportingMappingsByEmployeeId(employees);
        Long excludedAuthorityEmployeeId = authorityEmployeeId;
        return employees.stream()
                .filter(e -> {
                    EmployeeReportingMappingEntity mapping = mappingsByEmployeeId.get(e.getEmployeeId());
                    return mapping == null
                            || e.getEmployeeId().equals(includeEmployeeId)
                            || reportsDirectlyToAuthority(mapping, hodUserId);
                })
                .filter(e -> excludedAuthorityEmployeeId == null
                        || !excludedAuthorityEmployeeId.equals(e.getEmployeeId()))
                .filter(e -> managerEmployeeId == null
                        || !managerEmployeeId.equals(e.getEmployeeId()))
                .sorted(Comparator.comparing(
                        e -> e.getFullName() == null ? "" : e.getFullName(),
                        String.CASE_INSENSITIVE_ORDER))
                .map(e -> {
                    Map<String, Object> map = new HashMap<>();
                    map.put("id", e.getEmployeeId());
                    String designationName = (e.getDesignation() != null) ? e.getDesignation().getDesignationName() : "";
                    String displayName = e.getFullName() + " (" + e.getEmployeeCode() + ")";
                    if (designationName != null && !designationName.isBlank()) {
                        displayName += " - " + designationName;
                    }
                    map.put("name", displayName);
                    EmployeeReportingMappingEntity mapping = mappingsByEmployeeId.get(e.getEmployeeId());
                    map.put("mapped", mapping != null);
                    if (mapping != null) {
                        boolean directReport = reportsDirectlyToAuthority(mapping, hodUserId);
                        map.put("mappedAuthorityUserId", mapping.getHodUserId());
                        map.put("mappedManagerType", mapping.getManagerType());
                        map.put("mappedManagerEmployeeId", mapping.getManagerEmployeeId());
                        map.put("directAuthorityReport", directReport);
                        map.put("canAssignManager", directReport && managerEmployeeId != null);
                    }
                    return map;
                }).collect(Collectors.toList());
    }

    private boolean reportsDirectlyToAuthority(EmployeeReportingMappingEntity mapping, Long authorityUserId) {
        return authorityUserId != null
                && authorityUserId.equals(mapping.getHodUserId())
                && mapping.getManagerEmployeeId() == null;
    }

    @Override
    @Transactional(readOnly = true)
    public List<Map<String, Object>> getAllMappings() {
        List<EmployeeReportingMappingEntity> mappings = mappingRepository.findAll();
        List<Map<String, Object>> result = new ArrayList<>();
        
        List<EmployeeEntity> employees = employeeRepository.findAll();
        Map<Long, EmployeeEntity> empMap = employees.stream().collect(Collectors.toMap(EmployeeEntity::getEmployeeId, e -> e));
        
        List<User> users = userRepository.findAll();
        Map<Long, User> userMap = users.stream().collect(Collectors.toMap(User::getId, u -> u));
        
        List<ProjectMst> projects = projectRepository.findAll();
        Map<Long, ProjectMst> projMap = projects.stream().collect(Collectors.toMap(ProjectMst::getProjectId, p -> p));

        for(EmployeeReportingMappingEntity m : mappings) {
           Map<String, Object> map = new HashMap<>();
           map.put("mappingId", m.getMappingId());
           map.put("employeeId", m.getEmployeeId());
           
           EmployeeEntity emp = empMap.get(m.getEmployeeId());
           map.put("employeeMissing", emp == null);
           String employeeName = "Employee record missing (ID " + m.getEmployeeId() + ")";
           if (emp != null) {
               String designationName = (emp.getDesignation() != null) ? emp.getDesignation().getDesignationName() : "";
               employeeName = emp.getFullName() + " (" + emp.getEmployeeCode() + ")";
               if (designationName != null && !designationName.isBlank()) {
                   employeeName += " - " + designationName;
               }
           }
           map.put("employeeName", employeeName);
           
           map.put("projectId", m.getProjectId());
           ProjectMst proj = projMap.get(m.getProjectId());
           map.put("projectName", proj != null ? proj.getProjectName() : "");

           map.put("managerType", m.getManagerType());
           map.put("hodUserId", m.getHodUserId());
           User authority = userMap.get(m.getHodUserId());
           String authorityType = resolveAuthorityType(authority);
           String mappedManagerType = m.getManagerType() == null
                   ? null
                   : m.getManagerType().trim().toUpperCase(Locale.ROOT);
           if (authorityType == null && isDirectManagerAuthority(mappedManagerType)) {
               authorityType = mappedManagerType;
           }
           String displayAuthorityType = authorityType != null ? authorityType : TYPE_HOD;
           map.put("authorityType", displayAuthorityType);
           map.put("authorityName", authority != null ? authority.getName() : "");
           map.put("hodName", authority != null ? authority.getName() : "");

           map.put("managerEmployeeId", m.getManagerEmployeeId());
           if (m.getManagerEmployeeId() == null) {
               map.put("managerName", authority != null
                       ? "Directly Reports to " + displayAuthorityType + " - " + authority.getName()
                       : "Directly Reports to Reporting Authority");
           } else {
               EmployeeEntity mgr = empMap.get(m.getManagerEmployeeId());
               map.put("managerName", mgr != null
                       ? mgr.getFullName() + " (" + mgr.getEmployeeCode() + ")"
                       : "");
           }
           
           result.add(map);
        }
        return result;
    }

    @Override
    @Transactional(readOnly = true)
    public List<Map<String, Object>> getEmployeeReportingAssignments() {
        List<EmployeeEntity> employees = employeeRepository
                .findActiveEmployeesByRecruitmentTypes(ASSIGNABLE_EMPLOYEE_RECRUITMENT_TYPES);
        if (employees.isEmpty()) {
            return List.of();
        }

        Set<Long> employeeIds = employees.stream()
                .map(EmployeeEntity::getEmployeeId)
                .filter(id -> id != null)
                .collect(Collectors.toSet());
        Map<Long, EmployeeEntity> employeesById = employees.stream()
                .filter(employee -> employee.getEmployeeId() != null)
                .collect(Collectors.toMap(EmployeeEntity::getEmployeeId, employee -> employee));
        List<EmployeeReportingMappingEntity> relevantMappings = mappingRepository.findByEmployeeIdIn(employeeIds);
        Map<Long, EmployeeReportingMappingEntity> explicitMappings =
                getLatestReportingMappingsByEmployeeId(relevantMappings);

        List<EmployeeCellMappingEntity> employeeCellMappings = employeeCellMappingRepository
                .findByEmployeeEmployeeIdInOrderByEmployeeEmployeeIdAsc(employeeIds);
        Map<Long, EmployeeCellMappingEntity> cellsByEmployeeId = employeeCellMappings.stream()
                .filter(mapping -> mapping.getEmployee() != null
                        && mapping.getEmployee().getEmployeeId() != null
                        && mapping.getCell() != null)
                .collect(Collectors.toMap(
                        mapping -> mapping.getEmployee().getEmployeeId(),
                        mapping -> mapping,
                        (first, ignored) -> first));

        Set<Long> cellIds = employeeCellMappings.stream()
                .filter(mapping -> mapping.getCell() != null && mapping.getCell().getCellId() != null)
                .map(mapping -> mapping.getCell().getCellId())
                .collect(Collectors.toSet());
        Map<Long, CellReportingAuthorityMappingEntity> cellAuthorities = cellIds.isEmpty()
                ? Map.of()
                : cellAuthorityMappingRepository.findByCellCellIdIn(cellIds).stream()
                        .collect(Collectors.toMap(
                                mapping -> mapping.getCell().getCellId(),
                                mapping -> mapping,
                                this::primaryCellAuthority));

        Set<Long> authorityUserIds = new LinkedHashSet<>();
        explicitMappings.values().stream()
                .map(EmployeeReportingMappingEntity::getHodUserId)
                .filter(id -> id != null)
                .forEach(authorityUserIds::add);
        cellAuthorities.values().stream()
                .map(CellReportingAuthorityMappingEntity::getAuthorityUserId)
                .filter(id -> id != null)
                .forEach(authorityUserIds::add);
        Map<Long, User> authoritiesById = authorityUserIds.isEmpty()
                ? Map.of()
                : userRepository.findAllById(authorityUserIds).stream()
                        .collect(Collectors.toMap(User::getId, user -> user));
        Map<Long, String> authorityTypesByUserId = loadReportingAuthorityTypes();

        Set<Long> reportingManagerIds = relevantMappings.stream()
                .map(EmployeeReportingMappingEntity::getManagerEmployeeId)
                .filter(id -> id != null)
                .collect(Collectors.toSet());
        explicitMappings.forEach((employeeId, mapping) -> {
            String type = normalizeManagerType(mapping.getManagerType());
            if (mapping.getManagerEmployeeId() == null
                    && (TYPE_HOD.equals(type) || TYPE_STM.equals(type) || TYPE_PM.equals(type))) {
                reportingManagerIds.add(employeeId);
            }
        });

        return employees.stream().map(employee -> {
            Long employeeId = employee.getEmployeeId();
            EmployeeReportingMappingEntity explicit = explicitMappings.get(employeeId);
            EmployeeCellMappingEntity employeeCell = cellsByEmployeeId.get(employeeId);
            CellReportingAuthorityMappingEntity cellAuthority = employeeCell == null
                    ? null
                    : cellAuthorities.get(employeeCell.getCell().getCellId());

            Long authorityUserId = explicit != null
                    ? explicit.getHodUserId()
                    : cellAuthority == null ? null : cellAuthority.getAuthorityUserId();
            User authority = authorityUserId == null ? null : authoritiesById.get(authorityUserId);
            String resolvedAuthorityType = resolveAuthorityType(authority, authorityTypesByUserId);
            String authorityType = resolvedAuthorityType == null ? "" : resolvedAuthorityType;

            EmployeeEntity directManager = explicit == null || explicit.getManagerEmployeeId() == null
                    ? null
                    : employeesById.get(explicit.getManagerEmployeeId());
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("employeeId", employeeId);
            row.put("employeeUserId", employee.getUser() == null ? null : employee.getUser().getId());
            row.put("employeeName", formatEmployeeName(employee));
            row.put("recruitmentType", employee.getRecruitmentType() == null
                    ? "" : employee.getRecruitmentType().trim().toUpperCase(Locale.ROOT));
            row.put("reportingManager", reportingManagerIds.contains(employeeId));
            row.put("mappingSource", explicit != null ? "EMPLOYEE" : cellAuthority != null ? "CELL" : "NONE");
            row.put("cellName", employeeCell == null ? "" : employeeCell.getCell().getCellName());
            row.put("authorityUserId", authorityUserId);
            row.put("authorityType", authorityType);
            row.put("authorityName", authority == null ? "" : formatAuthorityName(authority));
            row.put("managerType", explicit == null ? "" : explicit.getManagerType());
            row.put("managerEmployeeId", explicit == null ? null : explicit.getManagerEmployeeId());
            row.put("managerName", directManager == null ? "" : formatEmployeeName(directManager));
            return row;
        }).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<Map<String, Object>> getCellReportingMappings() {
        List<CellMaster> cells = cellMasterRepository
                .findByActiveFlagIgnoreCaseAndWing_ActiveFlagIgnoreCaseOrderByCellNameAsc(
                        ACTIVE_FLAG_Y, ACTIVE_FLAG_Y);
        if (cells.isEmpty()) {
            return List.of();
        }

        Map<Long, Long> employeeCounts = toEmployeeCounts(
                employeeCellMappingRepository.summarizeActiveEmployeesByCell(ACTIVE_FLAG_Y, ACTIVE));
        Map<Long, Long> fallbackEmployeeCounts = toEmployeeCounts(
                employeeCellMappingRepository.summarizeActiveEmployeesWithoutExplicitReportingByCell(
                        ACTIVE_FLAG_Y, ACTIVE));
        Map<Long, List<CellReportingAuthorityMappingEntity>> mappingsByCellId =
                cellAuthorityMappingRepository.findAllByOrderByCellCellNameAscAuthorityLevelAsc().stream()
                        .collect(Collectors.groupingBy(
                                mapping -> mapping.getCell().getCellId(),
                                LinkedHashMap::new,
                                Collectors.toList()));

        Set<Long> authorityUserIds = mappingsByCellId.values().stream()
                .flatMap(List::stream)
                .map(CellReportingAuthorityMappingEntity::getAuthorityUserId)
                .collect(Collectors.toSet());
        Map<Long, User> authoritiesById = userRepository.findAllById(authorityUserIds).stream()
                .collect(Collectors.toMap(User::getId, user -> user));
        Map<Long, String> authorityTypesByUserId = loadReportingAuthorityTypes();

        return cells.stream().map(cell -> {
            List<CellReportingAuthorityMappingEntity> mappings = mappingsByCellId
                    .getOrDefault(cell.getCellId(), List.of());
            CellReportingAuthorityMappingEntity mapping = mappings.isEmpty() ? null : mappings.get(0);
            User authority = mapping == null ? null : authoritiesById.get(mapping.getAuthorityUserId());
            List<Map<String, Object>> authorities = mappings.stream().map(levelMapping -> {
                User levelAuthority = authoritiesById.get(levelMapping.getAuthorityUserId());
                Map<String, Object> authorityRow = new LinkedHashMap<>();
                authorityRow.put("mappingId", levelMapping.getMappingId());
                authorityRow.put("authorityLevel", levelMapping.getAuthorityLevel());
                authorityRow.put("authorityUserId", levelMapping.getAuthorityUserId());
                authorityRow.put("authorityName",
                        levelAuthority == null ? "" : formatAuthorityName(levelAuthority));
                authorityRow.put("authorityType",
                        levelAuthority == null ? "" : defaultAuthorityType(
                                resolveAuthorityType(levelAuthority, authorityTypesByUserId)));
                return authorityRow;
            }).toList();
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("cellId", cell.getCellId());
            row.put("cellName", cell.getCellName());
            row.put("wingName", cell.getWing() == null ? "" : cell.getWing().getWingName());
            row.put("employeeCount", employeeCounts.getOrDefault(cell.getCellId(), 0L));
            row.put("fallbackEmployeeCount", fallbackEmployeeCounts.getOrDefault(cell.getCellId(), 0L));
            row.put("mapped", mapping != null);
            row.put("authorityCount", authorities.size());
            row.put("authorities", authorities);
            row.put("mappingId", mapping == null ? null : mapping.getMappingId());
            row.put("authorityLevel", mapping == null ? null : mapping.getAuthorityLevel());
            row.put("authorityUserId", mapping == null ? null : mapping.getAuthorityUserId());
            row.put("authorityName", authority == null ? "" : formatAuthorityName(authority));
            row.put("authorityType",
                    authority == null ? "" : defaultAuthorityType(
                            resolveAuthorityType(authority, authorityTypesByUserId)));
            return row;
        }).toList();
    }

    private Map<Long, Long> toEmployeeCounts(List<EmployeeCellCountProjection> projections) {
        if (projections == null || projections.isEmpty()) {
            return Map.of();
        }
        return projections.stream().collect(Collectors.toMap(
                EmployeeCellCountProjection::getCellId,
                projection -> projection.getEmployeeCount() == null ? 0L : projection.getEmployeeCount()));
    }

    @Override
    @Transactional
    public void saveMapping(Long hodUserId, String managerType, Long managerEmployeeId, Long projectId, List<Long> employeeIds) {
        MappingRequest request = validateRequest(
                hodUserId, managerType, managerEmployeeId, projectId, employeeIds);

        List<EmployeeReportingMappingEntity> existingMappings =
                mappingRepository.findByEmployeeIdIn(request.employeeIds());
        Map<Long, EmployeeReportingMappingEntity> existingByEmployeeId = new HashMap<>();
        for (EmployeeReportingMappingEntity existing : existingMappings) {
            if (request.managerEmployeeId() == null
                    || !reportsDirectlyToAuthority(existing, request.hodUserId())
                    || existingByEmployeeId.putIfAbsent(existing.getEmployeeId(), existing) != null) {
                throw new IllegalStateException("Employee already has an active reporting mapping.");
            }
        }

        List<EmployeeReportingMappingEntity> mappings = request.employeeIds().stream()
                .map(employeeId -> {
                    EmployeeReportingMappingEntity mapping = existingByEmployeeId.get(employeeId);
                    return toEntity(mapping == null ? new EmployeeReportingMappingEntity() : mapping,
                            request, employeeId);
                })
                .toList();
        mappingRepository.saveAll(mappings);
        log.info("Saved {} reporting mapping(s) for authority userId={} and managerType={}",
                mappings.size(), request.hodUserId(), request.managerType());
    }

    @Override
    @Transactional
    public void assignProjectReporting(Long employeeId, Long projectId, Long authorityUserId,
            String managerType, Long managerEmployeeId) {
        String authorityType = requireReportingAuthority(authorityUserId);
        String type = managerEmployeeId == null
                ? (isDirectManagerAuthority(authorityType) ? authorityType : TYPE_OTHER)
                : normalizeManagerType(managerType);
        if (managerEmployeeId != null && getManagersForType(type).stream()
                .noneMatch(manager -> managerEmployeeId.equals(manager.getEmployeeId()))) {
            throw new IllegalArgumentException("Select an eligible reporting manager.");
        }
        MappingRequest request = validateRequest(authorityUserId, type, managerEmployeeId, projectId,
                List.of(employeeId), authorityType, true);
        if (mappingRepository.findByEmployeeId(employeeId) != null) {
            throw new IllegalArgumentException("Employee already has an active reporting mapping.");
        }
        EmployeeReportingMappingEntity mapping = toEntity(new EmployeeReportingMappingEntity(), request, employeeId);
        mapping.setProjectId(projectId);
        mappingRepository.save(mapping);
    }

    @Override
    @Transactional
    public void updateMapping(
            Long mappingId,
            Long hodUserId,
            String managerType,
            Long managerEmployeeId,
            Long projectId,
            Long employeeId) {
        if (mappingId == null) {
            throw new IllegalArgumentException("Mapping ID is required for editing.");
        }
        MappingRequest request = validateRequest(
                hodUserId, managerType, managerEmployeeId, projectId, List.of(employeeId));
        EmployeeReportingMappingEntity mapping = mappingRepository.findById(mappingId)
                .orElseThrow(() -> new IllegalArgumentException("Reporting mapping was not found."));

        EmployeeReportingMappingEntity duplicate = mappingRepository.findByEmployeeId(employeeId);
        if (duplicate != null && !mappingId.equals(duplicate.getMappingId())) {
            throw new IllegalStateException("Employee already has an active reporting mapping.");
        }

        mappingRepository.save(toEntity(mapping, request, employeeId));
        log.info("Updated reporting mappingId={} for employeeId={}", mappingId, employeeId);
    }

    @Override
    @Transactional
    public void changeReportingAuthority(
            Long employeeId,
            Long authorityUserId,
            String managerType,
            Long managerEmployeeId) {
        if (employeeId == null) {
            throw new IllegalArgumentException("Employee selection is required.");
        }
        MappingRequest request = validateAuthorityChange(
                List.of(employeeId), authorityUserId, managerType, managerEmployeeId);
        EmployeeReportingMappingEntity mapping = mappingRepository
                .findFirstByEmployeeIdOrderByMappingIdDesc(employeeId)
                .orElseGet(EmployeeReportingMappingEntity::new);
        mappingRepository.save(toEntity(mapping, request, employeeId));
        log.info(
                "Changed reporting assignment for employeeId={} to authorityUserId={}, managerType={}, managerEmployeeId={}",
                employeeId, authorityUserId, request.managerType(), request.managerEmployeeId());
    }

    @Override
    @Transactional
    public int changeReportingAuthorities(List<Long> employeeIds, Long authorityUserId,
            String managerType, Long managerEmployeeId) {
        MappingRequest request = validateAuthorityChange(
                employeeIds, authorityUserId, managerType, managerEmployeeId);
        Map<Long, EmployeeReportingMappingEntity> latest = getLatestReportingMappingsByEmployeeId(
                mappingRepository.findByEmployeeIdIn(request.employeeIds()));
        List<EmployeeReportingMappingEntity> changes = request.employeeIds().stream().map(id -> {
            EmployeeReportingMappingEntity mapping = latest.getOrDefault(id, new EmployeeReportingMappingEntity());
            mapping.setEmployeeId(id);
            mapping.setHodUserId(request.hodUserId());
            mapping.setManagerType(request.managerType());
            mapping.setManagerEmployeeId(request.managerEmployeeId());
            return mapping;
        }).toList();
        mappingRepository.saveAll(changes);
        return changes.size();
    }

    private MappingRequest validateAuthorityChange(List<Long> employeeIds, Long authorityUserId,
            String managerType, Long managerEmployeeId) {
        if (authorityUserId == null) {
            throw new IllegalArgumentException("Reporting authority selection is required.");
        }
        String authorityType = requireReportingAuthority(authorityUserId);
        String requestedManagerType = managerType == null ? "" : managerType.trim();
        if (!requestedManagerType.isEmpty() && managerEmployeeId == null) {
            throw new IllegalArgumentException("Please select a manager for the selected manager type.");
        }
        if (requestedManagerType.isEmpty() && managerEmployeeId != null) {
            throw new IllegalArgumentException("Please select the manager type.");
        }
        String effectiveManagerType = requestedManagerType.isEmpty()
                ? (isDirectManagerAuthority(authorityType) ? authorityType : null)
                : requestedManagerType;
        return validateRequest(
                authorityUserId,
                effectiveManagerType,
                managerEmployeeId,
                null,
                employeeIds,
                authorityType,
                true,
                ASSIGNABLE_EMPLOYEE_RECRUITMENT_TYPES);
    }

    @Override
    @Transactional
    public void saveCellReportingMapping(
            Long mappingId, Long cellId, Integer authorityLevel, Long authorityUserId) {
        if (cellId == null) {
            throw new IllegalArgumentException("Cell selection is required.");
        }
        int normalizedAuthorityLevel = normalizeAuthorityLevel(authorityLevel);
        if (authorityUserId == null) {
            throw new IllegalArgumentException("Reporting authority selection is required.");
        }

        CellMaster cell = cellMasterRepository.findByCellId(cellId)
                .orElseThrow(() -> new IllegalArgumentException("Selected cell was not found."));
        if (!ACTIVE_FLAG_Y.equalsIgnoreCase(cell.getActiveFlag())
                || cell.getWing() == null
                || !ACTIVE_FLAG_Y.equalsIgnoreCase(cell.getWing().getActiveFlag())) {
            throw new IllegalArgumentException("Only an active cell in an active wing can be mapped.");
        }
        requireActiveUser(authorityUserId);

        List<CellReportingAuthorityMappingEntity> existingMappings = cellAuthorityMappingRepository
                .findByCellCellIdOrderByAuthorityLevelAsc(cellId);
        boolean authorityAlreadyMapped = existingMappings.stream()
                .anyMatch(existing -> authorityUserId.equals(existing.getAuthorityUserId())
                        && (mappingId == null || !mappingId.equals(existing.getMappingId())));
        if (authorityAlreadyMapped) {
            throw new IllegalArgumentException(
                    "The selected authority is already assigned to this cell.");
        }

        CellReportingAuthorityMappingEntity mapping;
        if (mappingId != null) {
            mapping = cellAuthorityMappingRepository.findById(mappingId)
                    .orElseThrow(() -> new IllegalArgumentException("Selected cell authority mapping was not found."));
            if (mapping.getCell() == null
                    || !cellId.equals(mapping.getCell().getCellId())
                    || !Integer.valueOf(normalizedAuthorityLevel).equals(mapping.getAuthorityLevel())) {
                throw new IllegalArgumentException("The selected authority mapping does not belong to this cell and level.");
            }
        } else if (normalizedAuthorityLevel == 1) {
            mapping = cellAuthorityMappingRepository
                    .findFirstByCellCellIdAndAuthorityLevelOrderByMappingIdAsc(cellId, 1)
                    .orElseGet(CellReportingAuthorityMappingEntity::new);
        } else {
            mapping = new CellReportingAuthorityMappingEntity();
        }
        mapping.setCell(cell);
        mapping.setAuthorityLevel(normalizedAuthorityLevel);
        mapping.setAuthorityUserId(authorityUserId);
        cellAuthorityMappingRepository.save(mapping);
        log.info("Mapped cellId={} authorityLevel={} mappingId={} to reporting authority userId={}",
                cellId, normalizedAuthorityLevel, mapping.getMappingId(), authorityUserId);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Long> getEffectiveEmployeeIdsForAuthority(Long authorityUserId) {
        if (authorityUserId == null) {
            return List.of();
        }

        Long managerEmployeeId = employeeRepository.findByUser_Id(authorityUserId)
                .map(EmployeeEntity::getEmployeeId)
                .orElse(null);
        return List.copyOf(effectiveEmployeeIds(authorityUserId, managerEmployeeId));
    }

    @Override
    @Transactional(readOnly = true)
    public List<Long> getTeamEmployeeIdsForAuthority(Long authorityUserId) {
        if (authorityUserId == null) {
            return List.of();
        }

        Long ownEmployeeId = employeeRepository.findByUser_Id(authorityUserId)
                .map(EmployeeEntity::getEmployeeId)
                .orElse(null);
        if (isDirectReportApprover(authorityUserId)) {
            LinkedHashSet<Long> directReports = directEmployeeIds(authorityUserId, ownEmployeeId);
            if (ownEmployeeId != null) {
                directReports.remove(ownEmployeeId);
            }
            return List.copyOf(directReports);
        }
        LinkedHashSet<Long> team = effectiveEmployeeIds(authorityUserId, ownEmployeeId);
        Map<Long, List<Long>> children = primaryReportingChildren();
        ArrayDeque<Long> pending = new ArrayDeque<>(team);
        if (ownEmployeeId != null) {
            pending.add(ownEmployeeId);
        }
        // Iterative breadth-first walk: depth is unrestricted and the visited set cuts reporting cycles.
        while (!pending.isEmpty()) {
            for (Long child : children.getOrDefault(pending.remove(), List.of())) {
                if (team.add(child)) {
                    pending.add(child);
                }
            }
        }
        if (ownEmployeeId != null) {
            team.remove(ownEmployeeId);
        }
        return List.copyOf(team);
    }

    /** CFO, COO, CTO, HOD and MD act only for the employees who report straight to them. */
    private boolean isDirectReportApprover(Long authorityUserId) {
        return userRepository.findById(authorityUserId)
                .map(user -> hasAnyRole(user, DIRECT_REPORT_APPROVER_ROLES))
                .orElse(false);
    }

    /** Employees reporting straight to the user, including cell-authority employees with no explicit mapping. */
    private LinkedHashSet<Long> directEmployeeIds(Long authorityUserId, Long managerEmployeeId) {
        LinkedHashSet<Long> employeeIds = new LinkedHashSet<>(
                mappingRepository.findDirectEmployeeIdsByAuthorityIdentity(authorityUserId, managerEmployeeId));
        List<Long> cellIds = cellAuthorityMappingRepository.findCellIdsByAuthorityUserId(authorityUserId);
        if (!cellIds.isEmpty()) {
            employeeIds.addAll(employeeCellMappingRepository.findEmployeeIdsWithoutExplicitReportingMapping(
                    cellIds, authorityUserId));
        }
        return employeeIds;
    }

    private LinkedHashSet<Long> effectiveEmployeeIds(Long authorityUserId, Long managerEmployeeId) {
        LinkedHashSet<Long> employeeIds = new LinkedHashSet<>(
                mappingRepository.findEmployeeIdsByAuthorityIdentity(authorityUserId, managerEmployeeId));
        List<Long> cellIds = cellAuthorityMappingRepository.findCellIdsByAuthorityUserId(authorityUserId);
        if (!cellIds.isEmpty()) {
            employeeIds.addAll(employeeCellMappingRepository.findEmployeeIdsWithoutExplicitReportingMapping(
                    cellIds, authorityUserId));
        }
        return employeeIds;
    }

    /** Parent -> direct reports from each employee's newest PRIMARY mapping, as the hierarchy views use. */
    private Map<Long, List<Long>> primaryReportingChildren() {
        List<EmployeeHierarchyRepository.ReportingRow> rows = hierarchyRepository.findReportingRelationships(
                EmployeeReportingType.PRIMARY.name());
        Set<Long> hodUserIds = new HashSet<>();
        for (EmployeeHierarchyRepository.ReportingRow row : rows) {
            if (row.getManagerEmployeeId() == null && row.getHodUserId() != null) {
                hodUserIds.add(row.getHodUserId());
            }
        }
        Map<Long, Long> employeeByUser = new HashMap<>();
        if (!hodUserIds.isEmpty()) {
            for (EmployeeEntity hod : employeeRepository.findByUser_IdIn(hodUserIds)) {
                if (hod.getUser() != null) {
                    employeeByUser.put(hod.getUser().getId(), hod.getEmployeeId());
                }
            }
        }

        Map<Long, List<Long>> children = new HashMap<>();
        Set<Long> assigned = new HashSet<>();
        for (EmployeeHierarchyRepository.ReportingRow row : rows) {
            // Rows are newest first; never fall back to an older mapping of the same employee.
            if (row.getEmployeeId() == null || !assigned.add(row.getEmployeeId())) {
                continue;
            }
            Long parentId = row.getManagerEmployeeId() != null
                    ? row.getManagerEmployeeId()
                    : employeeByUser.get(row.getHodUserId());
            if (parentId != null && !parentId.equals(row.getEmployeeId())) {
                children.computeIfAbsent(parentId, ignored -> new ArrayList<>()).add(row.getEmployeeId());
            }
        }
        return children;
    }

    @Override
    @Transactional(readOnly = true)
    public Long resolveDirectReportingUserId(EmployeeReportingMappingEntity mapping) {
        if (mapping == null) {
            return null;
        }
        if (mapping.getManagerEmployeeId() == null) {
            return mapping.getHodUserId();
        }
        return employeeRepository.findById(mapping.getManagerEmployeeId())
                .map(EmployeeEntity::getUser)
                .map(User::getId)
                .orElse(null);
    }

    private MappingRequest validateRequest(
            Long hodUserId,
            String managerType,
            Long managerEmployeeId,
            Long projectId,
            List<Long> employeeIds) {
        return validateRequest(
                hodUserId, managerType, managerEmployeeId, projectId, employeeIds, null, false);
    }

    private MappingRequest validateRequest(
            Long hodUserId,
            String managerType,
            Long managerEmployeeId,
            Long projectId,
            List<Long> employeeIds,
            String resolvedAuthorityType,
            boolean allowManagerSelection) {
        return validateRequest(hodUserId, managerType, managerEmployeeId, projectId, employeeIds,
                resolvedAuthorityType, allowManagerSelection, REPORTING_EMPLOYEE_RECRUITMENT_TYPES);
    }

    private MappingRequest validateRequest(
            Long hodUserId,
            String managerType,
            Long managerEmployeeId,
            Long projectId,
            List<Long> employeeIds,
            String resolvedAuthorityType,
            boolean allowManagerSelection,
            Set<String> allowedRecruitmentTypes) {
        if (hodUserId == null) {
            throw new IllegalArgumentException("Reporting authority selection is required.");
        }
        String authorityType = resolvedAuthorityType == null
                ? requireReportingAuthority(hodUserId)
                : resolvedAuthorityType;

        String normalizedType = normalizeManagerType(managerType);
        boolean directManagerAuthority = isDirectManagerAuthority(authorityType);
        if (directManagerAuthority && !allowManagerSelection
                && (!authorityType.equals(normalizedType) || managerEmployeeId != null)) {
            throw new IllegalArgumentException(
                    "STM, PM, and Other Employee reporting authorities support direct employee mappings only.");
        }
        if (TYPE_HOD.equals(normalizedType) && !TYPE_COO.equals(authorityType)) {
            throw new IllegalArgumentException("HOD manager mapping is available only when COO is selected.");
        }
        Long normalizedManagerId = managerEmployeeId;
        Long normalizedProjectId = null;
        if (managerEmployeeId != null) {
            EmployeeEntity manager = employeeRepository.findById(managerEmployeeId)
                    .orElseThrow(() -> new IllegalArgumentException("Selected manager was not found."));
            if (!ACTIVE.equalsIgnoreCase(manager.getStatus())) {
                throw new IllegalArgumentException("Selected manager must be active.");
            }
        }

        if (employeeIds == null || employeeIds.isEmpty()) {
            throw new IllegalArgumentException("At least one Internal or MAHAIT employee must be selected.");
        }
        LinkedHashSet<Long> distinctEmployeeIds = new LinkedHashSet<>(employeeIds);
        if (distinctEmployeeIds.contains(null)) {
            throw new IllegalArgumentException("A valid Internal or MAHAIT employee must be selected.");
        }

        List<EmployeeEntity> employees = employeeRepository.findAllById(distinctEmployeeIds);
        if (employees.size() != distinctEmployeeIds.size()) {
            throw new IllegalArgumentException("One or more selected employees were not found.");
        }
        if (normalizedManagerId == null
                && !TYPE_OTHER.equals(normalizedType)
                && !directManagerAuthority) {
            Set<Long> eligibleManagerIds = getManagersForType(normalizedType).stream()
                    .map(EmployeeEntity::getEmployeeId)
                    .collect(Collectors.toSet());
            if (!eligibleManagerIds.containsAll(distinctEmployeeIds)) {
                throw new IllegalArgumentException(
                        "One or more selected employees do not match the selected manager type.");
            }
        }

        Long authorityEmployeeId = allowManagerSelection || TYPE_OTHER.equals(normalizedType) || directManagerAuthority
                ? employeeRepository.findByUser_Id(hodUserId)
                        .map(EmployeeEntity::getEmployeeId)
                        .orElse(null)
                : null;
        for (EmployeeEntity employee : employees) {
            if (normalizedManagerId != null && normalizedManagerId.equals(employee.getEmployeeId())) {
                throw new IllegalArgumentException("A manager cannot be mapped as their own report.");
            }
            if (!ACTIVE.equalsIgnoreCase(employee.getStatus())) {
                throw new IllegalArgumentException("Inactive employees cannot be mapped.");
            }
            String recruitmentType = employee.getRecruitmentType() == null
                    ? ""
                    : employee.getRecruitmentType().trim().toUpperCase(Locale.ROOT);
            if (!allowedRecruitmentTypes.contains(recruitmentType)) {
                throw new IllegalArgumentException("Only Internal or MAHAIT employees can be mapped.");
            }
            if (authorityEmployeeId != null && authorityEmployeeId.equals(employee.getEmployeeId())) {
                throw new IllegalArgumentException(
                        "The selected reporting authority cannot be mapped as their own report.");
            }
        }

        return new MappingRequest(
                hodUserId,
                normalizedType,
                normalizedManagerId,
                normalizedProjectId,
                List.copyOf(distinctEmployeeIds));
    }

    private String requireReportingAuthority(Long userId) {
        User authority = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("Selected reporting authority was not found."));
        if (!Boolean.TRUE.equals(authority.getActive())) {
            throw new IllegalArgumentException("Selected reporting authority must be active.");
        }
        String authorityType = resolveAuthorityType(authority);
        if (authorityType == null) {
            authorityType = loadReportingAuthorityTypes().get(userId);
        }
        if (authorityType == null) {
            throw new IllegalArgumentException(
                    "Selected user must be an eligible COO, HOD, STM, PM, or active internal employee reporting authority.");
        }
        return authorityType;
    }

    private User requireActiveUser(Long userId) {
        return userRepository.findByIdAndActiveTrue(userId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Selected reporting authority was not found or is inactive."));
    }

    private String defaultAuthorityType(String authorityType) {
        return authorityType == null || authorityType.isBlank() ? TYPE_OTHER : authorityType;
    }

    private String resolveAuthorityType(User user, Map<Long, String> authorityTypesByUserId) {
        String roleAuthorityType = resolveAuthorityType(user);
        if (roleAuthorityType != null || user == null) {
            return roleAuthorityType;
        }
        return authorityTypesByUserId.get(user.getId());
    }

    private String resolveAuthorityType(User user) {
        if (hasRole(user, ROLE_COO)) {
            return TYPE_COO;
        }
        if (hasRole(user, ROLE_HOD)) {
            return TYPE_HOD;
        }
        if (hasRole(user, ROLE_STM)) {
            return TYPE_STM;
        }
        return hasRole(user, ROLE_PM) ? TYPE_PM : null;
    }

    private boolean isDirectManagerAuthority(String authorityType) {
        return TYPE_STM.equals(authorityType)
                || TYPE_PM.equals(authorityType)
                || TYPE_OTHER.equals(authorityType);
    }

    private boolean hasRole(User user, String roleName) {
        return user != null
                && user.getRoles() != null
                && user.getRoles().stream()
                        .anyMatch(role -> role != null && roleName.equalsIgnoreCase(role.getName()));
    }

    private String formatEmployeeName(EmployeeEntity employee) {
        String name = employee.getFullName() == null ? "" : employee.getFullName();
        String code = employee.getEmployeeCode() == null ? "" : employee.getEmployeeCode();
        String designation = employee.getDesignation() == null
                || employee.getDesignation().getDesignationName() == null
                        ? ""
                        : employee.getDesignation().getDesignationName();
        StringBuilder displayName = new StringBuilder(name);
        if (!code.isBlank()) {
            displayName.append(" (").append(code).append(')');
        }
        if (!designation.isBlank()) {
            displayName.append(" - ").append(designation);
        }
        return displayName.toString();
    }

    private String normalizeManagerType(String managerType) {
        if (managerType == null || managerType.isBlank()) {
            return TYPE_OTHER;
        }
        String normalized = managerType.trim().toUpperCase(Locale.ROOT);
        if (!TYPE_HOD.equals(normalized)
                && !TYPE_STM.equals(normalized)
                && !TYPE_PM.equals(normalized)
                && !TYPE_OTHER.equals(normalized)) {
            throw new IllegalArgumentException("A valid manager type is required.");
        }
        return normalized;
    }

    private int normalizeAuthorityLevel(Integer authorityLevel) {
        int normalizedLevel = authorityLevel == null ? 1 : authorityLevel;
        if (normalizedLevel < 1 || normalizedLevel > 2) {
            throw new IllegalArgumentException("Authority level must be Level 1 or Level 2.");
        }
        return normalizedLevel;
    }

    private CellReportingAuthorityMappingEntity primaryCellAuthority(
            CellReportingAuthorityMappingEntity first,
            CellReportingAuthorityMappingEntity second) {
        return authorityLevel(first) <= authorityLevel(second) ? first : second;
    }

    private int authorityLevel(CellReportingAuthorityMappingEntity mapping) {
        return mapping == null || mapping.getAuthorityLevel() == null ? 1 : mapping.getAuthorityLevel();
    }

    private EmployeeReportingMappingEntity toEntity(
            EmployeeReportingMappingEntity mapping,
            MappingRequest request,
            Long employeeId) {
        mapping.setHodUserId(request.hodUserId());
        mapping.setManagerType(request.managerType());
        mapping.setManagerEmployeeId(request.managerEmployeeId());
        mapping.setProjectId(request.projectId());
        mapping.setEmployeeId(employeeId);
        return mapping;
    }

    private record MappingRequest(
            Long hodUserId,
            String managerType,
            Long managerEmployeeId,
            Long projectId,
            List<Long> employeeIds) {
    }
}
