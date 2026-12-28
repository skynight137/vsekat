package top.niunaijun.blackbox.core.system;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class DaemonServiceTest {
    @Test
    public void foregroundOnlyWhenEnabled() {
        assertTrue(DaemonService.shouldForeground(null, true));
        assertFalse(DaemonService.shouldForeground(null, false));
    }

    @Test
    public void demoteAlwaysWins() {
        assertFalse(DaemonService.shouldForeground(DaemonService.ACTION_DEMOTE, true));
        assertFalse(DaemonService.shouldForeground(DaemonService.ACTION_DEMOTE, false));
    }
}
