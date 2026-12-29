package top.niunaijun.blackbox.fake.service.context.providers;

import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

/**
 * System document providers behind the Storage Access Framework picker.
 *
 * A guest that launches ACTION_OPEN_DOCUMENT / ACTION_CREATE_DOCUMENT gets
 * back a content URI owned by one of these host providers, with the URI
 * grant issued to the host package/uid (the picker runs on the host).
 * The virtual package manager knows nothing about these authorities, so
 * resolving them virtually returns null and ContentResolver fails with
 * "No content provider". They must pass through to the host provider,
 * with the host package as caller so the picker grant matches.
 */
public final class HostDocumentsProviderPolicy {
    private static final Set<String> AUTHORITIES = new HashSet<>();

    static {
        // DownloadsProvider documents (content://com.android.providers.downloads.documents/...)
        AUTHORITIES.add("com.android.providers.downloads.documents");
        // DownloadProvider itself (content://downloads/...)
        AUTHORITIES.add("downloads");
        // ExternalStorageProvider (content://com.android.externalstorage.documents/...)
        AUTHORITIES.add("com.android.externalstorage.documents");
        // MediaDocumentsProvider (content://com.android.providers.media.documents/...)
        AUTHORITIES.add("com.android.providers.media.documents");
        // MtpDocumentsProvider
        AUTHORITIES.add("com.android.mtp.documents");
    }

    private HostDocumentsProviderPolicy() {
    }

    public static boolean isHostDocumentsAuthority(String authority) {
        return authority != null && AUTHORITIES.contains(authority);
    }

    public static Set<String> authorities() {
        return Collections.unmodifiableSet(AUTHORITIES);
    }
}
