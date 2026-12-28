package top.niunaijun.blackbox.core.system;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class DaemonServiceTest {
    @Test
    public void foregroundOnlyWhenEnabled() {
        assertTrue(DaemonPolicy.shouldForeground(null, true));
        assertFalse(DaemonPolicy.shouldForeground(null, false));
    }

    @Test
    public void demoteAlwaysWins() {
        assertFalse(DaemonPolicy.shouldForeground(DaemonService.ACTION_DEMOTE, true));
        assertFalse(DaemonPolicy.shouldForeground(DaemonService.ACTION_DEMOTE, false));
    }
}
