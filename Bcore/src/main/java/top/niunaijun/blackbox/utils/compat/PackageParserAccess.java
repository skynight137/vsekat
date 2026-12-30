package top.niunaijun.blackbox.utils.compat;

import android.content.pm.ActivityInfo;
import android.content.pm.ApplicationInfo;
import android.content.pm.ConfigurationInfo;
import android.content.pm.FeatureInfo;
import android.content.pm.InstrumentationInfo;
import android.content.pm.PackageParser;
import android.content.pm.PermissionGroupInfo;
import android.content.pm.PermissionInfo;
import android.content.pm.ProviderInfo;
import android.content.pm.ServiceInfo;
import android.content.pm.Signature;
import android.os.Bundle;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

import black.android.content.pm.BRPackageParserActivity;
import black.android.content.pm.BRPackageParserComponent;
import black.android.content.pm.BRPackageParserInstrumentation;
import black.android.content.pm.BRPackageParserIntentInfo;
import black.android.content.pm.BRPackageParserPackage;
import black.android.content.pm.BRPackageParserPermission;
import black.android.content.pm.BRPackageParserPermissionGroup;
import black.android.content.pm.BRPackageParserProvider;
import black.android.content.pm.BRPackageParserService;
import black.android.content.pm.BRPackageParserSigningDetails;
import top.niunaijun.blackbox.utils.Slog;

/**
 * Null-safe reflection access to the hidden PackageParser object graph.
 *
 * Direct field access compiled against the stub classes in
 * {@code android.content.pm.PackageParser} is linking access: at
 * targetSdk 30 the platform denies max-target-* members at link time
 * (observed live: SigningDetails.pastSigningCertificates,
 * max-target-o, NoSuchFieldError during guest install), and no
 * hidden-API exemption rescues a denied link. Every install-path read
 * or write of a PackageParser member therefore goes through here:
 * reflection via the BR proxies (which return null instead of
 * throwing when a member is denied or absent), with explicit
 * fallbacks so a denied optional member degrades instead of failing
 * the whole install. Essential members (packageName) are validated
 * by the caller via {@link #isUsable(PackageParser.Package)}.
 */
public final class PackageParserAccess {

    private static final String TAG = "PackageParserAccess";
    private static final Set<String> WARNED = ConcurrentHashMap.newKeySet();

    private PackageParserAccess() {
    }

    // ---- pure fallback logic (unit-tested) ----

    public static <T> List<T> listOrEmpty(List<T> list) {
        return list == null ? new ArrayList<>() : list;
    }

    public static int intOrDefault(Integer value, int fallback) {
        return value == null ? fallback : value;
    }

    public static boolean boolOrDefault(Boolean value, boolean fallback) {
        return value == null ? fallback : value;
    }

    /**
     * Legacy GET_SIGNATURES semantics: past certificates (which end
     * with the current signer after a rotation) win when present,
     * otherwise the current signatures. Either may be null when
     * reflection was denied; the caller then falls back to the
     * public archive-info API.
     */
    public static <T> T[] chooseFirstNonEmpty(T[] first, T[] second) {
        if (first != null && first.length > 0) {
            return first;
        }
        return second;
    }

    /**
     * First non-empty code path. Package.baseCodePath is
     * max-target-o: reflection is denied at targetSdk 30 (observed
     * live, guest install then persisted a null baseCodePath and
     * failed post-install verification). ApplicationInfo.sourceDir
     * is a public field carrying the same base APK path, so it is
     * the fallback, then publicSourceDir.
     */
    public static String chooseCodePath(String reflected, String sourceDir,
                                        String publicSourceDir) {
        if (reflected != null && !reflected.isEmpty()) {
            return reflected;
        }
        if (sourceDir != null && !sourceDir.isEmpty()) {
            return sourceDir;
        }
        if (publicSourceDir != null && !publicSourceDir.isEmpty()) {
            return publicSourceDir;
        }
        return null;
    }

    // ---- Package ----

    public static boolean isUsable(PackageParser.Package pkg) {
        String name = packageName(pkg);
        return name != null && !name.isEmpty();
    }

