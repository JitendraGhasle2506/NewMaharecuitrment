package com.maharecruitment.gov.in.web.controller;

import java.net.URLConnection;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.maharecruitment.gov.in.common.dto.SessionUserDTO;
import com.maharecruitment.gov.in.recruitment.dto.organization.EmployeeReportingType;
import com.maharecruitment.gov.in.recruitment.repository.EmployeeHierarchyRepository;
import com.maharecruitment.gov.in.recruitment.repository.EmployeeRepository;
import com.maharecruitment.gov.in.recruitment.service.organization.EmployeeHierarchyService;
import com.maharecruitment.gov.in.web.service.storage.FileStorageService;

import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;

/**
 * Serves profile photos to the "my team" reporting charts (HOD, employee and executive pages).
 * A caller may only see photos of people shown in their own chart: themselves, their reporting chain
 * and their subordinates. Never exposes filesystem paths or arbitrary uploaded documents.
 */
@RestController
@RequiredArgsConstructor
@PreAuthorize("hasAnyAuthority('ROLE_HOD', 'ROLE_STM', 'ROLE_EMPLOYEE', 'ROLE_COO', 'ROLE_CTO', 'ROLE_CFO')")
public class HierarchyPhotoController {
    private static final List<String> IMAGE_TYPES = List.of("image/png", "image/jpeg", "image/gif", "image/webp");

    private final EmployeeHierarchyService hierarchy;
    private final EmployeeHierarchyRepository hierarchyRepository;
    private final EmployeeRepository employeeRepository;
    private final FileStorageService fileStorage;

    @GetMapping({"/hod1/api/employee-hierarchy/photo/{employeeId}", "/employee/api/employee-hierarchy/photo/{employeeId}",
            "/coo/api/employee-hierarchy/photo/{employeeId}"})
    public ResponseEntity<Resource> photo(@PathVariable Long employeeId, HttpSession session) {
        Long currentEmployeeId = currentEmployeeId(session);
        if (!canView(currentEmployeeId, employeeId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You can view photos only within your own hierarchy.");
        }
        Optional<Path> photo = hierarchyRepository.findPhotoSources(employeeId).stream()
                .flatMap(row -> Stream.of(row.getProfilePhoto(), row.getEmployeePhoto(), row.getOnboardingPhoto()))
                .filter(Objects::nonNull).filter(path -> !path.isBlank())
                .filter(path -> fileStorage.isManagedFileAllowed(path, "employee-profile-photo"))
                .map(fileStorage::resolveManagedPath).flatMap(Optional::stream).findFirst();
        if (photo.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        Path path = photo.get();
        String contentType = URLConnection.guessContentTypeFromName(path.getFileName().toString());
        if (contentType == null || !IMAGE_TYPES.contains(contentType)) {
            return ResponseEntity.notFound().build();
        }
        Resource resource = new FileSystemResource(path);
        if (!resource.isReadable()) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok().contentType(MediaType.parseMediaType(contentType))
                .cacheControl(CacheControl.noStore()).header("X-Content-Type-Options", "nosniff").body(resource);
    }

    private boolean canView(Long currentEmployeeId, Long targetEmployeeId) {
        if (currentEmployeeId.equals(targetEmployeeId)) {
            return true;
        }
        Set<Long> visible = new HashSet<>(hierarchy.subordinateIds(currentEmployeeId, EmployeeReportingType.PRIMARY));
        hierarchy.reportingChain(currentEmployeeId, EmployeeReportingType.PRIMARY)
                .forEach(member -> visible.add(member.employeeId()));
        return visible.contains(targetEmployeeId);
    }

    private Long currentEmployeeId(HttpSession session) {
        if (!(session.getAttribute("SESSION_USER") instanceof SessionUserDTO user) || user.id() == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Your session has expired.");
        }
        return employeeRepository.findByUser_Id(user.id())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Your user account is not linked to an active employee record."))
                .getEmployeeId();
    }
}
