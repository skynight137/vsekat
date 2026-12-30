package top.niunaijun.blackbox.core.system.pm;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.Test;

public class SplitComponentMergerTest {

    @Test
    public void mergeAddsSplitOnlyComponents() {
        // Chrome shape: base has no launcher alias, split declares it.
        List<String> base = new ArrayList<>(Arrays.asList("ChromeFileProvider"));
        List<String> split = Arrays.asList(
                "com.google.android.apps.chrome.Main",
                "org.chromium.chrome.browser.ChromeTabbedActivity");
        int added = SplitComponentMerger.merge(base, split, name -> name);
        assertEquals(2, added);
        assertEquals(3, base.size());
        assertEquals("com.google.android.apps.chrome.Main", base.get(1));
    }

    @Test
    public void mergeDedupsByNameAndIsIdempotent() {
        List<String> base = new ArrayList<>(Arrays.asList("A", "B"));
        List<String> split = Arrays.asList("B", "C", "C");
        assertEquals(1, SplitComponentMerger.merge(base, split, name -> name));
        assertEquals(Arrays.asList("A", "B", "C"), base);
        // Merging the same split again (APKS dir parse already merged) adds nothing.
        assertEquals(0, SplitComponentMerger.merge(base, split, name -> name));
    }

    @Test
    public void mergeHandlesNullAndEmpty() {
        List<String> base = new ArrayList<>();
        assertEquals(0, SplitComponentMerger.merge(base, null, name -> name));
        assertEquals(0, SplitComponentMerger.merge(base, new ArrayList<>(), name -> name));
        assertEquals(0, SplitComponentMerger.merge(null, Arrays.asList("A"), name -> name));
    }

    @Test
    public void mergeSkipsNullItemsFromDeniedReflection() {
        List<String> base = new ArrayList<>(Arrays.asList("A", null));
        List<String> split = Arrays.asList(null, "B", "A");
        int added = SplitComponentMerger.merge(base, split, name -> name);
        assertEquals(1, added);
        assertEquals(Arrays.asList("A", null, "B"), base);
    }

    @Test
    public void normalizeAliasTargetClassName() {
        assertEquals("com.chrome.dev.MainActivity",
                SplitComponentMerger.normalizeClassName("com.chrome.dev", ".MainActivity"));
        assertEquals("com.chrome.dev.MainActivity",
                SplitComponentMerger.normalizeClassName("com.chrome.dev", "MainActivity"));
        assertEquals("org.chromium.chrome.browser.ChromeTabbedActivity",
                SplitComponentMerger.normalizeClassName("com.chrome.dev",
                        "org.chromium.chrome.browser.ChromeTabbedActivity"));
        assertNull(SplitComponentMerger.normalizeClassName("com.chrome.dev", null));
        assertEquals("", SplitComponentMerger.normalizeClassName("com.chrome.dev", ""));
    }
}
