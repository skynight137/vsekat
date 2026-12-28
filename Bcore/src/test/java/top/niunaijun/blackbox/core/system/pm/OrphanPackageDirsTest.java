package top.niunaijun.blackbox.core.system.pm;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.file.Files;
import java.util.Collections;
import java.util.HashSet;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public class OrphanPackageDirsTest {
    @Rule public TemporaryFolder tmp = new TemporaryFolder();

    @Test
    public void sweepRemovesOnlyUnregisteredForThatSpace() throws Exception {
        File root = tmp.newFolder("user0");
        File keep = new File(root, "com.example.keep");
        File orphan = new File(orphanPath(root), "cache");
        assertTrue(keep.mkdirs());
        assertTrue(orphan.mkdirs());
        Files.write(new File(orphan, "big.bin").toPath(), new byte[16]);

        int removed = OrphanPackageDirs.sweep(
                root, new HashSet<>(Collections.singletonList("com.example.keep")), false);

        assertEquals(1, removed);
        assertTrue(keep.isDirectory());
        assertFalse(orphanPath(root).exists());
    }

    @Test
    public void sweepKeepsDirWithPackageConfWhenRequired() throws Exception {
        File root = tmp.newFolder("app");
        File dir = new File(root, "com.example.recoverable");
        assertTrue(dir.mkdirs());
        Files.write(new File(dir, "package.conf").toPath(), new byte[1]);

        int removed = OrphanPackageDirs.sweep(
                root, Collections.emptySet(), true);

        assertEquals(0, removed);
        assertTrue(dir.isDirectory());
    }

    private File orphanPath(File root) {
        return new File(root, "com.example.gone");
    }
}