    public static String packageName(PackageParser.Package pkg) {
        String name = safe("packageName",
                () -> pkg == null ? null : BRPackageParserPackage.get(pkg).packageName());
        if (name == null && pkg != null) {
            warnOnce("packageName", "parsed package has no readable packageName");
        }
        return name;
    }

    public static String sharedUserId(PackageParser.Package pkg) {
        return safe("mSharedUserId",
                () -> pkg == null ? null : BRPackageParserPackage.get(pkg).mSharedUserId());
    }

    public static ApplicationInfo applicationInfo(PackageParser.Package pkg) {
        return safe("applicationInfo",
                () -> pkg == null ? null : BRPackageParserPackage.get(pkg).applicationInfo());
    }

    /** Returns true only when the write is readable back. */
    public static boolean setApplicationInfo(PackageParser.Package pkg, ApplicationInfo info) {
        if (pkg == null || info == null) {
            return false;
        }
        safe("applicationInfo#set", () -> {
            BRPackageParserPackage.get(pkg)._set_applicationInfo(info);
            return null;
        });
        boolean ok = applicationInfo(pkg) == info;
        if (!ok) {
            warnOnce("applicationInfo#set",
                    "applicationInfo write not readable back; parser value kept");
        }
        return ok;
    }

    public static String baseCodePath(PackageParser.Package pkg) {
        String reflected = safe("baseCodePath",
                () -> pkg == null ? null : BRPackageParserPackage.get(pkg).baseCodePath());
        ApplicationInfo info = applicationInfo(pkg);
        String chosen = chooseCodePath(reflected,
                info == null ? null : info.sourceDir,
                info == null ? null : info.publicSourceDir);
        if (chosen != null && !chosen.equals(reflected)) {
            warnOnce("baseCodePath#fallback",
                    "baseCodePath reflection denied; using ApplicationInfo sourceDir");
        }
        return chosen;
    }

    public static String versionName(PackageParser.Package pkg) {
        return safe("mVersionName",
                () -> pkg == null ? null : BRPackageParserPackage.get(pkg).mVersionName());
    }

    public static int versionCode(PackageParser.Package pkg) {
        return intOrDefault(safe("mVersionCode",
                () -> pkg == null ? null : BRPackageParserPackage.get(pkg).mVersionCode()), 0);
    }

    public static int preferredOrder(PackageParser.Package pkg) {
        return intOrDefault(safe("mPreferredOrder",
                () -> pkg == null ? null : BRPackageParserPackage.get(pkg).mPreferredOrder()), 0);
    }

    public static int sharedUserLabel(PackageParser.Package pkg) {
        return intOrDefault(safe("mSharedUserLabel",
                () -> pkg == null ? null : BRPackageParserPackage.get(pkg).mSharedUserLabel()), 0);
    }

    public static Bundle appMetaData(PackageParser.Package pkg) {
        return safe("mAppMetaData",
                () -> pkg == null ? null : BRPackageParserPackage.get(pkg).mAppMetaData());
    }

    public static ArrayList<String> requestedPermissions(PackageParser.Package pkg) {
        List<String> list = safe("requestedPermissions",
                () -> pkg == null ? null : BRPackageParserPackage.get(pkg).requestedPermissions());
        if (list == null) {
            return new ArrayList<>();
        }
        // The parser's own list when possible: split merging mutates
        // it in place, exactly like the old direct field access.
        return list instanceof ArrayList ? (ArrayList<String>) list : new ArrayList<>(list);
    }

    public static ArrayList<String> usesLibraries(PackageParser.Package pkg) {
        List<String> list = safe("usesLibraries",
                () -> pkg == null ? null : BRPackageParserPackage.get(pkg).usesLibraries());
        return list == null ? null : new ArrayList<>(list);
    }

    public static ArrayList<String> usesOptionalLibraries(PackageParser.Package pkg) {
        List<String> list = safe("usesOptionalLibraries",
                () -> pkg == null ? null : BRPackageParserPackage.get(pkg).usesOptionalLibraries());
        return list == null ? null : new ArrayList<>(list);
    }

