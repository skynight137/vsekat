package top.niunaijun.blackbox.fake.service;

import android.content.Context;
import android.os.IBinder;

import java.lang.reflect.Method;

import black.android.os.BRServiceManager;
import top.niunaijun.blackbox.BlackBoxCore;
import top.niunaijun.blackbox.app.BActivityThread;
import top.niunaijun.blackbox.fake.hook.BinderInvocationStub;
import top.niunaijun.blackbox.utils.MethodParameterUtils;

/**
 * Guests run under the host uid, but ClipboardManager passes the guest
 * package as calling package; ClipboardService rejects it with
 * "Package <guest> does not belong to <host uid>". Chromium reads the
 * clipboard description on every window-focus change, so Lemur died on
 * focus and Chrome stalled at first-run. Rewrite the calling package
 * (and virtual user id) to the host identity the uid actually owns.
 */
public class IClipboardProxy extends BinderInvocationStub {
    public static final String TAG = "IClipboardProxy";

    public IClipboardProxy() {
        super(BRServiceManager.get().getService(Context.CLIPBOARD_SERVICE));
    }

    @Override
    protected Object getWho() {
        IBinder service = BRServiceManager.get().getService(Context.CLIPBOARD_SERVICE);
        try {
            Class<?> stub = Class.forName("android.content.IClipboard$Stub");
            Method asInterface = stub.getMethod("asInterface", IBinder.class);
            return asInterface.invoke(null, service);
        } catch (Throwable e) {
            return null;
        }
    }

    @Override
    protected void inject(Object baseInvocation, Object proxyInvocation) {
        replaceSystemService(Context.CLIPBOARD_SERVICE);
    }

    @Override
    public boolean isBadEnv() {
        return BRServiceManager.get().getService(Context.CLIPBOARD_SERVICE) == null;
    }

    @Override
    public Object invoke(Object proxy, Method method, Object[] args) throws Throwable {
        MethodParameterUtils.replaceAllAppPkg(args);
        normalizeUserArg(args, BActivityThread.getUserId(), BlackBoxCore.getHostUserId());
        return super.invoke(proxy, method, args);
    }

    /** userId follows the calling-package string in IClipboard methods. */
    static void normalizeUserArg(Object[] args, int virtualUserId, int hostUserId) {
        if (args == null || virtualUserId == hostUserId) return;
        for (int i = 0; i + 1 < args.length; i++) {
            if (args[i] instanceof String && args[i + 1] instanceof Integer
                    && (Integer) args[i + 1] == virtualUserId) {
                args[i + 1] = hostUserId;
                return;
            }
        }
    }
}
