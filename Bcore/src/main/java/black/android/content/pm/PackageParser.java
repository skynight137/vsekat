package black.android.content.pm;

import android.content.ComponentName;
import android.content.pm.ActivityInfo;
import android.content.pm.ApplicationInfo;
import android.content.pm.ConfigurationInfo;
import android.content.pm.FeatureInfo;
import android.content.pm.InstrumentationInfo;
import android.content.pm.PermissionGroupInfo;
import android.content.pm.PermissionInfo;
import android.content.pm.ProviderInfo;
import android.content.pm.ServiceInfo;
import android.content.pm.Signature;
import android.os.Bundle;
import android.util.DisplayMetrics;

import java.io.File;
import java.util.List;

import top.niunaijun.blackreflection.annotation.BClassName;
import top.niunaijun.blackreflection.annotation.BConstructor;
import top.niunaijun.blackreflection.annotation.BField;
import top.niunaijun.blackreflection.annotation.BMethod;
import top.niunaijun.blackreflection.annotation.BStaticField;

@BClassName("android.content.pm.PackageParser")
public interface PackageParser {
    @BConstructor
    android.content.pm.PackageParser _new(String String0);
















    @BMethod
    void collectCertificates(android.content.pm.PackageParser.Package p, int flags);

    @BMethod
    android.content.pm.PackageParser.Package parsePackage(File File0, String String1, DisplayMetrics DisplayMetrics2, int int3);

    @BClassName("android.content.pm.PackageParser$SigningDetails")
    interface SigningDetails {
        @BConstructor
        android.content.pm.PackageParser.SigningDetails _new(Signature[] signatures, int signatureSchemeVersion);

        @BConstructor
        android.content.pm.PackageParser.SigningDetails _new(Signature[] signatures, int signatureSchemeVersion,
                                                             Signature[] pastSigningCertificates);

        @BStaticField
        android.content.pm.PackageParser.SigningDetails UNKNOWN();

        @BField
        Signature[] pastSigningCertificates();

        @BField
        Signature[] signatures();

        @BField
        Integer signatureSchemeVersion();

        @BMethod
        Boolean hasPastSigningCertificates();

        @BMethod
        Boolean hasSignatures();
    }

    @BClassName("android.content.pm.PackageParser$IntentInfo")
    interface IntentInfo {
        @BField
        Boolean hasDefault();

        @BField
        Integer labelRes();

        @BField
        CharSequence nonLocalizedLabel();

        @BField
        Integer icon();

        @BField
        Integer logo();

        @BField
        Integer banner();
    }

    @BClassName("android.content.pm.PackageParser$Instrumentation")
    interface Instrumentation {
        @BField
        InstrumentationInfo info();
    }

    @BClassName("android.content.pm.PackageParser$Component")
    interface Component {
        @BField
        String className();

        @BField
        ComponentName componentName();

        @BField
        List<android.content.IntentFilter> intents();

        @BField
        Bundle metaData();
    }

    @BClassName("android.content.pm.PackageParser$PermissionGroup")
    interface PermissionGroup {
        @BField
        PermissionGroupInfo info();
    }

    @BClassName("android.content.pm.PackageParser$Permission")
    interface Permission {
        @BField
        PermissionInfo info();
    }

    @BClassName("android.content.pm.PackageParser$Service")
    interface Service {
        @BField
        ServiceInfo info();
    }

    @BClassName("android.content.pm.PackageParser$Provider")
    interface Provider {
        @BField
        ProviderInfo info();
    }

    @BClassName("android.content.pm.PackageParser$Activity")
    interface Activity {
        @BField
        ActivityInfo info();
    }

    @BClassName("android.content.pm.PackageParser$Package")
    interface Package {
        @BField
        List activities();

        @BField
        Bundle mAppMetaData();

        @BField
        String mSharedUserId();

        @BField
        Signature[] mSignatures();

        @BField
        Object mSigningDetails();

        @BField
        Integer mVersionCode();

        @BField
        String packageName();

        @BField
        List permissionGroups();

        @BField
        List permissions();

        @BField
        List<String> protectedBroadcasts();

        @BField
        List providers();

        @BField
        List receivers();

        @BField
        List<String> requestedPermissions();

        @BField
        List services();

        @BField
        List instrumentation();

        @BField
        ApplicationInfo applicationInfo();

        @BField
        String baseCodePath();

        @BField
        List<ConfigurationInfo> configPreferences();

        @BField
        Integer mPreferredOrder();

        @BField
        Integer mSharedUserLabel();

        @BField
        String mVersionName();

        @BField
        List<FeatureInfo> reqFeatures();

        @BField
        List<String> usesLibraries();

        @BField
        List<String> usesOptionalLibraries();
    }
}
