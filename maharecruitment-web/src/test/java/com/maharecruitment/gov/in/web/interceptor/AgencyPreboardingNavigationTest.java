package com.maharecruitment.gov.in.web.interceptor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import com.maharecruitment.gov.in.auth.entity.MstMenu;
import com.maharecruitment.gov.in.auth.entity.MstSubMenu;
import com.maharecruitment.gov.in.auth.service.MstMenuService;
import com.maharecruitment.gov.in.auth.service.MstSubMenuService;
import com.maharecruitment.gov.in.web.service.navigation.NavigationService;

class AgencyPreboardingNavigationTest {
    @Test
    void refreshesCachedAgencyMenuWithoutSelectedCandidatesLink() {
        var menus = mock(MstMenuService.class);
        var children = mock(MstSubMenuService.class);
        var navigation = mock(NavigationService.class);
        var roles = List.of("ROLE_AGENCY");
        var parent = new MstMenu();
        parent.setMenuId(7L);
        parent.setIsSubMenu(0);
        parent.setMenuNameEnglish("Recruitment & Manpower");
        when(menus.findMenusByRoleNames(roles)).thenReturn(List.of(parent));
        when(navigation.canAccessUrl("/agency/onboarding/pre", roles)).thenReturn(true);
        var request = new MockHttpServletRequest();
        var session = request.getSession();
        session.setAttribute("menuRoleSignature", "ROLE_AGENCY");
        session.setAttribute("menus", List.of());
        session.setAttribute("submenus", List.of());
        var interceptor = new MenuInterceptor(menus, children, navigation, null);
        try {
            SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                    "agency", null, List.of(new SimpleGrantedAuthority("ROLE_AGENCY"))));
            interceptor.preHandle(request, new MockHttpServletResponse(), this);
            interceptor.preHandle(request, new MockHttpServletResponse(), this);
            assertThat((List<?>) session.getAttribute("submenus")).singleElement()
                    .isInstanceOfSatisfying(MstSubMenu.class, item -> {
                        assertThat(item.getMenu()).isSameAs(parent);
                        assertThat(item.getSubMenuNameEnglish()).isEqualTo("Preboarding");
                        assertThat(item.getUrl()).isEqualTo("/agency/onboarding/pre");
                    });
        } finally {
            SecurityContextHolder.clearContext();
        }
    }
}
