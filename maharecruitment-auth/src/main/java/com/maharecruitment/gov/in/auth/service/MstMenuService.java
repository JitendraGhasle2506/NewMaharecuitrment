package com.maharecruitment.gov.in.auth.service;

import java.util.List;

import com.maharecruitment.gov.in.auth.entity.MstMenu;

public interface MstMenuService {

    List<MstMenu> findMenusByRoleIds(List<Long> roleIds);

    List<MstMenu> findMenusByRoleNames(List<String> roleNames);

    /**
     * Menus for the given roles; for a level-based role (Auditor) the menus mapped to the user's level
     * are used instead of the plain role menus. Falls back to the role menus if the level has no mapping.
     */
    List<MstMenu> findMenusByRoleNames(List<String> roleNames, Integer auditorLevel);
}
