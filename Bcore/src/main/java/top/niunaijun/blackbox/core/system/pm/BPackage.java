package top.niunaijun.blackbox.core.system.pm;

import android.content.ComponentName;
import android.content.IntentFilter;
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
import android.os.Parcel;
import android.os.Parcelable;

import java.util.ArrayList;

import top.niunaijun.blackbox.entity.pm.InstallOption;
import top.niunaijun.blackbox.utils.compat.BuildCompat;
import top.niunaijun.blackbox.utils.compat.PackageParserAccess;


public class BPackage implements Parcelable {
    public ArrayList<Activity> activities = new ArrayList<Activity>(0);
    public ArrayList<Activity> receivers = new ArrayList<Activity>(0);
    public ArrayList<Provider> providers = new ArrayList<Provider>(0);
    public ArrayList<Service> services = new ArrayList<Service>(0);
    public ArrayList<Instrumentation> instrumentation = new ArrayList<Instrumentation>(0);
    public ArrayList<Permission> permissions = new ArrayList<Permission>(0);
    public ArrayList<PermissionGroup> permissionGroups = new ArrayList<PermissionGroup>(0);
    public ArrayList<String> requestedPermissions = new ArrayList<String>();
    public Signature[] mSignatures;
    public SigningDetails mSigningDetails;
    public Bundle mAppMetaData;
    public BPackageSettings mExtras;
    public String packageName;
    public int mPreferredOrder;
    public String mSharedUserId;
    public ArrayList<String> usesLibraries;
    public ArrayList<String> usesOptionalLibraries;
    public int mVersionCode;
    public ApplicationInfo applicationInfo;
    public String mVersionName;
    public String baseCodePath;

    public int mSharedUserLabel;
    
    public ArrayList<ConfigurationInfo> configPreferences = null;
    
    public ArrayList<FeatureInfo> reqFeatures = null;

    public InstallOption installOption;

    public BPackage(PackageParser.Package aPackage) {
        // All PackageParser member reads go through PackageParserAccess:
        // direct stub field access is linking access and denied for
        // max-target-* members at targetSdk 30 (pastSigningCertificates
        // broke guest install live). Denied optional members degrade
        // to empty/null instead of failing the install.
        for (PackageParser.Activity activity : PackageParserAccess.activities(aPackage)) {
            if (activity == null) continue;
            Activity selfActivity = new Activity(activity);
            for (ActivityIntentInfo intent : selfActivity.intents) {
                intent.activity = selfActivity;
            }
            selfActivity.owner = this;
            this.activities.add(selfActivity);
        }

        for (PackageParser.Activity receiver : PackageParserAccess.receivers(aPackage)) {
            if (receiver == null) continue;
            Activity selfReceiver = new Activity(receiver);
            for (ActivityIntentInfo intent : selfReceiver.intents) {
                intent.activity = selfReceiver;
            }
            selfReceiver.owner = this;
            this.receivers.add(selfReceiver);
        }

        for (PackageParser.Provider provider : PackageParserAccess.providers(aPackage)) {
            if (provider == null) continue;
            Provider selfProvider = new Provider(provider);
            for (ProviderIntentInfo intent : selfProvider.intents) {
                intent.provider = selfProvider;
            }
            selfProvider.owner = this;
            this.providers.add(selfProvider);
        }

        for (PackageParser.Service service : PackageParserAccess.services(aPackage)) {
            if (service == null) continue;
            Service selfService = new Service(service);
            for (ServiceIntentInfo intent : selfService.intents) {
                intent.service = selfService;
            }
            selfService.owner = this;
            this.services.add(selfService);
        }

        for (PackageParser.Instrumentation instrumentation1
                : PackageParserAccess.instrumentation(aPackage)) {
            if (instrumentation1 == null) continue;
            Instrumentation selfInstrumentation = new Instrumentation(instrumentation1);
            selfInstrumentation.owner = this;
            this.instrumentation.add(selfInstrumentation);
        }

        for (PackageParser.Permission permission : PackageParserAccess.permissions(aPackage)) {
            if (permission == null) continue;
            Permission selfPermission = new Permission(permission);
            selfPermission.owner = this;
            this.permissions.add(selfPermission);
        }

        for (PackageParser.PermissionGroup permissionGroup
                : PackageParserAccess.permissionGroups(aPackage)) {
            if (permissionGroup == null) continue;
            PermissionGroup selfPermissionGroup = new PermissionGroup(permissionGroup);
            selfPermissionGroup.owner = this;
            this.permissionGroups.add(selfPermissionGroup);
        }

        this.requestedPermissions = PackageParserAccess.requestedPermissions(aPackage);
        if (BuildCompat.isPie()) {
            this.mSigningDetails = new SigningDetails(
                    PackageParserAccess.signingDetails(aPackage));
            this.mSignatures = this.mSigningDetails.signatures;
            if (this.mSignatures == null) {
                this.mSignatures = PackageParserAccess.packageSignatures(aPackage);
            }
        } else {
            this.mSignatures = PackageParserAccess.packageSignatures(aPackage);
        }
        this.mAppMetaData = PackageParserAccess.appMetaData(aPackage);

        this.packageName = PackageParserAccess.packageName(aPackage);
        this.mPreferredOrder = PackageParserAccess.preferredOrder(aPackage);
        this.mSharedUserId = PackageParserAccess.sharedUserId(aPackage);
        this.usesLibraries = PackageParserAccess.usesLibraries(aPackage);
        this.usesOptionalLibraries = PackageParserAccess.usesOptionalLibraries(aPackage);
        this.mVersionCode = PackageParserAccess.versionCode(aPackage);
        this.applicationInfo = PackageParserAccess.applicationInfo(aPackage);
        this.mVersionName = PackageParserAccess.versionName(aPackage);
        this.baseCodePath = PackageParserAccess.baseCodePath(aPackage);
        this.mSharedUserLabel = PackageParserAccess.sharedUserLabel(aPackage);
        this.configPreferences = PackageParserAccess.configPreferences(aPackage);
        this.reqFeatures = PackageParserAccess.reqFeatures(aPackage);
    }

