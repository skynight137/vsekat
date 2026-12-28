package top.niunaijun.blackbox.fake.device;

import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * Randomized coherent spoofing profiles. Every preset is one real
 * device identity taken as a whole (manufacturer/brand/model/device/
 * product/fingerprint from the same device); the generator never
 * mixes fields across devices. Only the serial and Android ID are
 * freshly randomized per generate.
 */
public final class SpoofProfileGenerator {

    static final class Preset {
        final String manufacturer, brand, model, device, product, fingerprint;
        Preset(String manufacturer, String brand, String model, String device,
               String product, String fingerprint) {
            this.manufacturer = manufacturer; this.brand = brand; this.model = model;
            this.device = device; this.product = product; this.fingerprint = fingerprint;
        }
    }

    static final List<Preset> PRESETS = Collections.unmodifiableList(Arrays.asList(
            new Preset("Google", "google", "Pixel 6", "oriole", "oriole",
                    "google/oriole/oriole:12/SP1A.210812.015/7679548:user/release-keys"),
            new Preset("Google", "google", "Pixel 7", "panther", "panther",
                    "google/panther/panther:13/TQ3A.230805.001/10316531:user/release-keys"),
            new Preset("Google", "google", "Pixel 8", "shiba", "shiba",
                    "google/shiba/shiba:14/AP1A.240305.019.A1/11206848:user/release-keys"),
            new Preset("Samsung", "samsung", "SM-S918B", "dm3q", "dm3qxxx",
                    "samsung/dm3qxxx/dm3q:13/TP1A.220624.014/S918BXXU1AWBD:user/release-keys"),
            new Preset("Samsung", "samsung", "SM-A546B", "a54x", "a54xnsxx",
                    "samsung/a54xnsxx/a54x:13/TP1A.220624.014/A546BXXU5AWF7:user/release-keys"),
            new Preset("Xiaomi", "Redmi", "2201117TG", "topaz", "topaz_global",
                    "Redmi/topaz_global/topaz:13/TP1A.220624.014/V14.0.4.0.TMTMIXM:user/release-keys")
    ));

    private SpoofProfileGenerator() {
    }

    public static DeviceSpoofProfile generate(SecureRandom random) {
        Preset p = PRESETS.get(random.nextInt(PRESETS.size()));
        return new DeviceSpoofProfile(
                p.manufacturer, p.brand, p.model, p.device, p.product, p.fingerprint,
                randomSerial(random), randomAndroidId(random));
    }

    public static String randomAndroidId(SecureRandom random) {
        byte[] bytes = new byte[8];
        random.nextBytes(bytes);
        char[] hex = new char[16];
        final char[] alphabet = "0123456789abcdef".toCharArray();
        for (int i = 0; i < bytes.length; i++) {
            int v = bytes[i] & 0xff;
            hex[i * 2] = alphabet[v >>> 4];
            hex[i * 2 + 1] = alphabet[v & 0x0f];
        }
        return new String(hex);
    }

    public static String randomSerial(SecureRandom random) {
        final char[] alphabet = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZ".toCharArray();
        StringBuilder sb = new StringBuilder(12);
        for (int i = 0; i < 12; i++) sb.append(alphabet[random.nextInt(alphabet.length)]);
        return sb.toString();
    }
}
