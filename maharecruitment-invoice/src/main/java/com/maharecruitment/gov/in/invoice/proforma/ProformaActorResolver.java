package com.maharecruitment.gov.in.invoice.proforma;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Component;

import com.maharecruitment.gov.in.auth.constant.RoleLevels;
import com.maharecruitment.gov.in.auth.entity.User;
import com.maharecruitment.gov.in.auth.repository.UserRepository;

/** Works out the signed-in auditor's level and what the Level 1 settings allow that level to do. */
@Component
public class ProformaActorResolver {

    private final UserRepository userRepository;
    private final ProformaLevelStageService levelService;

    public ProformaActorResolver(UserRepository userRepository, ProformaLevelStageService levelService) {
        this.userRepository = userRepository;
        this.levelService = levelService;
    }

    /** The auditor for the proforma screens; levels set to "No access" are refused. */
    public ProformaActor resolve(Authentication authentication) {
        if (!isFinanceUser(authentication)) {
            throw new AccessDeniedException("Proforma invoices are available to Finance users only.");
        }
        String login = login(authentication);
        int level = level(login);
        LevelSetting setting = levelService.settingFor(level);
        if (setting.stage() == ProformaStage.NONE) {
            throw new AccessDeniedException("Level " + level + " has no role in proforma invoices.");
        }
        return new ProformaActor(login, level, setting.stage(), setting.taxInvoice());
    }

    /** The auditor's actor, or null for other roles and for levels with no role. */
    public ProformaActor tryResolve(Authentication authentication) {
        if (!isFinanceUser(authentication)) {
            return null;
        }
        try {
            return resolve(authentication);
        } catch (AccessDeniedException ex) {
            return null;
        }
    }

    /** Whether the user may generate tax invoices: always for other roles, by the level settings for auditors. */
    public boolean canGenerateTaxInvoice(Authentication authentication) {
        if (!isFinanceUser(authentication)) {
            return true;
        }
        LevelSetting setting = levelService.settingFor(level(login(authentication)));
        return setting.taxInvoice() && setting.stage() == ProformaStage.GENERATE;
    }

    public void requireTaxInvoiceAccess(Authentication authentication) {
        if (!canGenerateTaxInvoice(authentication)) {
            throw new AccessDeniedException("Your Finance level is not allowed to generate tax invoices.");
        }
    }

    public int requireFinanceLevel(Authentication authentication) {
        if (!isFinanceUser(authentication)) {
            throw new AccessDeniedException("Finance access is required.");
        }
        return level(login(authentication));
    }

    public void requireLevelOne(Authentication authentication) {
        if (requireFinanceLevel(authentication) != 1) {
            throw new AccessDeniedException("Only Finance Level 1 can manage finance masters.");
        }
    }

    private static boolean isFinanceUser(Authentication authentication) {
        return authentication != null && authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority).anyMatch(RoleLevels::isLevelBased);
    }

    private static String login(Authentication authentication) {
        return authentication.getPrincipal() instanceof UserDetails details ? details.getUsername()
                : authentication.getName();
    }

    private int level(String login) {
        Integer level = userRepository.findByEmailIgnoreCaseAndActiveTrue(login)
                .or(() -> userRepository.findByMobileNoAndActiveTrue(login))
                .map(User::getAuditorLevel).orElse(null);
        if (!RoleLevels.isValidLevel(level)) {
            throw new AccessDeniedException("Your Finance level is not assigned. Ask an administrator to set it.");
        }
        return level;
    }
}