    protected BPackage(Parcel in) {
        int N = in.readInt();
        this.activities = new ArrayList<>(N);
        while (N-- > 0) {
            Activity activity = new Activity(in);
            for (ActivityIntentInfo intent : activity.intents) {
                intent.activity = activity;
            }
            activity.owner = this;
            this.activities.add(activity);
        }

        N = in.readInt();
        this.receivers = new ArrayList<>(N);
        while (N-- > 0) {
            Activity activity = new Activity(in);
            for (ActivityIntentInfo intent : activity.intents) {
                intent.activity = activity;
            }
            activity.owner = this;
            this.receivers.add(activity);
        }

        N = in.readInt();
        this.providers = new ArrayList<>(N);
        while (N-- > 0) {
            Provider provider = new Provider(in);
            for (ProviderIntentInfo intent : provider.intents) {
                intent.provider = provider;
            }
            provider.owner = this;
            this.providers.add(provider);
        }

        N = in.readInt();
        this.services = new ArrayList<>(N);
        while (N-- > 0) {
            Service service = new Service(in);
            for (ServiceIntentInfo intent : service.intents) {
                intent.service = service;
            }
            service.owner = this;
            this.services.add(service);
        }

        N = in.readInt();
        this.instrumentation = new ArrayList<>(N);
        while (N-- > 0) {
            Instrumentation instrumentation = new Instrumentation(in);
            instrumentation.owner = this;
            this.instrumentation.add(instrumentation);
        }

        N = in.readInt();
        this.permissions = new ArrayList<>(N);
        while (N-- > 0) {
            Permission permission = new Permission(in);
            permission.owner = this;
            this.permissions.add(permission);
        }

        N = in.readInt();
        this.permissionGroups = new ArrayList<>(N);
        while (N-- > 0) {
            PermissionGroup permissionGroup = new PermissionGroup(in);
            permissionGroup.owner = this;
            this.permissionGroups.add(permissionGroup);
        }

        in.readStringList(this.requestedPermissions);
        if (BuildCompat.isPie()) {
            this.mSigningDetails = in.readParcelable(SigningDetails.class.getClassLoader());
        }
        this.mSignatures = in.createTypedArray(Signature.CREATOR);
        this.mAppMetaData = in.readBundle(Bundle.class.getClassLoader());

        this.packageName = in.readString();
        this.mPreferredOrder = in.readInt();
        this.mSharedUserId = in.readString();
        this.usesLibraries = in.createStringArrayList();
        this.usesOptionalLibraries = in.createStringArrayList();
        this.mVersionCode = in.readInt();
        this.applicationInfo = in.readParcelable(ApplicationInfo.class.getClassLoader());
        this.mVersionName = in.readString();
        this.baseCodePath = in.readString();
        if (this.baseCodePath == null || this.baseCodePath.isEmpty()) {
            // Heal settings persisted while baseCodePath reflection
            // was denied at targetSdk 30: sourceDir is the same path.
            this.baseCodePath = PackageParserAccess.chooseCodePath(null,
                    this.applicationInfo == null ? null : this.applicationInfo.sourceDir,
                    this.applicationInfo == null ? null
                            : this.applicationInfo.publicSourceDir);
        }
        this.mSharedUserLabel = in.readInt();
        this.configPreferences = in.createTypedArrayList(ConfigurationInfo.CREATOR);
        this.reqFeatures = in.createTypedArrayList(FeatureInfo.CREATOR);
        this.installOption = in.readParcelable(InstallOption.class.getClassLoader());
    }

