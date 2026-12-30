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
            // "L" is the canonical LSPosed prefix (every class
            // signature starts with L). The empty prefix shipped in
            // batch24 returned true live but did not exempt:
            // Field.artField still NoSuchField on Android 12 /
            // targetSdk 30, exemption java=false, PairIP guests
            // died on hidden InstallSourceInfo constructor.
            boolean ok = org.lsposed.hiddenapibypass.HiddenApiBypass
                    .setHiddenApiExemptions("L");
            org.lsposed.hiddenapibypass.HiddenApiBypass
                    .addHiddenApiExemptions("L");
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
        // Guest attach: server kills the process when this is null.
        Class<?> activityThread = Class.forName("android.app.ActivityThread");
        Method getApplicationThread =
                activityThread.getDeclaredMethod("getApplicationThread");
        getApplicationThread.setAccessible(true);
        // PairIP guests read InstallSourceInfo during Application
        // creation; its constructor is hidden. This is the member
        // whose denial killed X-plore live (plain Application
        // fallback -> ClassCast crash-loop).
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            return;
        }
        Class<?> installSourceInfo =
                Class.forName("android.content.pm.InstallSourceInfo");
        boolean ctorVisible = false;
        for (java.lang.reflect.Constructor<?> ctor
                : installSourceInfo.getDeclaredConstructors()) {
            ctor.setAccessible(true);
            ctorVisible = true;
        }
        if (!ctorVisible) {
            throw new NoSuchMethodException(
                    "InstallSourceInfo constructor not visible");
        }
        // Field.artField is what native init wants, but it is not
        // present on every ROM (live joyeuse Android 12:
        // NoSuchField even though other members may exempt), so it
        // is diagnostic only, never the verify gate.
        try {
            Field artField = Field.class.getDeclaredField("artField");
            artField.setAccessible(true);
            Log.i(TAG, "verify: Field.artField reachable");
        } catch (Throwable t) {
            Log.w(TAG, "verify: Field.artField unreachable (non-fatal): " + t);
        }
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
