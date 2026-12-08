package com.maharecruitment.gov.in.auth.service;

import java.util.List;

public interface RoleLevelMenuMappingService {

    /** Levels offered for level-based roles; 1 is the highest. */
    List<Integer> getLevels();

    List<Long> getMenuIds(Long roleId, Integer levelNo);

    void replaceMappings(Long roleId, Integer levelNo, List<Long> menuIds);
}
