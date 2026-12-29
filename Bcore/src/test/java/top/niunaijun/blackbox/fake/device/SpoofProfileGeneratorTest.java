package top.niunaijun.blackbox.fake.device;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.security.SecureRandom;
import java.util.HashSet;
import java.util.Set;

public class SpoofProfileGeneratorTest {

    @Test
    public void presetsAreCoherent() {
        for (SpoofProfileGenerator.Preset p : SpoofProfileGenerator.PRESETS) {
            // fingerprint = brand/product/device:release/id/incremental:type/tags
            String[] parts = p.fingerprint.split("[:/]");
            assertEquals(p.brand, parts[0]);
            assertEquals(p.product, parts[1]);
            assertEquals(p.device, parts[2]);
            assertTrue(p.fingerprint.endsWith(":user/release-keys"));
            assertTrue(!p.model.contains("S26"));
        }
    }

    @Test
    public void generatedProfileMatchesOnePresetWholly() {
        SecureRandom random = new SecureRandom();
        for (int i = 0; i < 50; i++) {
            DeviceSpoofProfile profile = SpoofProfileGenerator.generate(random);
            boolean matches = false;
            for (SpoofProfileGenerator.Preset p : SpoofProfileGenerator.PRESETS) {
                if (p.manufacturer.equals(profile.manufacturer)
                        && p.brand.equals(profile.brand)
                        && p.model.equals(profile.model)
                        && p.device.equals(profile.device)
                        && p.product.equals(profile.product)
                        && p.fingerprint.equals(profile.fingerprint)) {
                    matches = true;
                }
            }
            assertTrue("profile must come from exactly one preset", matches);
            assertTrue(profile.androidId.matches("[0-9a-f]{16}"));
            assertTrue(profile.serial.matches("[0-9A-Z]{12}"));
        }
    }

    @Test
    public void androidIdsAreRandomAndFormatted() {
        SecureRandom random = new SecureRandom();
        Set<String> seen = new HashSet<>();
        for (int i = 0; i < 100; i++) {
            String id = SpoofProfileGenerator.randomAndroidId(random);
            assertTrue(id.matches("[0-9a-f]{16}"));
            seen.add(id);
        }
        assertEquals(100, seen.size());
        assertNotEquals(SpoofProfileGenerator.randomAndroidId(random),
                SpoofProfileGenerator.randomAndroidId(random));
    }

    @Test
    public void wifiMacIsLocallyAdministeredUnicastAndPerProfile() {
        SecureRandom random = new SecureRandom();
        String mac = SpoofProfileGenerator.randomWifiMac(random);
        assertTrue(mac, mac.matches("([0-9a-f]{2}:){5}[0-9a-f]{2}"));
        int first = Integer.parseInt(mac.substring(0, 2), 16);
        assertEquals(0x02, first & 0x03);
        assertNotEquals(mac, SpoofProfileGenerator.randomWifiMac(random));
        // Default is stable per space (derived from Android ID).
        assertEquals(SpoofProfileGenerator.wifiMacFromAndroidId("8d865a3a6d7aac86"),
                SpoofProfileGenerator.wifiMacFromAndroidId("8d865a3a6d7aac86"));
        assertNotEquals(SpoofProfileGenerator.wifiMacFromAndroidId("8d865a3a6d7aac86"),
                SpoofProfileGenerator.wifiMacFromAndroidId("1111111111111111"));
    }

    @Test
    public void bluetoothMacIsFormattedDistinctAndPerProfile() {
        SecureRandom random = new SecureRandom();
        DeviceSpoofProfile profile = SpoofProfileGenerator.generate(random);
        assertTrue(profile.bluetoothMac,
                profile.bluetoothMac.matches("([0-9a-f]{2}:){5}[0-9a-f]{2}"));
        assertNotEquals(profile.wifiMac, profile.bluetoothMac);
        assertNotEquals(profile.bluetoothMac,
                SpoofProfileGenerator.randomBluetoothMac(random));
        // Default stable per space and distinct from the WiFi MAC.
        assertEquals(SpoofProfileGenerator.bluetoothMacFromAndroidId("8d865a3a6d7aac86"),
                SpoofProfileGenerator.bluetoothMacFromAndroidId("8d865a3a6d7aac86"));
        assertNotEquals(SpoofProfileGenerator.bluetoothMacFromAndroidId("8d865a3a6d7aac86"),
                SpoofProfileGenerator.wifiMacFromAndroidId("8d865a3a6d7aac86"));
    }

    @Test
    public void manualFieldValidators() {
        assertTrue(SpoofProfileGenerator.isValidMac("02:11:22:33:44:55"));
        assertTrue(SpoofProfileGenerator.isValidMac("AA:BB:CC:DD:EE:FF"));
        assertFalse(SpoofProfileGenerator.isValidMac("01:00:5e:00:00:01")); // multicast
        assertFalse(SpoofProfileGenerator.isValidMac("00:00:00:00:00:00"));
        assertFalse(SpoofProfileGenerator.isValidMac("02:11:22:33:44"));
        assertFalse(SpoofProfileGenerator.isValidMac("not-a-mac"));
        assertEquals("aa:bb:cc:dd:ee:ff",
                SpoofProfileGenerator.normalizeMac(" AA:BB:CC:DD:EE:FF "));
        assertTrue(SpoofProfileGenerator.isValidSerial("1A2B3C4D5E6F"));
        assertFalse(SpoofProfileGenerator.isValidSerial("ab"));
        assertFalse(SpoofProfileGenerator.isValidSerial("has space123"));
        assertTrue(SpoofProfileGenerator.isValidFingerprint(
                "google/oriole/oriole:12/SP1A.210812.015/7679548:user/release-keys"));
        assertFalse(SpoofProfileGenerator.isValidFingerprint("google/oriole"));
        assertFalse(SpoofProfileGenerator.isValidFingerprint(""));
        assertTrue(SpoofProfileGenerator.isValidCodename("dm3qxxx"));
        assertTrue(SpoofProfileGenerator.isValidCodename("topaz_global"));
        assertFalse(SpoofProfileGenerator.isValidCodename("has space"));
        assertFalse(SpoofProfileGenerator.isValidCodename(""));
    }
}