    public final static class Activity extends Component<ActivityIntentInfo> {
        public ActivityInfo info;

        public Activity(PackageParser.Activity activity) {
            super(activity);
            this.info = PackageParserAccess.activityInfo(activity);
            { this.intents = new ArrayList<>();
                for (PackageParser.ActivityIntentInfo intent : PackageParserAccess.<PackageParser.ActivityIntentInfo>componentIntents(activity)) {
                    if (intent == null) continue;
                    this.intents.add(new ActivityIntentInfo(intent));
                }
            }
        }

        public Activity(Parcel parcel) {
            super(parcel);
            this.info = parcel.readParcelable(ActivityInfo.class.getClassLoader());
            int N = parcel.readInt();
            this.intents = new ArrayList<>(N);
            while (N-- > 0) {
                IntentInfo intentInfo = parcel.readParcelable(BPackage.class.getClassLoader());
                this.intents.add(new ActivityIntentInfo(intentInfo));
            }
        }
    }

    public static final class Service extends Component<ServiceIntentInfo> {
        public ServiceInfo info;

        public Service(PackageParser.Service service) {
            super(service);
            info = PackageParserAccess.serviceInfo(service);
            { intents = new ArrayList<>();
                for (PackageParser.ServiceIntentInfo intent : PackageParserAccess.<PackageParser.ServiceIntentInfo>componentIntents(service)) {
                    if (intent == null) continue;
                    intents.add(new ServiceIntentInfo(intent));
                }
            }
        }

        public Service(Parcel parcel) {
            super(parcel);
            info = parcel.readParcelable(ServiceInfo.class.getClassLoader());
            int N = parcel.readInt();
            intents = new ArrayList<>(N);
            while (N-- > 0) {
                IntentInfo intentInfo = parcel.readParcelable(BPackage.class.getClassLoader());
                intents.add(new ServiceIntentInfo(intentInfo));
            }
        }
    }

    public static final class Provider extends Component<ProviderIntentInfo> {
        public ProviderInfo info;

        public Provider(PackageParser.Provider provider) {
            super(provider);
            info = PackageParserAccess.providerInfo(provider);
            { intents = new ArrayList<>();
                for (PackageParser.ProviderIntentInfo intent : PackageParserAccess.<PackageParser.ProviderIntentInfo>componentIntents(provider)) {
                    if (intent == null) continue;
                    intents.add(new ProviderIntentInfo(intent));
                }
            }
        }

        public Provider(Parcel parcel) {
            super(parcel);
            info = parcel.readParcelable(ProviderInfo.class.getClassLoader());
            int N = parcel.readInt();
            intents = new ArrayList<>(N);
            while (N-- > 0) {
                IntentInfo intentInfo = parcel.readParcelable(BPackage.class.getClassLoader());
                intents.add(new ProviderIntentInfo(intentInfo));
            }
        }
    }

    public static final class Instrumentation extends Component<IntentInfo> {
        public InstrumentationInfo info;

