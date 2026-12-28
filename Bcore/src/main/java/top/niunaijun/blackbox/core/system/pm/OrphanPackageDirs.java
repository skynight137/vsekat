package top.niunaijun.blackbox.core.system.pm;

import java.io.File;
import java.nio.file.Files;
import java.util.Set;

/**
 * Safe orphan sweep for virtual-storage leftovers from old uninstalls.
 *
 * Only direct child directories of a known virtual root are considered,
 * symlinks are never followed or deleted, and a directory is removed
 * only when its package name is not in the caller-supplied registered
 * set for that space. Another space with the same app keeps its own
 * directories because the registered set is per-user.
 */
final class OrphanPackageDirs {

    private OrphanPackageDirs() {
    }

    static boolean isOrphan(String packageName, Set<String> registered) {
        return packageName != null && !packageName.isEmpty()
                && registered != null && !registered.contains(packageName);
    }

    /** Deletes orphan child dirs of root; returns how many were removed. */
    static int sweep(File root, Set<String> registered, boolean requireNoPackageConf) {
        if (root == null || registered == null || !root.isDirectory()
                || Files.isSymbolicLink(root.toPath())) {
            return 0;
        }
        File[] children = root.listFiles();
        if (children == null) {
            return 0;
        }
        int removed = 0;
        for (File child : children) {
            if (!child.isDirectory() || Files.isSymbolicLink(child.toPath())) {
                continue;
            }
            if (!isOrphan(child.getName(), registered)) {
                continue;
            }
            if (requireNoPackageConf && new File(child, "package.conf").isFile()) {
                // A loadable package record may still be recoverable by
                // install/uninstall journal recovery; never delete it here.
                continue;
            }
            if (deleteRecursively(child)) {
                removed++;
            }
        }
        return removed;
    }

    private static boolean deleteRecursively(File file) {
        if (Files.isSymbolicLink(file.toPath())) {
            return false;
        }
        File[] children = file.listFiles();
        if (children != null) {
            for (File child : children) {
                if (!deleteRecursively(child)) {
                    return false;
                }
            }
        }
        return file.delete() && !file.exists();
    }
}
