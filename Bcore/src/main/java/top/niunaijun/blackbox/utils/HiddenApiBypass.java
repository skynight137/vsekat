package top.niunaijun.blackbox.utils;

import android.content.Context;
import android.os.Build;
import android.util.Log;

import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;

/**
 * Hidden-API exemption for the virtualization engine.
 *
 * History: the in-house meta-reflection route (obtain
 * Class.getDeclaredMethod reflectively, then reach
 * VMRuntime.setHiddenApiExemptions through it) worked while the app
 * targeted SDK 28, because greylist-max-* members were still
 * reachable. At targetSdk 30 on Android 12 it fails outright —
 * live log 2026-12-30: "Hidden-API exemption native=false
 * java=false", every hidden member denied, ActivityThread
 * .getApplicationThread() reflection returned null, and the server
 * killed the guest process at attach ("Client returned no Android
 * application thread") before the guest Application (PairIP or
 * otherwise) was ever created. Meta-reflection is blocked on
 * Android 11+ by design.
 *
 * Primary route is now LSPosed AndroidHiddenApiBypass (Apache-2.0,
 * Maven Central — an official dependency source), which uses the
 * Unsafe route that is not subject to the caller check. The old
 * meta-reflection stays as a fallback for older Android versions.
 *
 * Returns true only after verifying hidden members the engine
 * actually needs are reachable; logs the outcome either way,
 * never fails silently.
 */
public final class HiddenApiBypass {

    private static final String TAG = "HiddenApiBypass";
    private static volatile boolean unsealed;

    private HiddenApiBypass() {
    }

    public static boolean unseal(Context context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
            return true;
        }
        if (unsealed) {
            return true;
        }
        String route = "lsposed-unsafe";
        try {
            boolean ok = org.lsposed.hiddenapibypass.HiddenApiBypass
                    .setHiddenApiExemptions("");
            if (!ok) {
                throw new IllegalStateException(
                        "setHiddenApiExemptions returned false");
            }
        } catch (Throwable t) {
            Log.w(TAG, "LSPosed exemption failed, trying meta-reflection: "
                    + describe(t));
            route = "meta-reflection";
            try {
                metaReflectionExempt();
            } catch (Throwable t2) {
                Log.e(TAG, "hidden API exemption FAILED (both routes): "
                        + describe(t2));
                return false;
            }
        }
        try {
            verify();
            unsealed = true;
            Log.i(TAG, "hidden API exemptions installed and verified via "
                    + route);
            return true;
        } catch (Throwable t) {
            Log.e(TAG, "hidden API exemption via " + route
                    + " did not verify: " + describe(t));
            return false;
        }
    }

    /** Hidden members the engine cannot run without. */
    private static void verify() throws Exception {
        // Field.artField is what native init needs.
        Field artField = Field.class.getDeclaredField("artField");
        artField.setAccessible(true);
        // Guest attach: server kills the process when this is null.
        Class<?> activityThread = Class.forName("android.app.ActivityThread");
        Method getApplicationThread =
                activityThread.getDeclaredMethod("getApplicationThread");
        getApplicationThread.setAccessible(true);
    }

    private static void metaReflectionExempt() throws Exception {
        Method getDeclaredMethod = Class.class.getDeclaredMethod(
                "getDeclaredMethod", String.class, Class[].class);

        Class<?> vmRuntimeClass = Class.forName("dalvik.system.VMRuntime");
        Method getRuntime = (Method) getDeclaredMethod.invoke(
                vmRuntimeClass, "getRuntime", new Class[0]);
        getRuntime.setAccessible(true);
        Object runtime = getRuntime.invoke(null);

        Method setExemptions = (Method) getDeclaredMethod.invoke(
                vmRuntimeClass, "setHiddenApiExemptions",
                new Class[]{String[].class});
        setExemptions.setAccessible(true);
        setExemptions.invoke(runtime, (Object) new String[]{"L"});
    }

    private static String describe(Throwable t) {
        Throwable cause = t instanceof InvocationTargetException
                ? ((InvocationTargetException) t).getTargetException()
                : t.getCause();
        return cause != null ? t + " caused by " + cause : String.valueOf(t);
    }
}
