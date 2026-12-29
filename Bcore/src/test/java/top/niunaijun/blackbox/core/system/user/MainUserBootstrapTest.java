package top.niunaijun.blackbox.core.system.user;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.Collections;

import org.junit.Test;

public class MainUserBootstrapTest {

    @Test
    public void uninstallLastGuestLeavesEmptyListNeedsMainUser() {
        // Reproduction: uninstall PASS, then total users=0 and the next
        // install failed. An empty persisted list must bootstrap user 0.
        assertTrue(MainUserBootstrap.needsMainUser(Collections.emptyList()));
        assertTrue(MainUserBootstrap.needsMainUser(null));
    }

    @Test
    public void missingMainUserAmongOthersNeedsBootstrap() {
        assertTrue(MainUserBootstrap.needsMainUser(Arrays.asList(1, 2)));
    }

    @Test
    public void existingMainUserIsKept() {
        assertFalse(MainUserBootstrap.needsMainUser(Collections.singletonList(0)));
        assertFalse(MainUserBootstrap.needsMainUser(Arrays.asList(0, 1)));
    }
}
