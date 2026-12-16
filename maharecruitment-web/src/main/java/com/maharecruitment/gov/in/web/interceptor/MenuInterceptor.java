package com.maharecruitment.gov.in.web.interceptor;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import com.maharecruitment.gov.in.auth.entity.MstMenu;
import com.maharecruitment.gov.in.auth.entity.MstSubMenu;
import com.maharecruitment.gov.in.auth.service.MstMenuService;
import com.maharecruitment.gov.in.auth.service.MstSubMenuService;
import com.maharecruitment.gov.in.web.service.navigation.NavigationService;
import com.maharecruitment.gov.in.invoice.controller.DepartmentBillingMasterController;
import com.maharecruitment.gov.in.invoice.proforma.ProformaActorResolver;
import com.maharecruitment.gov.in.common.dto.SessionUserDTO;
import com.maharecruitment.gov.in.recruitment.repository.EmployeeRepository;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

@Component
public class MenuInterceptor implements HandlerInterceptor {

    private static final Logger LOGGER = LoggerFactory.getLogger(MenuInterceptor.class);
    private static final String MENUS_KEY = "menus";
    private static final String SUB_MENUS_KEY = "submenus";
    private static final String HOMEPAGE_URL_KEY = "homepageUrl";
    private static final String MY_PAYSLIPS_URL = "/payroll/my-payslips";
    private static final String MENU_ROLE_SIGNATURE_KEY = "menuRoleSignature";
    private static final String PREBOARDING_URL = "/agency/onboarding/pre";

    private final MstMenuService mstMenuService;
    private final MstSubMenuService mstSubMenuService;
    private final NavigationService navigationService;
    private final ProformaActorResolver invoiceActors;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private EmployeeRepository employeeRepository;

    public MenuInterceptor(
            MstMenuService mstMenuService,
            MstSubMenuService mstSubMenuService,
            NavigationService navigationService, ProformaActorResolver invoiceActors) {
        this.mstMenuService = mstMenuService;
        this.mstSubMenuService = mstSubMenuService;
        this.navigationService = navigationService;
        this.invoiceActors = invoiceActors;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null
                || !authentication.isAuthenticated()
                || authentication instanceof AnonymousAuthenticationToken) {
            return true;
        }

        HttpSession session = request.getSession(false);
        if (session == null) {
            return true;
        }

        List<String> roles = authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .filter(Objects::nonNull)
                .filter(authority -> !authority.isBlank())
                .toList();

        String loginIdentifier = authentication.getName();
        if (authentication.getPrincipal() instanceof UserDetails userDetails) {
            loginIdentifier = userDetails.getUsername();
        }

        session.setAttribute(HOMEPAGE_URL_KEY, navigationService.resolveHomeUrl(roles));

        String roleSignature = String.join("|", roles);
        if (roles.contains("ROLE_AGENCY")) {
            roleSignature += "|preboarding-v1";
        }
        if (roleSignature.equals(session.getAttribute(MENU_ROLE_SIGNATURE_KEY))
                && session.getAttribute(MENUS_KEY) != null
                && session.getAttribute(SUB_MENUS_KEY) != null) {
            return true;
        }

        List<MstMenu> menus = mstMenuService.findMenusByRoleNames(roles);
        if (roles != null && !roles.isEmpty() && menus.isEmpty()) {
            LOGGER.warn("No DB menus found for authenticated user {} with roles {}", loginIdentifier, roles);
        }

        List<Long> menuIds = menus.stream()
                .map(MstMenu::getMenuId)
                .filter(Objects::nonNull)
                .toList();

        List<MstSubMenu> subMenus = mstSubMenuService.getSubMenusByMenuIdsAndRoleNames(menuIds, roles).stream()
                .filter(subMenu -> navigationService.canAccessUrl(subMenu.getUrl(), roles))
                .filter(subMenu -> !MY_PAYSLIPS_URL.equalsIgnoreCase(subMenu.getUrl()) || isMahaitEmployee(session))
                .filter(subMenu -> !DepartmentBillingMasterController.PATH.equals(subMenu.getUrl())
                        || canManageFinanceMasters(authentication))
                .toList();
        if (roles.contains("ROLE_AGENCY") && navigationService.canAccessUrl(PREBOARDING_URL, roles)) {
            subMenus = withPreboarding(menus, subMenus);
        }
        Set<Long> visibleParentMenuIds = subMenus.stream()
                .map(MstSubMenu::getMenu)
                .filter(Objects::nonNull)
                .map(MstMenu::getMenuId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        boolean mahaitEmployee = isMahaitEmployee(session);
        List<MstMenu> visibleMenus = menus.stream()
                .filter(menu -> !isParentMenu(menu) || visibleParentMenuIds.contains(menu.getMenuId()))
                .filter(menu -> mahaitEmployee || !MY_PAYSLIPS_URL.equalsIgnoreCase(menu.getUrl()))
                .toList();

        session.setAttribute(MENUS_KEY, visibleMenus);
        session.setAttribute(SUB_MENUS_KEY, subMenus);
        session.setAttribute(MENU_ROLE_SIGNATURE_KEY, roleSignature);

        return true;
    }

    /** Payslips are only available to MahaIT employees (recruitment type MAHAIT). */
    private boolean isMahaitEmployee(HttpSession session) {
        if (employeeRepository == null || !(session.getAttribute("SESSION_USER") instanceof SessionUserDTO user)
                || user.id() == null) {
            return false;
        }
        return employeeRepository.findByUser_Id(user.id())
                .map(employee -> "MAHAIT".equalsIgnoreCase(employee.getRecruitmentType()))
                .orElse(false);
    }

    private boolean canManageFinanceMasters(Authentication authentication) {
        var actor = invoiceActors.tryResolve(authentication);
        return actor != null && actor.canConfigure();
    }

    private List<MstSubMenu> withPreboarding(List<MstMenu> menus, List<MstSubMenu> subMenus) {
        MstMenu parent = menus.stream().filter(this::isParentMenu)
                .filter(menu -> Objects.toString(menu.getMenuNameEnglish(), "").trim()
                        .matches("(?i)Recruitment\\s*(?:&|and)\\s*Manpower"))
                .findFirst().orElse(null);
        if (parent == null) {
            return subMenus;
        }
        List<MstSubMenu> result = new ArrayList<>(subMenus);
        result.removeIf(item -> ("/" + Objects.toString(item.getUrl(), "").trim())
                .replaceFirst("/+$", "").endsWith(PREBOARDING_URL));
        MstSubMenu entry = new MstSubMenu();
        entry.setMenu(parent);
        entry.setSubMenuNameEnglish("Preboarding");
        entry.setUrl(PREBOARDING_URL);
        entry.setIcon("fa-solid fa-clipboard-list");
        result.add(entry);
        return result;
    }

    private boolean isParentMenu(MstMenu menu) {
        return menu != null && menu.getIsSubMenu() != null && menu.getIsSubMenu() == 0;
    }
}
