package top.niunaijun.blackbox.fake.device;

import android.content.Context;
import android.content.SharedPreferences;
import android.text.TextUtils;
import android.util.AtomicFile;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Locale;

import top.niunaijun.blackbox.BlackBoxCore;
import top.niunaijun.blackbox.app.BActivityThread;
import top.niunaijun.blackbox.core.NativeCore;
import top.niunaijun.blackbox.utils.Md5Utils;
import top.niunaijun.blackbox.utils.Slog;

public final class DeviceSpoofManager {
    private static final String TAG = "DeviceSpoofManager";
    private static final String PREFS_NAME = "DeviceSpoofProfiles";

    private static final String KEY_MANUFACTURER = "manufacturer_";
    private static final String KEY_MODEL = "model_";
    private static final String KEY_BRAND = "brand_";
    private static final String KEY_DEVICE = "device_";
    private static final String KEY_PRODUCT = "product_";
    private static final String KEY_FINGERPRINT = "fingerprint_";
    private static final String KEY_SERIAL = "serial_";
    private static final String KEY_ANDROID_ID = "android_id_";
    private static final String KEY_WIFI_MAC = "wifi_mac_";
    private static final String KEY_BLUETOOTH_MAC = "bluetooth_mac_";
    private static final String GENERATED_ANDROID_IDS_DIR = "device-spoof-android-ids";
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private DeviceSpoofManager() {
    }

