package top.niunaijun.blackbox.utils.compat;

import android.content.pm.PackageParser;
import android.content.pm.PackageParser.Package;
import android.os.Build;
import android.util.DisplayMetrics;

import java.io.File;

import black.android.content.pm.BRPackageParser;
import black.android.content.pm.BRPackageParserLollipop;
import black.android.content.pm.BRPackageParserLollipop22;
import black.android.content.pm.BRPackageParserMarshmallow;
import black.android.content.pm.BRPackageParserNougat;
import black.android.content.pm.BRPackageParserPie;
import top.niunaijun.blackbox.utils.Slog;

import static android.os.Build.VERSION_CODES.LOLLIPOP;
import static android.os.Build.VERSION_CODES.LOLLIPOP_MR1;
import static android.os.Build.VERSION_CODES.M;
import static android.os.Build.VERSION_CODES.N;

public class PackageParserCompat {

    public static final int[] GIDS = new int[]{};
    private static final int API_LEVEL = Build.VERSION.SDK_INT;
    private static final int myUserId = 0;


    public static PackageParser createParser(File packageFile) {
        PackageParser parser = createParserInternal();
        if (parser == null) {
            Slog.e("PackageParserCompat",
                    "PackageParser construction returned null (hidden-API reflection denied)");
        }
        return parser;
    }

    private static PackageParser createParserInternal() {
        if (API_LEVEL >= M) {
            return BRPackageParserMarshmallow.get()._new();
        } else if (API_LEVEL >= LOLLIPOP_MR1) {
            return BRPackageParserLollipop22.get()._new();
        } else if (API_LEVEL >= LOLLIPOP) {
            return BRPackageParserLollipop.get()._new();
        }
        return null;
    }

    public static Package parsePackage(PackageParser parser, File packageFile, int flags) throws Throwable {
        if (parser == null) {
            throw new IllegalStateException(
                    "PackageParser construction was denied (hidden-API reflection)");
        }
        if (API_LEVEL >= M) {
            return BRPackageParserMarshmallow.getWithException(parser).parsePackage(packageFile, flags);
        } else if (API_LEVEL >= LOLLIPOP_MR1) {
            return BRPackageParserLollipop22.getWithException(parser).parsePackage(packageFile, flags);
        } else if (API_LEVEL >= LOLLIPOP) {
            return BRPackageParserLollipop.getWithException(parser).parsePackage(packageFile, flags);
        } else {
            return BRPackageParser.getWithException(parser).parsePackage(packageFile, null,
                    new DisplayMetrics(), flags);
        }
    }

    /**
     * Certificate collection is best-effort with a fallback chain:
     * a denied hidden method must not fail the whole install when
     * signatures can still be read from the parsed package or the
     * public archive-info API (Settings.fillSignaturesFromArchive).
     * Parse itself stays strict; only this step degrades, logged.
     */
    public static void collectCertificates(PackageParser parser, Package p, int flags) {
        if (p == null) {
            return;
        }
        try {
            if (BuildCompat.isPie()) {
                BRPackageParserPie.getWithException().collectCertificates(p, true);
            } else if (API_LEVEL >= N) {
                BRPackageParserNougat.getWithException().collectCertificates(p, flags);
            } else if (API_LEVEL >= M) {
                BRPackageParserMarshmallow.getWithException(parser).collectCertificates(p, flags);
            } else if (API_LEVEL >= LOLLIPOP_MR1) {
                BRPackageParserLollipop22.getWithException(parser).collectCertificates(p, flags);
            } else if (API_LEVEL >= LOLLIPOP) {
                BRPackageParserLollipop.getWithException(parser).collectCertificates(p, flags);
            } else {
                BRPackageParser.get(parser).collectCertificates(p, flags);
            }
            return;
        } catch (Throwable primary) {
            // Fall through to the alternate signature below.
            Slog.w("PackageParserCompat",
                    "collectCertificates primary route failed: " + primary);
        }
        try {
            // Alternate: int-flags route (pre-Pie shape
            // still present on many builds), then the Pie static one.
            if (parser != null) {
                BRPackageParserNougat.getWithException().collectCertificates(p, flags);
            } else {
                BRPackageParserPie.getWithException().collectCertificates(p, true);
            }
        } catch (Throwable fallback) {
            Slog.w("PackageParserCompat",
                    "collectCertificates fallback failed; signatures may come "
                            + "from archive info instead: " + fallback);
        }
    }
}