    public static ArrayList<ConfigurationInfo> configPreferences(PackageParser.Package pkg) {
        List<ConfigurationInfo> list = safe("configPreferences",
                () -> pkg == null ? null : BRPackageParserPackage.get(pkg).configPreferences());
        return list == null ? null : new ArrayList<>(list);
    }

    public static ArrayList<FeatureInfo> reqFeatures(PackageParser.Package pkg) {
        List<FeatureInfo> list = safe("reqFeatures",
                () -> pkg == null ? null : BRPackageParserPackage.get(pkg).reqFeatures());
        return list == null ? null : new ArrayList<>(list);
    }

    @SuppressWarnings("unchecked")
    public static List<PackageParser.Activity> activities(PackageParser.Package pkg) {
        return listOrEmpty(safe("activities",
                () -> pkg == null ? null : BRPackageParserPackage.get(pkg).activities()));
    }

    @SuppressWarnings("unchecked")
    public static List<PackageParser.Activity> receivers(PackageParser.Package pkg) {
        return listOrEmpty(safe("receivers",
                () -> pkg == null ? null : BRPackageParserPackage.get(pkg).receivers()));
    }

    @SuppressWarnings("unchecked")
    public static List<PackageParser.Provider> providers(PackageParser.Package pkg) {
        return listOrEmpty(safe("providers",
                () -> pkg == null ? null : BRPackageParserPackage.get(pkg).providers()));
    }

    @SuppressWarnings("unchecked")
    public static List<PackageParser.Service> services(PackageParser.Package pkg) {
        return listOrEmpty(safe("services",
                () -> pkg == null ? null : BRPackageParserPackage.get(pkg).services()));
    }

    @SuppressWarnings("unchecked")
    public static List<PackageParser.Instrumentation> instrumentation(PackageParser.Package pkg) {
        return listOrEmpty(safe("instrumentation",
                () -> pkg == null ? null : BRPackageParserPackage.get(pkg).instrumentation()));
    }

    @SuppressWarnings("unchecked")
    public static List<PackageParser.Permission> permissions(PackageParser.Package pkg) {
        return listOrEmpty(safe("permissions",
                () -> pkg == null ? null : BRPackageParserPackage.get(pkg).permissions()));
    }

    @SuppressWarnings("unchecked")
    public static List<PackageParser.PermissionGroup> permissionGroups(PackageParser.Package pkg) {
        return listOrEmpty(safe("permissionGroups",
                () -> pkg == null ? null : BRPackageParserPackage.get(pkg).permissionGroups()));
    }

    // ---- Signing ----

    public static Signature[] packageSignatures(PackageParser.Package pkg) {
        return safe("mSignatures",
                () -> pkg == null ? null : BRPackageParserPackage.get(pkg).mSignatures());
    }

    public static Object signingDetails(PackageParser.Package pkg) {
        return safe("mSigningDetails",
                () -> pkg == null ? null : BRPackageParserPackage.get(pkg).mSigningDetails());
    }

    /**
     * Signatures from a SigningDetails object, past-certificates
     * first (legacy semantics). Null when the object is absent or
     * both members were denied; never throws.
     */
    public static Signature[] signaturesFromDetails(Object details) {
        if (details == null) {
            return null;
        }
        Signature[] past = safe("pastSigningCertificates",
                () -> BRPackageParserSigningDetails.get(details).pastSigningCertificates());
        Signature[] current = safe("signatures",
                () -> BRPackageParserSigningDetails.get(details).signatures());
        Signature[] chosen = chooseFirstNonEmpty(past, current);
        if (chosen == null) {
            warnOnce("signingDetails",
                    "SigningDetails present but no readable signatures; archive fallback needed");
        }
        return chosen;
    }

    /**
     * Builds a framework SigningDetails for SigningInfo without
     * touching the shared UNKNOWN singleton. Null when every
     * constructor route was denied; caller leaves signingInfo null.
     */
    public static PackageParser.SigningDetails createSigningDetails(Signature[] signatures) {
        if (signatures == null || signatures.length == 0) {
            return safe("UNKNOWN", () -> BRPackageParserSigningDetails.get().UNKNOWN());
        }
        PackageParser.SigningDetails details = safe("SigningDetails#ctor2",
                () -> BRPackageParserSigningDetails.get()._new(signatures, 1));
        if (details == null) {
            details = safe("SigningDetails#ctor3",
                    () -> BRPackageParserSigningDetails.get()._new(signatures, 1, null));
        }
        if (details == null) {
            warnOnce("SigningDetails#ctor",
                    "could not construct SigningDetails; signingInfo left null");
        }
        return details;
    }

