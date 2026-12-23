package com.maharecruitment.gov.in.web.interceptor;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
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

        String roleSignature = String.join("|", roles) + "|payroll-last-v1";
        boolean finance = roles.contains("ROLE_FINANCE");
        if (finance) {
            roleSignature += "|finance-service-v2";
        }
        if (roles.contains("ROLE_AGENCY")) {
            roleSignature += "|preboarding-v1";
        }
        if (roleSignature.equals(session.getAttribute(MENU_ROLE_SIGNATURE_KEY))
                && session.getAttribute(MENUS_KEY) != null
                && session.getAttribute(SUB_MENUS_KEY) != null) {
            applyBreadcrumb(request, session);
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

        boolean allowMasters = finance && canManageFinanceMasters(authentication);
        List<MstSubMenu> subMenus = mstSubMenuService.getSubMenusByMenuIdsAndRoleNames(menuIds, roles).stream()
                .filter(subMenu -> navigationService.canAccessUrl(subMenu.getUrl(), roles))
                .filter(subMenu -> !MY_PAYSLIPS_URL.equalsIgnoreCase(subMenu.getUrl()) || isMahaitEmployee(session))
                .filter(subMenu -> DepartmentBillingMasterController.PATH.equals(subMenu.getUrl())
                        ? finance : allowMasters || !isFinanceMaster(subMenu.getUrl()))
                .toList();
        if (finance) {
            // Existing HR and Finance Management links may also be used by other roles.
            // Prefer the new parent only for routes actually present in this user's finance menu.
            Set<String> routes = subMenus.stream().filter(MenuInterceptor::underFinanceService)
                    .map(MstSubMenu::getUrl).collect(Collectors.toSet());
            subMenus = subMenus.stream().filter(sub -> underFinanceService(sub)
                    || !routes.contains(financeRoute(sub.getUrl()))).toList();
        }
        if (roles.contains("ROLE_AGENCY") && navigationService.canAccessUrl(PREBOARDING_URL, roles)) {
            subMenus = withPreboarding(menus, subMenus);
        }
        // Stable sorting preserves the configured display order within each group.
        subMenus = subMenus.stream().sorted(Comparator.comparing(MenuInterceptor::isPayrollSubMenu)).toList();
        Map<Long, Boolean> payrollOnlyParents = subMenus.stream()
                .filter(sub -> sub.getMenu() != null && sub.getMenu().getMenuId() != null)
                .collect(Collectors.toMap(sub -> sub.getMenu().getMenuId(),
                        MenuInterceptor::isPayrollSubMenu, Boolean::logicalAnd));

        boolean mahaitEmployee = isMahaitEmployee(session);
        List<MstMenu> visibleMenus = menus.stream()
                .filter(menu -> !isParentMenu(menu) || payrollOnlyParents.containsKey(menu.getMenuId()))
                .filter(menu -> mahaitEmployee || !MY_PAYSLIPS_URL.equalsIgnoreCase(menu.getUrl()))
                .sorted(Comparator.comparing(menu -> isPayroll(menu.getUrl(), menu.getMenuNameEnglish())
                        || payrollOnlyParents.getOrDefault(menu.getMenuId(), false)))
                .toList();

        session.setAttribute(MENUS_KEY, visibleMenus);
        session.setAttribute(SUB_MENUS_KEY, subMenus);
        session.setAttribute(MENU_ROLE_SIGNATURE_KEY, roleSignature);

        applyBreadcrumb(request, session);
        return true;
    }

    private static boolean isPayrollSubMenu(MstSubMenu sub) {
        return isPayroll(sub.getUrl(), sub.getSubMenuNameEnglish());
    }

    private static boolean isPayroll(String url, String name) {
        String path = Objects.toString(url, "").trim().toLowerCase(Locale.ROOT);
        return path.equals("/payroll") || path.startsWith("/payroll/")
                || Objects.toString(name, "").toLowerCase(Locale.ROOT).contains("payroll");
    }

    /**
     * Makes the page breadcrumb follow the sidebar: "Parent menu / Submenu" for the user's own menus.
     * The longest submenu URL matching the request path wins, so detail pages under a submenu keep
     * that submenu's breadcrumb. Pages with no matching submenu keep their own title.
     */
    @SuppressWarnings("unchecked")
    private void applyBreadcrumb(HttpServletRequest request, HttpSession session) {
        if (!(session.getAttribute(SUB_MENUS_KEY) instanceof List<?> raw)) {
            return;
        }
        String path = request.getRequestURI();
        String context = request.getContextPath();
        if (context != null && !context.isEmpty() && path.startsWith(context)) {
            path = path.substring(context.length());
        }
        if (path.length() > 1 && path.endsWith("/")) {
            path = path.substring(0, path.length() - 1);
        }
        MstSubMenu best = null;
        for (MstSubMenu sub : (List<MstSubMenu>) raw) {
            String url = sub.getUrl();
            if (url == null || url.isBlank() || sub.getMenu() == null || sub.getMenu().getMenuNameEnglish() == null
                    || !(path.equals(url) || path.startsWith(url + "/"))) {
                continue;
            }
            if (best == null || url.length() > best.getUrl().length()) {
                best = sub;
            }
        }
        if (best != null) {
            request.setAttribute("breadcrumbParent", best.getMenu().getMenuNameEnglish());
            request.setAttribute("breadcrumbPage", best.getSubMenuNameEnglish());
        }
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

    private static boolean underFinanceService(MstSubMenu sub) {
        return sub.getMenu() != null && "Finance Service".equals(sub.getMenu().getMenuNameEnglish());
    }

    private static String financeRoute(String url) {
        return "/hr/department/payment/list".equals(url) ? "/auditor/department/payment/list" : url;
    }

    private static boolean isFinanceMaster(String url) {
        return "/auditor/gst-master".equals(url)
                || "/invoice/proforma/settings".equals(url);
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
