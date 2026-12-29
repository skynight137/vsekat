package top.niunaijun.blackbox.app;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class LauncherWatchdogTest {
    @Test
    public void firesOnlyWhileSplashStillForeground() {
        assertTrue(LauncherActivity.shouldFireWatchdog(false, false));
        // Guest reached its own activity: splash paused, no fire.
        assertFalse(LauncherActivity.shouldFireWatchdog(true, false));
        assertFalse(LauncherActivity.shouldFireWatchdog(false, true));
        assertFalse(LauncherActivity.shouldFireWatchdog(true, true));
    }
}