        public Instrumentation(PackageParser.Instrumentation instrumentation) {
            super(instrumentation);
            info = PackageParserAccess.instrumentationInfo(instrumentation);
            { this.intents = new ArrayList<>();
                for (PackageParser.IntentInfo intent : PackageParserAccess.<PackageParser.IntentInfo>componentIntents(instrumentation)) {
                    if (intent == null) continue;
                    this.intents.add(new IntentInfo(intent));
                }
            }
        }

        public Instrumentation(Parcel parcel) {
            super(parcel);
            this.info = parcel.readParcelable(InstrumentationInfo.class.getClassLoader());
            int N = parcel.readInt();
            this.intents = new ArrayList<>(N);
            while (N-- > 0) {
                IntentInfo intentInfo = parcel.readParcelable(BPackage.class.getClassLoader());
                this.intents.add(intentInfo);
            }
        }
    }

    public static final class Permission extends Component<IntentInfo> {
        public PermissionInfo info;

        public Permission(PackageParser.Permission permission) {
            super(permission);
            this.info = PackageParserAccess.permissionInfo(permission);
            { this.intents = new ArrayList<>();
                for (PackageParser.IntentInfo intent : PackageParserAccess.<PackageParser.IntentInfo>componentIntents(permission)) {
                    if (intent == null) continue;
                    this.intents.add(new IntentInfo(intent));
                }
            }
        }

        public Permission(Parcel parcel) {
            super(parcel);
            this.info = parcel.readParcelable(Permission.class.getClassLoader());
            int N = parcel.readInt();
            this.intents = new ArrayList<>(N);
            while (N-- > 0) {
                IntentInfo intentInfo = parcel.readParcelable(BPackage.class.getClassLoader());
                this.intents.add(intentInfo);
            }
        }
    }

    public static final class PermissionGroup extends Component<IntentInfo> {
        public PermissionGroupInfo info;

        public PermissionGroup(PackageParser.PermissionGroup group) {
            super(group);
            this.info = PackageParserAccess.permissionGroupInfo(group);
            { this.intents = new ArrayList<>();
                for (PackageParser.IntentInfo intent : PackageParserAccess.<PackageParser.IntentInfo>componentIntents(group)) {
                    if (intent == null) continue;
                    this.intents.add(new IntentInfo(intent));
                }
            }
        }

        public PermissionGroup(Parcel parcel) {
            super(parcel);
            this.info = parcel.readParcelable(PermissionGroup.class.getClassLoader());
            int N = parcel.readInt();
            this.intents = new ArrayList<>(N);
            while (N-- > 0) {
                IntentInfo intentInfo = parcel.readParcelable(BPackage.class.getClassLoader());
                this.intents.add(intentInfo);
            }
        }
    }

    public static class ActivityIntentInfo extends IntentInfo {
        public Activity activity;

        public ActivityIntentInfo(PackageParser.IntentInfo intentInfo) {
            super(intentInfo);
        }

        public ActivityIntentInfo(IntentInfo intentInfo) {
            super(intentInfo);
        }
    }

    public static class ServiceIntentInfo extends IntentInfo {
        public Service service;

        public ServiceIntentInfo(PackageParser.IntentInfo intentInfo) {
            super(intentInfo);
        }

        public ServiceIntentInfo(IntentInfo intentInfo) {
            super(intentInfo);
        }
    }

    public static class ProviderIntentInfo extends IntentInfo {
        public Provider provider;

        public ProviderIntentInfo(PackageParser.IntentInfo intentInfo) {
            super(intentInfo);
        }

        public ProviderIntentInfo(IntentInfo intentInfo) {
            super(intentInfo);
        }
    }

    public static final class SigningDetails implements Parcelable {
        public Signature[] signatures;

        public static final PackageParser.SigningDetails UNKNOWN = null;

        @Override
        public int describeContents() {
            return 0;
        }

        @Override
        public void writeToParcel(Parcel dest, int flags) {
            dest.writeTypedArray(this.signatures, flags);
        }

        public SigningDetails(Object signingDetails) {
            // Reflection, not direct stub access: pastSigningCertificates
            // is max-target-o and linking-denied at targetSdk 30.
            this.signatures = PackageParserAccess.signaturesFromDetails(signingDetails);
        }

        protected SigningDetails(Parcel in) {
            this.signatures = in.createTypedArray(Signature.CREATOR);
        }

