package com.maharecruitment.gov.in.auth.constant;

import java.util.Locale;

/** Roles whose users carry a level (1 = highest) that decides which menus they see. */
public final class RoleLevels {

    public static final String FINANCE_ROLE = "ROLE_FINANCE";
    public static final int MAX_LEVEL = 5;

    private RoleLevels() {
    }

    public static boolean isLevelBased(String roleName) {
        return roleName != null && FINANCE_ROLE.equals(roleName.trim().toUpperCase(Locale.ROOT));
    }

    public static boolean isValidLevel(Integer level) {
        return level != null && level >= 1 && level <= MAX_LEVEL;
    }
}
