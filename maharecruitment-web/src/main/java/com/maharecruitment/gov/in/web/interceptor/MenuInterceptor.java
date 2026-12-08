package com.maharecruitment.gov.in.web.interceptor;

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
import com.maharecruitment.gov.in.auth.entity.User;
import com.maharecruitment.gov.in.auth.constant.RoleLevels;
import com.maharecruitment.gov.in.auth.repository.UserRepository;
import com.maharecruitment.gov.in.auth.service.MstMenuService;
import com.maharecruitment.gov.in.auth.service.MstSubMenuService;
import com.maharecruitment.gov.in.web.service.navigation.NavigationService;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

@Component
public class MenuInterceptor implements HandlerInterceptor {

    private static final Logger LOGGER = LoggerFactory.getLogger(MenuInterceptor.class);
    private static final String MENUS_KEY = "menus";
    private static final String SUB_MENUS_KEY = "submenus";
    private static final String HOMEPAGE_URL_KEY = "homepageUrl";
    private static final String MENU_ROLE_SIGNATURE_KEY = "menuRoleSignature";

    private final MstMenuService mstMenuService;
    private final MstSubMenuService mstSubMenuService;
    private final NavigationService navigationService;
    private final UserRepository userRepository;

    public MenuInterceptor(
            MstMenuService mstMenuService,
            MstSubMenuService mstSubMenuService,
            NavigationService navigationService,
            UserRepository userRepository) {
        this.mstMenuService = mstMenuService;
        this.mstSubMenuService = mstSubMenuService;
        this.navigationService = navigationService;
        this.userRepository = userRepository;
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
        if (roleSignature.equals(session.getAttribute(MENU_ROLE_SIGNATURE_KEY))
                && session.getAttribute(MENUS_KEY) != null
                && session.getAttribute(SUB_MENUS_KEY) != null) {
            return true;
        }

        List<MstMenu> menus = mstMenuService.findMenusByRoleNames(roles, resolveAuditorLevel(loginIdentifier, roles));
        if (roles != null && !roles.isEmpty() && menus.isEmpty()) {
            LOGGER.warn("No DB menus found for authenticated user {} with roles {}", loginIdentifier, roles);
        }

        List<Long> menuIds = menus.stream()
                .map(MstMenu::getMenuId)
                .filter(Objects::nonNull)
                .toList();

        List<MstSubMenu> subMenus = mstSubMenuService.getSubMenusByMenuIdsAndRoleNames(menuIds, roles).stream()
                .filter(subMenu -> navigationService.canAccessUrl(subMenu.getUrl(), roles))
                .toList();
        Set<Long> visibleParentMenuIds = subMenus.stream()
                .map(MstSubMenu::getMenu)
                .filter(Objects::nonNull)
                .map(MstMenu::getMenuId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        List<MstMenu> visibleMenus = menus.stream()
                .filter(menu -> !isParentMenu(menu) || visibleParentMenuIds.contains(menu.getMenuId()))
                .toList();

        session.setAttribute(MENUS_KEY, visibleMenus);
        session.setAttribute(SUB_MENUS_KEY, subMenus);
        session.setAttribute(MENU_ROLE_SIGNATURE_KEY, roleSignature);

        return true;
    }

    private Integer resolveAuditorLevel(String loginIdentifier, List<String> roles) {
        if (loginIdentifier == null || roles.stream().noneMatch(RoleLevels::isLevelBased)) {
            return null;
        }
        return userRepository.findByEmailIgnoreCaseAndActiveTrue(loginIdentifier)
                .or(() -> userRepository.findByMobileNoAndActiveTrue(loginIdentifier))
                .map(User::getAuditorLevel)
                .orElse(null);
    }

    private boolean isParentMenu(MstMenu menu) {
        return menu != null && menu.getIsSubMenu() != null && menu.getIsSubMenu() == 0;
    }
}