        public static final Creator<SigningDetails> CREATOR = new Creator<SigningDetails>() {
            @Override
            public SigningDetails createFromParcel(Parcel source) {
                return new SigningDetails(source);
            }

            @Override
            public SigningDetails[] newArray(int size) {
                return new SigningDetails[size];
            }
        };
    }

    public static class IntentInfo implements Parcelable {
        public IntentFilter intentFilter;
        public boolean hasDefault;
        public int labelRes;
        public String nonLocalizedLabel;
        public int icon;
        public int logo;
        public int banner;

        public IntentInfo(PackageParser.IntentInfo intentInfo) {
            this.intentFilter = intentInfo;
            this.hasDefault = PackageParserAccess.intentHasDefault(intentInfo);
            this.labelRes = PackageParserAccess.intentLabelRes(intentInfo);
            CharSequence label = PackageParserAccess.intentNonLocalizedLabel(intentInfo);
            this.nonLocalizedLabel = label == null ? null : label.toString();
            this.icon = PackageParserAccess.intentIcon(intentInfo);
            this.logo = PackageParserAccess.intentLogo(intentInfo);
            this.banner = PackageParserAccess.intentBanner(intentInfo);
        }

        public IntentInfo(IntentInfo intentInfo) {
            this.intentFilter = intentInfo.intentFilter;
            this.hasDefault = intentInfo.hasDefault;
            this.labelRes = intentInfo.labelRes;
            this.nonLocalizedLabel = intentInfo.nonLocalizedLabel == null ? null : intentInfo.nonLocalizedLabel.toString();
            this.icon = intentInfo.icon;
            this.logo = intentInfo.logo;
            this.banner = intentInfo.banner;
        }

        @Override
        public int describeContents() {
            return 0;
        }

        @Override
        public void writeToParcel(Parcel dest, int flags) {
            dest.writeParcelable(this.intentFilter, flags);
            dest.writeByte(this.hasDefault ? (byte) 1 : (byte) 0);
            dest.writeInt(this.labelRes);
            dest.writeString(this.nonLocalizedLabel);
            dest.writeInt(this.icon);
            dest.writeInt(this.logo);
            dest.writeInt(this.banner);
        }

        protected IntentInfo(Parcel in) {
            this.intentFilter = in.readParcelable(BPackage.class.getClassLoader());
            this.hasDefault = in.readByte() != 0;
            this.labelRes = in.readInt();
            this.nonLocalizedLabel = in.readString();
            this.icon = in.readInt();
            this.logo = in.readInt();
            this.banner = in.readInt();
        }

        public static final Creator<IntentInfo> CREATOR = new Creator<IntentInfo>() {
            @Override
            public IntentInfo createFromParcel(Parcel source) {
                return new IntentInfo(source);
            }

            @Override
            public IntentInfo[] newArray(int size) {
                return new IntentInfo[size];
            }
        };
    }

    public static class Component<II extends BPackage.IntentInfo> {
        public BPackage owner;
        public ArrayList<II> intents;
        public String className;
        public Bundle metaData;
        public ComponentName componentName;

        public Component(Parcel parcel) {
            this.className = parcel.readString();
            this.metaData = parcel.readBundle(Bundle.class.getClassLoader());
        }

        public Component(PackageParser.Component<?> component) {
            this.className = PackageParserAccess.componentClassName(component);
            this.metaData = PackageParserAccess.componentMetaData(component);
        }

        public ComponentName getComponentName() {
            if (componentName != null) {
                return componentName;
            }
            if (className != null) {
                componentName = new ComponentName(owner.packageName,
                        className);
            }
            return componentName;
        }
    }

    @Override
    public int describeContents() {
        return 0;
    }

