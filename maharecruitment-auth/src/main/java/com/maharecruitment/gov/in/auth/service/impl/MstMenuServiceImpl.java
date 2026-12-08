package com.maharecruitment.gov.in.auth.service.impl;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import org.springframework.stereotype.Service;

import com.maharecruitment.gov.in.auth.constant.RoleLevels;
import com.maharecruitment.gov.in.auth.entity.MstMenu;
import com.maharecruitment.gov.in.auth.repository.MstMenuRepository;
import com.maharecruitment.gov.in.auth.repository.RoleLevelMenuMappingRepository;
import com.maharecruitment.gov.in.auth.service.MstMenuService;

@Service
public class MstMenuServiceImpl implements MstMenuService {

    private final MstMenuRepository mstMenuRepository;

    private final RoleLevelMenuMappingRepository roleLevelMenuMappingRepository;

    public MstMenuServiceImpl(MstMenuRepository mstMenuRepository,
            RoleLevelMenuMappingRepository roleLevelMenuMappingRepository) {
        this.mstMenuRepository = mstMenuRepository;
        this.roleLevelMenuMappingRepository = roleLevelMenuMappingRepository;
    }

    @Override
    public List<MstMenu> findMenusByRoleIds(List<Long> roleIds) {
        if (roleIds == null || roleIds.isEmpty()) {
            return List.of();
        }
        return mstMenuRepository.findMenusByRoleIds(roleIds);
    }

    @Override
    public List<MstMenu> findMenusByRoleNames(List<String> roleNames) {
        List<String> roleCandidates = resolveRoleCandidates(roleNames);
        if (roleCandidates.isEmpty()) {
            return List.of();
        }
        return mstMenuRepository.findMenusByRoleNames(roleCandidates);
    }

    @Override
    public List<MstMenu> findMenusByRoleNames(List<String> roleNames, Integer auditorLevel) {
        if (auditorLevel == null || roleNames == null
                || roleNames.stream().noneMatch(RoleLevels::isLevelBased)) {
            return findMenusByRoleNames(roleNames);
        }
        List<MstMenu> levelMenus = roleLevelMenuMappingRepository
                .findMenusByRoleNameAndLevel(RoleLevels.AUDITOR_ROLE, auditorLevel);
        if (levelMenus.isEmpty()) {
            return findMenusByRoleNames(roleNames);
        }
        List<String> otherRoles = roleNames.stream().filter(r -> !RoleLevels.isLevelBased(r)).toList();
        Map<Long, MstMenu> merged = new TreeMap<>();
        levelMenus.forEach(menu -> merged.put(menu.getMenuId(), menu));
        findMenusByRoleNames(otherRoles).forEach(menu -> merged.putIfAbsent(menu.getMenuId(), menu));
        return List.copyOf(merged.values());
    }

    private List<String> resolveRoleCandidates(List<String> roleNames) {
        if (roleNames == null || roleNames.isEmpty()) {
            return List.of();
        }

        Set<String> candidates = new LinkedHashSet<>();
        for (String roleName : roleNames) {
            if (roleName == null || roleName.isBlank()) {
                continue;
            }

            String normalized = roleName.trim().toUpperCase(Locale.ROOT);
            candidates.add(normalized);
            if (normalized.startsWith("ROLE_")) {
                candidates.add(normalized.substring(5));
            } else {
                candidates.add("ROLE_" + normalized);
            }
        }
        return List.copyOf(candidates);
    }
}
