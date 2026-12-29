package top.niunaijun.blackbox.fake.service;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.List;

public class GuestIdentityRewriteTest {

    @Test
    public void broadcastUserAllMapsToHost() {
        Object[] args = {"caller", null, -1};
        IActivityManagerProxy.BroadcastIntent.normalizeBroadcastUser(args, 0, 0);
        assertEquals(0, args[2]);
    }

    @Test
    public void broadcastVirtualUserMapsToHost() {
        Object[] args = {"caller", null, 10};
        IActivityManagerProxy.BroadcastIntent.normalizeBroadcastUser(args, 10, 0);
        assertEquals(0, args[2]);
    }

    @Test
    public void broadcastOtherUserUntouched() {
        Object[] args = {"caller", null, 11};
        IActivityManagerProxy.BroadcastIntent.normalizeBroadcastUser(args, 10, 0);
        assertEquals(11, args[2]);
    }

    @Test
    public void clipboardUserAfterPackageMapsToHost() {
        Object[] args = {"com.vsekat.space", 10, 0};
        IClipboardProxy.normalizeUserArg(args, 10, 0);
        assertEquals(0, args[1]);
        assertEquals(0, args[2]);
    }

    @Test
    public void playServicesNagFiltered() {
        assertTrue(INotificationManagerProxy.isPlayServicesNag(
                "Install Google Play services",
                "Install Google Play services to continue using Chrome."));
        assertEquals(false, INotificationManagerProxy.isPlayServicesNag(
                "Sky Browser update available", "dev-88 is ready"));
    }

    @Test
    public void usageStatsSafeDefaults() {
        assertEquals(false, IUsageStatsManagerProxy.safeDefault(boolean.class));
        assertEquals(0, IUsageStatsManagerProxy.safeDefault(int.class));
        assertTrue(((List<?>) IUsageStatsManagerProxy.safeDefault(List.class)).isEmpty());
        assertNull(IUsageStatsManagerProxy.safeDefault(String.class));
    }
}
