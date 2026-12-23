package com.maharecruitment.gov.in.web.interceptor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import com.maharecruitment.gov.in.auth.entity.MstMenu;
import com.maharecruitment.gov.in.auth.entity.MstSubMenu;
import com.maharecruitment.gov.in.auth.service.MstMenuService;
import com.maharecruitment.gov.in.auth.service.MstSubMenuService;
import com.maharecruitment.gov.in.invoice.proforma.ProformaActor;
import com.maharecruitment.gov.in.invoice.proforma.ProformaActorResolver;
import com.maharecruitment.gov.in.invoice.proforma.ProformaStage;
import com.maharecruitment.gov.in.web.service.navigation.impl.RoleBasedNavigationService;

class FinanceMenuInterceptorTest {
    @AfterEach
    void clearAuthentication() {
        SecurityContextHolder.clearContext();
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 2, 3, 4, 5})
    void billingAppearsOnceAtEveryFinanceLevelAndOtherMastersRequireLevelOne(int level) {
        var auth = new UsernamePasswordAuthenticationToken("finance", null,
                List.of(new SimpleGrantedAuthority("ROLE_FINANCE")));
        SecurityContextHolder.getContext().setAuthentication(auth);
        var actors = mock(ProformaActorResolver.class);
        var stage = level == 1 ? ProformaStage.APPROVE : level == 2 ? ProformaStage.REVIEW : ProformaStage.GENERATE;
        when(actors.tryResolve(auth)).thenReturn(new ProformaActor("finance", level, stage));
        var menus = mock(MstMenuService.class);
        var links = mock(MstSubMenuService.class);
        var finance = parent(1L, "Finance Service");
        var hr = parent(2L, "HR Administration");
        when(menus.findMenusByRoleNames(anyList())).thenReturn(List.of(hr, finance));
        var entries = List.of(link(finance, "/auditor/department/payment/list"), link(finance, "/invoice/proforma"),
                link(finance, "/invoice/tax-invoices/generate/invoices"), link(finance, "/auditor/department-billing-master"),
                link(finance, "/auditor/gst-master"), link(finance, "/invoice/proforma/settings"));
        var all = new java.util.ArrayList<>(entries);
        all.add(link(hr, "/hr/department/payment/list"));
        all.add(link(hr, "/invoice/proforma"));
        when(links.getSubMenusByMenuIdsAndRoleNames(anyList(), anyList())).thenReturn(all);
        var request = new MockHttpServletRequest("GET", "/invoice/proforma");
        var session = request.getSession();
        new MenuInterceptor(menus, links, new RoleBasedNavigationService(), actors)
                .preHandle(request, new MockHttpServletResponse(), new Object());
        assertThat(session.getAttribute("menus")).isEqualTo(List.of(finance));
        assertThat(session.getAttribute("submenus")).isEqualTo(level == 1 ? entries : entries.subList(0, 4));
        assertThat(request.getAttribute("breadcrumbParent")).isEqualTo("Finance Service");
    }

    private MstMenu parent(long id, String name) {
        var menu = new MstMenu();
        menu.setMenuId(id);
        menu.setMenuNameEnglish(name);
        menu.setIsSubMenu(0);
        return menu;
    }

    private MstSubMenu link(MstMenu parent, String url) {
        var sub = new MstSubMenu();
        sub.setMenu(parent);
        sub.setUrl(url);
        return sub;
    }
}