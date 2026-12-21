package com.maharecruitment.gov.in.invoice.proforma;

import java.util.Comparator;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.maharecruitment.gov.in.auth.constant.RoleLevels;
import com.maharecruitment.gov.in.auth.entity.User;
import com.maharecruitment.gov.in.auth.repository.UserRepository;
import com.maharecruitment.gov.in.invoice.exception.TaxInvoiceException;

/**
 * What each auditor level may do: its proforma invoice step (generate, review, approve) and whether it may generate
 * tax invoices. Level 1 stays the approver; the level 1 auditor changes the rest, as long as every step is still
 * covered by at least one level.
 */
@Service
public class ProformaLevelStageService {

    private final ProformaLevelStageRepository repository;

    private final UserRepository userRepository;

    public ProformaLevelStageService(ProformaLevelStageRepository repository, UserRepository userRepository) {
        this.repository = repository;
        this.userRepository = userRepository;
    }

    /** Active users holding the auditor role, with their assigned level. */
    @Transactional(readOnly = true)
    public List<AuditorUserView> auditorUsers() {
        return userRepository.findDistinctUsersByRoleNames(List.of(RoleLevels.FINANCE_ROLE)).stream()
                .filter(user -> Boolean.TRUE.equals(user.getActive()))
                .sorted(Comparator.comparing(user -> String.valueOf(user.getName()).toLowerCase()))
                .map(user -> new AuditorUserView(user.getId(), user.getName(), user.getEmail(),
                        user.getAuditorLevel()))
                .toList();
    }

    /** Level 1 assigns each auditor user a level (1 to 5); users not listed are left unchanged. */
    @Transactional
    public void assignUserLevels(Map<Long, Integer> levels, ProformaActor actor) {
        if (!actor.canConfigure()) {
            throw new TaxInvoiceException("Only the Level 1 Finance user can assign Finance levels.");
        }
        if (levels.isEmpty()) {
            return;
        }
        Map<Long, User> auditors = new LinkedHashMap<>();
        userRepository.findDistinctUsersByRoleNames(List.of(RoleLevels.FINANCE_ROLE))
                .forEach(user -> auditors.put(user.getId(), user));
        levels.forEach((id, level) -> {
            User user = auditors.get(id);
            if (user == null || !RoleLevels.isValidLevel(level)) {
                throw new TaxInvoiceException("Choose a level from 1 to " + RoleLevels.MAX_LEVEL + " for each Finance user.");
            }
        });
        boolean levelOneStays = auditors.values().stream().filter(user -> Boolean.TRUE.equals(user.getActive()))
                .anyMatch(user -> Integer.valueOf(ProformaActor.SETTINGS_LEVEL)
                        .equals(levels.getOrDefault(user.getId(), user.getAuditorLevel())));
        if (!levelOneStays) {
            throw new TaxInvoiceException("At least one active Finance user must remain at Level 1.");
        }
        levels.forEach((id, level) -> {
            User user = auditors.get(id);
            if (!level.equals(user.getAuditorLevel())) {
                user.setAuditorLevel(level);
                userRepository.save(user);
            }
        });
    }

    /** Level 1 approves, level 2 reviews and the rest generate; every level may generate tax invoices. */
    static ProformaStage defaultStage(int level) {
        return level == 1 ? ProformaStage.APPROVE : level == 2 ? ProformaStage.REVIEW : ProformaStage.GENERATE;
    }

    @Transactional(readOnly = true)
    public Map<Integer, LevelSetting> settings() {
        Map<Integer, ProformaLevelStageRepository.StoredLevel> stored = repository.findAll();
        Map<Integer, LevelSetting> settings = new LinkedHashMap<>();
        for (int level = 1; level <= RoleLevels.MAX_LEVEL; level++) {
            ProformaLevelStageRepository.StoredLevel row = stored.get(level);
            settings.put(level, row == null ? new LevelSetting(defaultStage(level), true)
                    : new LevelSetting(ProformaStage.valueOf(row.stage()), row.taxInvoice()));
        }
        LevelSetting top = settings.get(ProformaActor.SETTINGS_LEVEL);
        settings.put(ProformaActor.SETTINGS_LEVEL, new LevelSetting(ProformaStage.APPROVE, top.taxInvoice()));
        return settings;
    }

    @Transactional(readOnly = true)
    public Map<Integer, ProformaStage> stages() {
        Map<Integer, ProformaStage> stages = new LinkedHashMap<>();
        settings().forEach((level, setting) -> stages.put(level, setting.stage()));
        return stages;
    }

    @Transactional(readOnly = true)
    public ProformaStage stageFor(int level) {
        return settingFor(level).stage();
    }

    @Transactional(readOnly = true)
    public LevelSetting settingFor(int level) {
        return settings().getOrDefault(level, new LevelSetting(ProformaStage.NONE, false));
    }

    @Transactional
    public void update(Map<Integer, LevelSetting> requested, ProformaActor actor) {
        if (!actor.canConfigure()) {
            throw new TaxInvoiceException("Only the Level 1 Finance user can change the level settings.");
        }
        Map<Integer, LevelSetting> updated = new LinkedHashMap<>();
        for (int level = 1; level <= RoleLevels.MAX_LEVEL; level++) {
            LevelSetting setting = requested.get(level);
            if (setting == null || setting.stage() == null) {
                throw new TaxInvoiceException("Choose what Level " + level + " does.");
            }
            updated.put(level, setting);
        }
        if (updated.get(ProformaActor.SETTINGS_LEVEL).stage() != ProformaStage.APPROVE) {
            throw new TaxInvoiceException("Level 1 always approves proforma invoices.");
        }
        for (ProformaStage required : EnumSet.of(ProformaStage.GENERATE, ProformaStage.REVIEW, ProformaStage.APPROVE)) {
            if (updated.values().stream().noneMatch(setting -> setting.stage() == required)) {
                throw new TaxInvoiceException("At least one level must " + required.getLabel().toLowerCase()
                        + " proforma invoices.");
            }
        }
        if (updated.values().stream().noneMatch(LevelSetting::taxInvoice)) {
            throw new TaxInvoiceException("At least one level must be allowed to generate tax invoices.");
        }
        updated.forEach((level, setting) ->
                repository.upsert(level, setting.stage(), setting.taxInvoice(), actor.loginId()));
    }
}
