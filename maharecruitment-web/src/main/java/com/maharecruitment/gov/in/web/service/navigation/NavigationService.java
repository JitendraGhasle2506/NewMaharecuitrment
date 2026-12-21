package com.maharecruitment.gov.in.web.service.navigation;

import java.util.List;

public interface NavigationService {

    String resolveHomeUrl(List<String> roles);

    String resolvePrimaryRoleLabel(List<String> roles);

    List<String> resolveRoleLabels(List<String> roles);

    /** One dashboard link per distinct dashboard URL the roles map to, excluding the given home URL. */
    List<DashboardLink> resolveDashboardLinks(List<String> roles, String homeUrl);

    boolean canAccessUrl(String url, List<String> roles);
}