    // ---- Component / info / IntentInfo ----

    public static String componentClassName(Object component) {
        return safe("className",
                () -> component == null ? null : BRPackageParserComponent.get(component).className());
    }

    public static Bundle componentMetaData(Object component) {
        return safe("metaData",
                () -> component == null ? null : BRPackageParserComponent.get(component).metaData());
    }

    @SuppressWarnings("unchecked")
    public static <T> List<T> componentIntents(Object component) {
        List<?> intents = safe("intents",
                () -> component == null ? null : BRPackageParserComponent.get(component).intents());
        return intents == null ? new ArrayList<>() : (List<T>) intents;
    }

    public static ActivityInfo activityInfo(PackageParser.Activity activity) {
        return safe("activity.info",
                () -> activity == null ? null : BRPackageParserActivity.get(activity).info());
    }

    public static ServiceInfo serviceInfo(PackageParser.Service service) {
        return safe("service.info",
                () -> service == null ? null : BRPackageParserService.get(service).info());
    }

    public static ProviderInfo providerInfo(PackageParser.Provider provider) {
        return safe("provider.info",
                () -> provider == null ? null : BRPackageParserProvider.get(provider).info());
    }

    public static InstrumentationInfo instrumentationInfo(PackageParser.Instrumentation instrumentation) {
        return safe("instrumentation.info",
                () -> instrumentation == null ? null
                        : BRPackageParserInstrumentation.get(instrumentation).info());
    }

    public static PermissionInfo permissionInfo(PackageParser.Permission permission) {
        return safe("permission.info",
                () -> permission == null ? null : BRPackageParserPermission.get(permission).info());
    }

    public static PermissionGroupInfo permissionGroupInfo(PackageParser.PermissionGroup group) {
        return safe("permissionGroup.info",
                () -> group == null ? null : BRPackageParserPermissionGroup.get(group).info());
    }

    public static boolean intentHasDefault(PackageParser.IntentInfo intent) {
        return boolOrDefault(safe("hasDefault",
                () -> intent == null ? null : BRPackageParserIntentInfo.get(intent).hasDefault()), false);
    }

    public static int intentLabelRes(PackageParser.IntentInfo intent) {
        return intOrDefault(safe("labelRes",
                () -> intent == null ? null : BRPackageParserIntentInfo.get(intent).labelRes()), 0);
    }

    public static CharSequence intentNonLocalizedLabel(PackageParser.IntentInfo intent) {
        return safe("nonLocalizedLabel",
                () -> intent == null ? null : BRPackageParserIntentInfo.get(intent).nonLocalizedLabel());
    }

    public static int intentIcon(PackageParser.IntentInfo intent) {
        return intOrDefault(safe("icon",
                () -> intent == null ? null : BRPackageParserIntentInfo.get(intent).icon()), 0);
    }

    public static int intentLogo(PackageParser.IntentInfo intent) {
        return intOrDefault(safe("logo",
                () -> intent == null ? null : BRPackageParserIntentInfo.get(intent).logo()), 0);
    }

    public static int intentBanner(PackageParser.IntentInfo intent) {
        return intOrDefault(safe("banner",
                () -> intent == null ? null : BRPackageParserIntentInfo.get(intent).banner()), 0);
    }

    // ---- internals ----

    private static <T> T safe(String member, Supplier<T> read) {
        try {
            return read.get();
        } catch (Throwable t) {
            // BR proxies already swallow reflection failures; this
            // covers proxy-creation failure (null proxy) and any
            // linkage error surfacing through the proxy.
            warnOnce(member, "reflection access failed: " + t);
            return null;
        }
    }

    private static void warnOnce(String member, String message) {
        if (WARNED.add(member)) {
            Slog.w(TAG, member + ": " + message);
        }
    }
}
