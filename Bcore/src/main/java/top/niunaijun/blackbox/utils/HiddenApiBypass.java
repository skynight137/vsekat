package top.niunaijun.blackbox.utils;

import android.content.Context;
import android.os.Build;
import android.util.Log;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

/**
 * In-house hidden-API exemption (replaces tiann/FreeReflection,
 * which only shipped via JitPack).
 *
 * Direct reflection on dalvik.system.VMRuntime is itself subject to
 * hidden-API enforcement on Android 9+ and silently fails there
 * (the 2026-12-29 guest crash: exemption never installed, then
 * Field.getArtField() unresolved in native init). Use the
 * meta-reflection route FreeReflection used: obtain
 * Class.getDeclaredMethod itself reflectively, so the caller the
 * platform sees is java.lang.reflect, then reach
 * VMRuntime.getRuntime/setHiddenApiExemptions through it.
 *
 * Returns true only after verifying a hidden member is actually
 * reachable; logs the outcome either way, never fails silently.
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
        try {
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

            // Verify: a hidden member must now resolve by direct
            // reflection. Field.artField is what native init needs.
            Field artField = Field.class.getDeclaredField("artField");
            artField.setAccessible(true);
            unsealed = true;
            Log.i(TAG, "hidden API exemptions installed and verified");
            return true;
        } catch (Throwable t) {
            Log.e(TAG, "hidden API exemption FAILED: " + t);
            return false;
        }
    }
}
