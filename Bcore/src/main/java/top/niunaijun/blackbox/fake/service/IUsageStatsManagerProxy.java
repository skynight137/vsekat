package top.niunaijun.blackbox.fake.service;

import android.os.IBinder;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.Collections;
import java.util.List;

import black.android.os.BRServiceManager;
import top.niunaijun.blackbox.fake.hook.BinderInvocationStub;
import top.niunaijun.blackbox.utils.MethodParameterUtils;
import top.niunaijun.blackbox.utils.Slog;

/**
 * GMS netscheduler calls UsageStatsManager.isAppInactive(guestPkg);
 * UsageStatsService throws "com.google.android.gms from uid <host>
 * not allowed to perform GET_USAGE_STATS" and the GMS process dies,
 * which surfaces to guests as "Install Google Play services".
 * The host app holds no usage-access grant either, so rewriting the
 * package cannot pass; answer the standby queries locally instead.
 */
public class IUsageStatsManagerProxy extends BinderInvocationStub {
    public static final String TAG = "IUsageStatsManagerProxy";
    private static final String NAME = "usagestats";

    public IUsageStatsManagerProxy() {
        super(BRServiceManager.get().getService(NAME));
    }

    @Override
    protected Object getWho() {
        IBinder service = BRServiceManager.get().getService(NAME);
        try {
            Class<?> stub = Class.forName("android.app.usage.IUsageStatsManager$Stub");
            Method asInterface = stub.getMethod("asInterface", IBinder.class);
            return asInterface.invoke(null, service);
        } catch (Throwable e) {
            return null;
        }
    }

    @Override
    protected void inject(Object baseInvocation, Object proxyInvocation) {
        replaceSystemService(NAME);
    }

    @Override
    public boolean isBadEnv() {
        return BRServiceManager.get().getService(NAME) == null;
    }

    @Override
    public Object invoke(Object proxy, Method method, Object[] args) throws Throwable {
        String name = method.getName();
        if ("isAppInactive".equals(name)) {
            return false;
        }
        if ("getAppStandbyBucket".equals(name)) {
            return 10; // UsageStatsManager.STANDBY_BUCKET_ACTIVE
        }
        MethodParameterUtils.replaceAllAppPkg(args);
        try {
            return super.invoke(proxy, method, args);
        } catch (Throwable t) {
            Throwable cause = t instanceof InvocationTargetException && t.getCause() != null
                    ? t.getCause() : t;
            if (cause instanceof SecurityException) {
                Slog.w(TAG, name + " denied, safe default: " + cause.getMessage());
                return safeDefault(method.getReturnType());
            }
            throw t;
        }
    }

    static Object safeDefault(Class<?> returnType) {
        if (returnType == boolean.class) return false;
        if (returnType == int.class) return 0;
        if (returnType == long.class) return 0L;
        if (List.class.isAssignableFrom(returnType)) return Collections.emptyList();
        return null;
    }
}
