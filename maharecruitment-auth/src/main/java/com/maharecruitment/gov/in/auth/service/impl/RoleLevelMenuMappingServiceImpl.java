package com.maharecruitment.gov.in.auth.service.impl;

import java.util.List;
import java.util.stream.IntStream;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.maharecruitment.gov.in.auth.constant.RoleLevels;
import com.maharecruitment.gov.in.auth.entity.MstMenu;
import com.maharecruitment.gov.in.auth.entity.Role;
import com.maharecruitment.gov.in.auth.entity.RoleLevelMenuMapping;
import com.maharecruitment.gov.in.auth.repository.MstMenuRepository;
import com.maharecruitment.gov.in.auth.repository.RoleLevelMenuMappingRepository;
import com.maharecruitment.gov.in.auth.repository.RoleRepository;
import com.maharecruitment.gov.in.auth.service.RoleLevelMenuMappingService;

@Service
@Transactional
public class RoleLevelMenuMappingServiceImpl implements RoleLevelMenuMappingService {

    private final RoleLevelMenuMappingRepository mappingRepository;
    private final RoleRepository roleRepository;
    private final MstMenuRepository menuRepository;

    public RoleLevelMenuMappingServiceImpl(RoleLevelMenuMappingRepository mappingRepository,
            RoleRepository roleRepository, MstMenuRepository menuRepository) {
        this.mappingRepository = mappingRepository;
        this.roleRepository = roleRepository;
        this.menuRepository = menuRepository;
    }

    @Override
    public List<Integer> getLevels() {
        return IntStream.rangeClosed(1, RoleLevels.MAX_LEVEL).boxed().toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<Long> getMenuIds(Long roleId, Integer levelNo) {
        validateLevel(levelNo);
        return mappingRepository.findMenusByRoleIdAndLevel(roleId, levelNo).stream()
                .map(MstMenu::getMenuId).toList();
    }

    @Override
    public void replaceMappings(Long roleId, Integer levelNo, List<Long> menuIds) {
        validateLevel(levelNo);
        Role role = roleRepository.findById(roleId)
                .orElseThrow(() -> new IllegalArgumentException("Role not found for id: " + roleId));
        if (!RoleLevels.isLevelBased(role.getName())) {
            throw new IllegalArgumentException("Levels are not supported for role " + role.getName() + ".");
        }
        List<Long> ids = menuIds == null ? List.of() : menuIds.stream().filter(i -> i != null).distinct().toList();
        List<MstMenu> menus = ids.isEmpty() ? List.of() : menuRepository.findAllById(ids);
        if (menus.size() != ids.size()) {
            throw new IllegalArgumentException("One or more selected menus are invalid.");
        }
        mappingRepository.deleteByRoleIdAndLevel(roleId, levelNo);
        mappingRepository.flush();
        mappingRepository.saveAll(menus.stream().map(m -> new RoleLevelMenuMapping(role, levelNo, m)).toList());
    }

    private void validateLevel(Integer levelNo) {
        if (!RoleLevels.isValidLevel(levelNo)) {
            throw new IllegalArgumentException("Level must be between 1 and " + RoleLevels.MAX_LEVEL + ".");
        }
    }
}
