package top.niunaijun.blackbox.core.system.user;

import java.util.Collection;

/**
 * The main space (user 0) must always exist. After the last guest is
 * uninstalled the persisted user list can be empty (or user 0 missing),
 * and installs then failed with "User info has not loaded" / total
 * users 0. Bootstrap decides when user 0 has to be (re)created.
 */
final class MainUserBootstrap {

    private MainUserBootstrap() {
    }

    static boolean needsMainUser(Collection<Integer> userIds) {
        return userIds == null || !userIds.contains(BUserManagerService.MAIN_USER_ID);
    }
}
