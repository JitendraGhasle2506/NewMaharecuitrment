package com.maharecruitment.gov.in.payroll.service;

import java.util.Collection;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.maharecruitment.gov.in.payroll.entity.RolePermission;
import com.maharecruitment.gov.in.payroll.repository.RolePermissionRepository;

/**
 * Decides what a user may do in payroll from the role-permission table that administrators maintain on screen.
 * ROLE_ADMIN always holds every permission so the module can never be locked out.
 */
@Service
@Transactional(readOnly = true)
public class PayrollAccessService {

    public static final String ROLE_ADMIN = "ROLE_ADMIN";
    /** The MahaIT payroll administrator holds every payroll permission, like ROLE_ADMIN. */
    public static final String ROLE_MAHAIT_ADMIN = "ROLE_MAHAIT_ADMIN";

    private final RolePermissionRepository rolePermissionRepository;

    public PayrollAccessService(RolePermissionRepository rolePermissionRepository) {
        this.rolePermissionRepository = rolePermissionRepository;
    }

    public Set<PayrollPermission> permissionsOf(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()) {
            return EnumSet.noneOf(PayrollPermission.class);
        }
        List<String> roles = authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .collect(Collectors.toList());
        return permissionsOfRoles(roles);
    }

    public Set<PayrollPermission> permissionsOfRoles(Collection<String> roles) {
        if (roles.contains(ROLE_ADMIN) || roles.contains(ROLE_MAHAIT_ADMIN)) {
            return EnumSet.allOf(PayrollPermission.class);
        }
        Set<PayrollPermission> result = EnumSet.noneOf(PayrollPermission.class);
        if (roles.isEmpty()) {
            return result;
        }
        for (RolePermission granted : rolePermissionRepository.findByRoleNameIn(roles)) {
            try {
                result.add(PayrollPermission.valueOf(granted.getPermission()));
            } catch (IllegalArgumentException ignored) {
                // a permission code that no longer exists is ignored
            }
        }
        return result;
    }

    public boolean has(Authentication authentication, PayrollPermission permission) {
        return permissionsOf(authentication).contains(permission);
    }

    public void require(Authentication authentication, PayrollPermission permission) {
        if (!has(authentication, permission)) {
            throw new AccessDeniedException("Payroll permission " + permission.name() + " is required");
        }
    }

    /** Passes when the user holds at least one of the permissions. */
    public void requireAny(Authentication authentication, PayrollPermission... permissions) {
        if (!hasAny(authentication, permissions)) {
            throw new AccessDeniedException("Payroll permission " + permissions[0].name() + " is required");
        }
    }

    public boolean hasAny(Authentication authentication, PayrollPermission... permissions) {
        Set<PayrollPermission> held = permissionsOf(authentication);
        for (PayrollPermission permission : permissions) {
            if (held.contains(permission)) {
                return true;
            }
        }
        return false;
    }
}
