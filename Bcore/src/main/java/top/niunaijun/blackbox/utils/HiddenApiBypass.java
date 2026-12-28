package top.niunaijun.blackbox.utils;

import android.content.Context;
import android.os.Build;

import java.lang.reflect.Method;

/**
 * In-house hidden-API exemption (replaces tiann/FreeReflection,
 * which only shipped via JitPack).
 *
 * Uses the platform's own VMRuntime.setHiddenApiExemptions via
 * reflection on Class.forName / getDeclaredMethod, which are not
 * themselves hidden. Best-effort: returns false instead of
 * throwing when the platform refuses.
 */
public final class HiddenApiBypass {

    private HiddenApiBypass() {
    }

    public static boolean unseal(Context context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
            return true;
        }
        try {
            Class<?> vmRuntimeClass = Class.forName("dalvik.system.VMRuntime");
            Method getRuntime = vmRuntimeClass.getDeclaredMethod("getRuntime");
            getRuntime.setAccessible(true);
            Object runtime = getRuntime.invoke(null);
            Method setExemptions = vmRuntimeClass.getDeclaredMethod(
                    "setHiddenApiExemptions", String[].class);
            setExemptions.setAccessible(true);
            setExemptions.invoke(runtime, (Object) new String[]{"L"});
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }
}
