package top.niunaijun.blackbox.core.system.pm;

import android.content.pm.PackageParser;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;

/**
 * Merges components declared in split APK manifests into the base package.
 *
 * Some apps (Chrome is the known case) ship with definitions_in_split:
 * the whole application_definitions block, including the MAIN/LAUNCHER
 * activity-alias, lives in a split APK and is absent from the base APK.
 * Parsing only the base therefore produces a virtual package with no
 * launch activity at all. The system PackageManager merges split
 * manifests; the virtual install must do the same.
 */
public final class SplitComponentMerger {

    private SplitComponentMerger() {
    }

    /** Adds source entries whose key is not already present. Returns count added. */
    static <T> int merge(List<T> target, List<T> source, Function<T, String> key) {
        if (target == null || source == null || source.isEmpty()) {
            return 0;
        }
        Set<String> seen = new HashSet<>();
        for (T item : target) {
            String k = key.apply(item);
            if (k != null) {
                seen.add(k);
            }
        }
        int added = 0;
        for (T item : source) {
            String k = key.apply(item);
            if (k == null || seen.add(k)) {
                target.add(item);
                added++;
            }
        }
        return added;
    }

    /** Merges all component lists of a split package into the base package. */
    static int mergePackage(PackageParser.Package base, PackageParser.Package split) {
        if (base == null || split == null) {
            return 0;
        }
        int added = 0;
        added += merge(base.activities, split.activities, a -> a.info.name);
        added += merge(base.receivers, split.receivers, a -> a.info.name);
        added += merge(base.services, split.services, s -> s.info.name);
        added += merge(base.providers, split.providers, p -> p.info.name);
        added += merge(base.instrumentation, split.instrumentation, i -> i.info.name);
        added += merge(base.permissions, split.permissions, p -> p.info.name);
        added += merge(base.permissionGroups, split.permissionGroups, p -> p.info.name);
        added += merge(base.requestedPermissions, split.requestedPermissions, p -> p);
        return added;
    }

    /** True when any activity/alias declares MAIN + LAUNCHER. */
    static boolean hasLauncherActivity(BPackage pkg) {
        if (pkg == null || pkg.activities == null) {
            return false;
        }
        for (BPackage.Activity activity : pkg.activities) {
            if (activity.intents == null) {
                continue;
            }
            for (BPackage.ActivityIntentInfo intent : activity.intents) {
                if (intent.intentFilter != null
                        && intent.intentFilter.hasAction("android.intent.action.MAIN")
                        && intent.intentFilter.hasCategory("android.intent.category.LAUNCHER")) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * Normalizes a manifest class name (activity or alias targetActivity)
     * to a fully qualified name, mirroring Android's own rules.
     */
    public static String normalizeClassName(String packageName, String className) {
        if (className == null || className.isEmpty()) {
            return className;
        }
        if (className.startsWith(".")) {
            return packageName + className;
        }
        if (className.indexOf('.') < 0) {
            return packageName + "." + className;
        }
        return className;
    }
}
