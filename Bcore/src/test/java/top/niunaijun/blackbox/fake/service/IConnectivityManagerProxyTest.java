package top.niunaijun.blackbox.fake.service;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class IConnectivityManagerProxyTest {

    @Test
    public void virtualUidArgRewrittenToHostUid() {
        // getNetworkInfoForUid(networkType, virtualUid, ignoreBlocked)
        Object[] args = new Object[]{1, 10123, false};
        IConnectivityManagerProxy.rewriteUidArg(args, 1, 10781);
        assertEquals(1, args[0]);
        assertEquals(10781, args[1]);
        assertEquals(false, args[2]);
    }

    @Test
    public void rewriteIgnoresBadIndexAndNonInt() {
        Object[] args = new Object[]{"pkg"};
        IConnectivityManagerProxy.rewriteUidArg(args, 0, 10781);
        IConnectivityManagerProxy.rewriteUidArg(args, 5, 10781);
        IConnectivityManagerProxy.rewriteUidArg(null, 0, 10781);
        assertEquals("pkg", args[0]);
    }
}
