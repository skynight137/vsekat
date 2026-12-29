package top.niunaijun.blackbox.fake.service.context.providers;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class HostDocumentsProviderPolicyTest {

    @Test
    public void safDocumentAuthoritiesPassThroughToHost() {
        // The exact authority from the Sky import failure in a space.
        assertTrue(HostDocumentsProviderPolicy
                .isHostDocumentsAuthority("com.android.providers.downloads.documents"));
        assertTrue(HostDocumentsProviderPolicy.isHostDocumentsAuthority("downloads"));
        assertTrue(HostDocumentsProviderPolicy
                .isHostDocumentsAuthority("com.android.externalstorage.documents"));
        assertTrue(HostDocumentsProviderPolicy
                .isHostDocumentsAuthority("com.android.providers.media.documents"));
        assertTrue(HostDocumentsProviderPolicy
                .isHostDocumentsAuthority("com.android.mtp.documents"));
    }

    @Test
    public void virtualAndOtherAuthoritiesStayVirtual() {
        assertFalse(HostDocumentsProviderPolicy.isHostDocumentsAuthority(null));
        assertFalse(HostDocumentsProviderPolicy.isHostDocumentsAuthority(""));
        assertFalse(HostDocumentsProviderPolicy.isHostDocumentsAuthority("media"));
        assertFalse(HostDocumentsProviderPolicy.isHostDocumentsAuthority("settings"));
        assertFalse(HostDocumentsProviderPolicy
                .isHostDocumentsAuthority("com.example.guest.provider"));
        assertFalse(HostDocumentsProviderPolicy
                .isHostDocumentsAuthority("com.android.providers.contacts"));
    }
}