    @Override
    public void writeToParcel(Parcel dest, int flags) {
        int size = this.activities.size();
        dest.writeInt(size);
        for (Activity activity : this.activities) {
            dest.writeString(activity.className);
            dest.writeBundle(activity.metaData);

            dest.writeParcelable(activity.info, flags);
            if (activity.intents != null) {
                int N = activity.intents.size();
                dest.writeInt(N);
                while (N-- > 0) {
                    dest.writeParcelable(activity.intents.get(N), flags);
                }
            } else {
                dest.writeInt(0);
            }
        }

        size = this.receivers.size();
        dest.writeInt(size);
        for (Activity receiver : this.receivers) {
            dest.writeString(receiver.className);
            dest.writeBundle(receiver.metaData);

            dest.writeParcelable(receiver.info, flags);
            if (receiver.intents != null) {
                int N = receiver.intents.size();
                dest.writeInt(N);
                while (N-- > 0) {
                    dest.writeParcelable(receiver.intents.get(N), flags);
                }
            } else {
                dest.writeInt(0);
            }
        }

        size = this.providers.size();
        dest.writeInt(size);
        for (Provider provider : this.providers) {
            dest.writeString(provider.className);
            dest.writeBundle(provider.metaData);

            dest.writeParcelable(provider.info, flags);
            if (provider.intents != null) {
                int N = provider.intents.size();
                dest.writeInt(N);
                while (N-- > 0) {
                    dest.writeParcelable(provider.intents.get(N), flags);
                }
            } else {
                dest.writeInt(0);
            }
        }

        size = this.services.size();
        dest.writeInt(size);
        for (Service service : this.services) {
            dest.writeString(service.className);
            dest.writeBundle(service.metaData);

            dest.writeParcelable(service.info, flags);
            if (service.intents != null) {
                int N = service.intents.size();
                dest.writeInt(N);
                while (N-- > 0) {
                    dest.writeParcelable(service.intents.get(N), flags);
                }
            } else {
                dest.writeInt(0);
            }
        }

        size = this.instrumentation.size();
        dest.writeInt(size);
        for (Instrumentation instrumentation : this.instrumentation) {
            dest.writeString(instrumentation.className);
            dest.writeBundle(instrumentation.metaData);

            dest.writeParcelable(instrumentation.info, flags);
            if (instrumentation.intents != null) {
                int N = instrumentation.intents.size();
                dest.writeInt(N);
                while (N-- > 0) {
                    dest.writeParcelable(instrumentation.intents.get(N), flags);
                }
            } else {
                dest.writeInt(0);
            }
        }

        size = this.permissions.size();
        dest.writeInt(size);
        for (Permission permission : this.permissions) {
            dest.writeString(permission.className);
            dest.writeBundle(permission.metaData);

            dest.writeParcelable(permission.info, flags);
            if (permission.intents != null) {
                int N = permission.intents.size();
                dest.writeInt(N);
                while (N-- > 0) {
                    dest.writeParcelable(permission.intents.get(N), flags);
                }
            } else {
                dest.writeInt(0);
            }
        }

        size = this.permissionGroups.size();
        dest.writeInt(size);
        for (PermissionGroup permissionGroup : this.permissionGroups) {
            dest.writeString(permissionGroup.className);
            dest.writeBundle(permissionGroup.metaData);

            dest.writeParcelable(permissionGroup.info, flags);
            if (permissionGroup.intents != null) {
                int N = permissionGroup.intents.size();
                dest.writeInt(N);
                while (N-- > 0) {
                    dest.writeParcelable(permissionGroup.intents.get(N), flags);
                }
            } else {
                dest.writeInt(0);
            }
        }

        dest.writeStringList(this.requestedPermissions);
        if (BuildCompat.isPie()) {
            dest.writeParcelable(this.mSigningDetails, flags);
        }
        dest.writeTypedArray(this.mSignatures, flags);
        dest.writeBundle(this.mAppMetaData);

        dest.writeString(this.packageName);
        dest.writeInt(this.mPreferredOrder);
        dest.writeString(this.mSharedUserId);
        dest.writeStringList(this.usesLibraries);
        dest.writeStringList(this.usesOptionalLibraries);
        dest.writeInt(this.mVersionCode);
        dest.writeParcelable(this.applicationInfo, flags);
        dest.writeString(this.mVersionName);
        dest.writeString(this.baseCodePath);
        dest.writeInt(this.mSharedUserLabel);
        dest.writeTypedList(this.configPreferences);
        dest.writeTypedList(this.reqFeatures);
        dest.writeParcelable(this.installOption, flags);
    }

    public static final Parcelable.Creator<BPackage> CREATOR = new Parcelable.Creator<BPackage>() {
        @Override
        public BPackage createFromParcel(Parcel source) {
            return new BPackage(source);
        }

        @Override
        public BPackage[] newArray(int size) {
            return new BPackage[size];
        }
    };
}