    @SuppressWarnings("deprecation")
    private static SharedPreferences prefs() {
        return BlackBoxCore.getContext()
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE | Context.MODE_MULTI_PROCESS);
    }

    public static DeviceSpoofProfile getProfile(int userId) {
        DeviceSpoofProfile defaults = getDefaultProfile(userId);
        SharedPreferences prefs = prefs();
        return new DeviceSpoofProfile(
                valueOrDefault(prefs.getString(KEY_MANUFACTURER + userId, null), defaults.manufacturer),
                valueOrDefault(prefs.getString(KEY_BRAND + userId, null), defaults.brand),
                valueOrDefault(prefs.getString(KEY_MODEL + userId, null), defaults.model),
                valueOrDefault(prefs.getString(KEY_DEVICE + userId, null), defaults.device),
                valueOrDefault(prefs.getString(KEY_PRODUCT + userId, null), defaults.product),
                valueOrDefault(prefs.getString(KEY_FINGERPRINT + userId, null), defaults.fingerprint),
                valueOrDefault(prefs.getString(KEY_SERIAL + userId, null), defaults.serial),
                valueOrDefault(prefs.getString(KEY_ANDROID_ID + userId, null), defaults.androidId),
                valueOrDefault(prefs.getString(KEY_WIFI_MAC + userId, null), defaults.wifiMac),
                valueOrDefault(prefs.getString(KEY_BLUETOOTH_MAC + userId, null), defaults.bluetoothMac)
        );
    }

    public static DeviceSpoofProfile getDefaultProfile(int userId) {
        return new DeviceSpoofProfile(
                "Google",
                "google",
                "Pixel 6",
                "oriole",
                "oriole",
                "google/oriole/oriole:12/SP1A.210812.015/7679548:user/release-keys",
                "1A2B3C4D5E6F",
                getOrCreateGeneratedAndroidId(userId),
                SpoofProfileGenerator.wifiMacFromAndroidId(
                        getOrCreateGeneratedAndroidId(userId)),
                SpoofProfileGenerator.bluetoothMacFromAndroidId(
                        getOrCreateGeneratedAndroidId(userId))
        );
    }

    /** Generate a fresh coherent profile and persist it for this space. */
    public static DeviceSpoofProfile generateAndSave(int userId) {
        DeviceSpoofProfile profile = SpoofProfileGenerator.generate(SECURE_RANDOM);
        saveProfile(userId, profile);
        return profile;
    }

    public static void saveProfile(int userId, DeviceSpoofProfile profile) {
        prefs().edit()
                .putString(KEY_MANUFACTURER + userId, profile.manufacturer)
                .putString(KEY_BRAND + userId, profile.brand)
                .putString(KEY_MODEL + userId, profile.model)
                .putString(KEY_DEVICE + userId, profile.device)
                .putString(KEY_PRODUCT + userId, profile.product)
                .putString(KEY_FINGERPRINT + userId, profile.fingerprint)
                .putString(KEY_SERIAL + userId, profile.serial)
                .putString(KEY_ANDROID_ID + userId, profile.androidId)
                .putString(KEY_WIFI_MAC + userId, profile.wifiMac)
                .putString(KEY_BLUETOOTH_MAC + userId, profile.bluetoothMac)
                .commit();
    }

    /**
     * Advanced manual edit: every applied identity field is editable.
     * Caller validates formats first (isValid* below); values are
     * normalized here so a hand-typed profile is stored canonically.
     */
    public static void saveUserProfile(int userId, DeviceSpoofProfile profile) {
        saveProfile(userId, new DeviceSpoofProfile(
                normalizeManufacturer(profile.manufacturer),
                profile.brand.trim(), normalizeModel(profile.model),
                profile.device.trim(), profile.product.trim(),
                profile.fingerprint.trim(), profile.serial.trim(),
                normalizeAndroidId(profile.androidId, userId),
                SpoofProfileGenerator.normalizeMac(profile.wifiMac),
                SpoofProfileGenerator.normalizeMac(profile.bluetoothMac)));
    }

    public static boolean isValidMac(String value) {
        return SpoofProfileGenerator.isValidMac(value);
    }

    public static boolean isValidSerial(String value) {
        return SpoofProfileGenerator.isValidSerial(value);
    }

    public static boolean isValidFingerprint(String value) {
        return SpoofProfileGenerator.isValidFingerprint(value);
    }

    public static boolean isValidCodename(String value) {
        return SpoofProfileGenerator.isValidCodename(value);
    }

    public static void resetToDefaults(int userId) {
        prefs().edit()
                .remove(KEY_MANUFACTURER + userId)
                .remove(KEY_BRAND + userId)
                .remove(KEY_MODEL + userId)
                .remove(KEY_DEVICE + userId)
                .remove(KEY_PRODUCT + userId)
                .remove(KEY_FINGERPRINT + userId)
                .remove(KEY_SERIAL + userId)
                .remove(KEY_ANDROID_ID + userId)
                .remove(KEY_WIFI_MAC + userId)
                .remove(KEY_BLUETOOTH_MAC + userId)
                .commit();
    }

    public static void applyToCurrentProcess(int userId) {
        try {
            DeviceSpoofProfile profile = getProfile(userId);
            DeviceBuildSpoofer.apply(profile);
            NativeCore.setDeviceSpoof(
                    profile.manufacturer,
                    profile.brand,
                    profile.model,
                    profile.device,
                    profile.product,
                    profile.fingerprint,
                    profile.serial
            );
            Slog.d(TAG, "Applied device spoof for user " + userId + ": " + profile.manufacturer + " " + profile.model);
        } catch (Throwable e) {
            Slog.w(TAG, "Failed to apply device spoof for user " + userId + ": " + e.getMessage());
        }
    }

    public static String getAndroidIdForCurrentUser() {
        int userId;
        try {
            userId = BActivityThread.getUserId();
        } catch (Throwable e) {
            userId = 0;
        }
        return getProfile(userId).androidId;
    }

    public static boolean isValidAndroidId(String value) {
        return !TextUtils.isEmpty(value) && value.matches("(?i)[0-9a-f]{16}");
    }


    private static String normalizeManufacturer(String manufacturer) {
        if (TextUtils.isEmpty(manufacturer)) {
            return "Google";
        }
        String trimmed = manufacturer.trim();
        if (trimmed.length() == 1) {
            return trimmed.toUpperCase(Locale.US);
        }
        return trimmed.substring(0, 1).toUpperCase(Locale.US) + trimmed.substring(1);
    }


    private static String normalizeModel(String model) {
        if (TextUtils.isEmpty(model)) {
            return "Pixel 6";
        }
        return model.trim();
    }

    private static String normalizeAndroidId(String androidId, int userId) {
        if (!TextUtils.isEmpty(androidId)) {
            String normalized = androidId.trim().toLowerCase(Locale.US);
            if (isValidAndroidId(normalized)) {
                return normalized;
            }
        }
        return getOrCreateGeneratedAndroidId(userId);
    }

    private static synchronized String getOrCreateGeneratedAndroidId(int userId) {
        File directory = new File(BlackBoxCore.getContext().getFilesDir(), GENERATED_ANDROID_IDS_DIR);
        if (!directory.isDirectory() && !directory.mkdirs() && !directory.isDirectory()) {
            Slog.w(TAG, "Could not create Android ID storage directory; using stable fallback");
            return stableFallbackAndroidId(userId);
        }

        File idFile = new File(directory, "user-" + userId + ".id");
        File lockFile = new File(directory, "user-" + userId + ".lock");
        try (RandomAccessFile lockAccess = new RandomAccessFile(lockFile, "rw");
             FileChannel channel = lockAccess.getChannel();
             FileLock ignored = channel.lock()) {
            String storedId = readGeneratedAndroidId(idFile);
            if (isValidAndroidId(storedId)) {
                return storedId;
            }

            String generatedId = generateRandomAndroidId();
            AtomicFile atomicFile = new AtomicFile(idFile);
            FileOutputStream output = atomicFile.startWrite();
            try {
                output.write(generatedId.getBytes(StandardCharsets.US_ASCII));
                atomicFile.finishWrite(output);
            } catch (IOException e) {
                atomicFile.failWrite(output);
                throw e;
            }
            return generatedId;
        } catch (IOException e) {
            Slog.w(TAG, "Could not persist generated Android ID; using stable fallback", e);
            return stableFallbackAndroidId(userId);
        }
    }

    private static String readGeneratedAndroidId(File idFile) throws IOException {
        if (!idFile.isFile() || idFile.length() != 16) {
            return null;
        }
        byte[] bytes = new byte[16];
        try (RandomAccessFile input = new RandomAccessFile(idFile, "r")) {
            input.readFully(bytes);
            return new String(bytes, StandardCharsets.US_ASCII).toLowerCase(Locale.US);
        }
    }

    private static String generateRandomAndroidId() {
        byte[] bytes = new byte[8];
        SECURE_RANDOM.nextBytes(bytes);
        char[] hex = new char[bytes.length * 2];
        final char[] alphabet = "0123456789abcdef".toCharArray();
        for (int i = 0; i < bytes.length; i++) {
            int value = bytes[i] & 0xff;
            hex[i * 2] = alphabet[value >>> 4];
            hex[i * 2 + 1] = alphabet[value & 0x0f];
        }
        return new String(hex);
    }

    private static String stableFallbackAndroidId(int userId) {
        String hash = Md5Utils.md5("blackbox_android_id_fallback_" + BlackBoxCore.getHostPkg() + "_" + userId);
        return TextUtils.isEmpty(hash) ? "0f0f0f0f0f0f0f0f" : hash.substring(0, 16).toLowerCase(Locale.US);
    }


    private static String valueOrDefault(String value, String fallback) {
        return TextUtils.isEmpty(value) ? fallback : value;
    }

}
