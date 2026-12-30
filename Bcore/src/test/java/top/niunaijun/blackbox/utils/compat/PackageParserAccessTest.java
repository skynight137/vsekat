package top.niunaijun.blackbox.utils.compat;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.Test;

/**
 * Fallback logic for denied hidden PackageParser members at
 * targetSdk 30: a null reflection result must degrade, never crash
 * guest install (pastSigningCertificates NoSuchFieldError).
 */
public class PackageParserAccessTest {

    @Test
    public void listOrEmptyHandlesNull() {
        assertTrue(PackageParserAccess.listOrEmpty(null).isEmpty());
        List<String> list = Arrays.asList("a");
        assertSame(list, PackageParserAccess.listOrEmpty(list));
    }

    @Test
    public void intAndBoolOrDefaultHandleNullUnboxing() {
        assertEquals(0, PackageParserAccess.intOrDefault(null, 0));
        assertEquals(7, PackageParserAccess.intOrDefault(7, 0));
        assertFalse(PackageParserAccess.boolOrDefault(null, false));
        assertTrue(PackageParserAccess.boolOrDefault(Boolean.TRUE, false));
    }

    @Test
    public void chooseFirstNonEmptyPrefersPastCertificates() {
        String[] past = {"old", "current"};
        String[] current = {"current"};
        assertArrayEquals(past, PackageParserAccess.chooseFirstNonEmpty(past, current));
        assertArrayEquals(current,
                PackageParserAccess.chooseFirstNonEmpty(null, current));
        assertArrayEquals(current,
                PackageParserAccess.chooseFirstNonEmpty(new String[0], current));
        assertNull(PackageParserAccess.chooseFirstNonEmpty(null, null));
    }

    @Test
    public void chooseCodePathFallsBackWhenReflectionDenied() {
        // baseCodePath is max-target-o: denied at targetSdk 30, the
        // public ApplicationInfo.sourceDir carries the same path.
        assertEquals("/data/app/base.apk", PackageParserAccess.chooseCodePath(
                "/data/app/base.apk", "/other/base.apk", "/public/base.apk"));
        assertEquals("/data/app/base.apk", PackageParserAccess.chooseCodePath(
                null, "/data/app/base.apk", "/public/base.apk"));
        assertEquals("/data/app/base.apk", PackageParserAccess.chooseCodePath(
                "", "/data/app/base.apk", null));
        assertEquals("/public/base.apk", PackageParserAccess.chooseCodePath(
                null, null, "/public/base.apk"));
        assertNull(PackageParserAccess.chooseCodePath(null, "", null));
    }

    @Test
    public void signaturesFromNullDetailsIsNullNotCrash() {
        assertNull(PackageParserAccess.signaturesFromDetails(null));
        assertFalse(PackageParserAccess.isUsable(null));
        assertNull(PackageParserAccess.packageName(null));
        assertEquals(0, PackageParserAccess.versionCode(null));
        assertTrue(PackageParserAccess.activities(null).isEmpty());
        assertTrue(PackageParserAccess.requestedPermissions(null).isEmpty());
        assertEquals(new ArrayList<>(), PackageParserAccess.componentIntents(null));
    }
}
