package top.niunaijun.blackbox.core.system.pm;

import android.content.pm.PackageParser;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;

import top.niunaijun.blackbox.utils.compat.PackageParserAccess;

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
            if (item == null) {
                continue;
            }
            String k = key.apply(item);
            if (k != null) {
                seen.add(k);
            }
        }
        int added = 0;
        for (T item : source) {
            if (item == null) {
                continue;
            }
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
        // Reflection reads only (PackageParserAccess): direct stub
        // field access is linking-denied for max-target-* members at
        // targetSdk 30. Lists are the parser's own lists, so merging
        // into them mutates the base package as before; a denied list
        // read degrades to empty and merges nothing for that type.
        int added = 0;
        added += merge(PackageParserAccess.activities(base),
                PackageParserAccess.activities(split),
                a -> nameOf(PackageParserAccess.activityInfo(a)));
        added += merge(PackageParserAccess.receivers(base),
                PackageParserAccess.receivers(split),
                a -> nameOf(PackageParserAccess.activityInfo(a)));
        added += merge(PackageParserAccess.services(base),
                PackageParserAccess.services(split),
                svc -> nameOf(PackageParserAccess.serviceInfo(svc)));
        added += merge(PackageParserAccess.providers(base),
                PackageParserAccess.providers(split),
                prov -> nameOf(PackageParserAccess.providerInfo(prov)));
        added += merge(PackageParserAccess.instrumentation(base),
                PackageParserAccess.instrumentation(split),
                i -> nameOf(PackageParserAccess.instrumentationInfo(i)));
        added += merge(PackageParserAccess.permissions(base),
                PackageParserAccess.permissions(split),
                perm -> nameOf(PackageParserAccess.permissionInfo(perm)));
        added += merge(PackageParserAccess.permissionGroups(base),
                PackageParserAccess.permissionGroups(split),
                g -> nameOf(PackageParserAccess.permissionGroupInfo(g)));
        added += merge(PackageParserAccess.requestedPermissions(base),
                PackageParserAccess.requestedPermissions(split), perm -> perm);
        return added;
    }

    private static String nameOf(android.content.pm.PackageItemInfo info) {
        return info == null ? null : info.name;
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
