package dev.sjaramillo.nemi;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.Set;
import java.util.TreeSet;
import javax.xml.parsers.DocumentBuilderFactory;
import org.junit.Test;

/**
 * Guards the local-only promise. Nemi must never declare a network permission. Any new
 * permission has to be added to the allow-list below on purpose.
 */
public final class ManifestPrivacyTest {
    private static final Set<String> ALLOWED = Set.of(
            "android.permission.health.READ_STEPS",
            "android.permission.POST_NOTIFICATIONS",
            "android.permission.ACCESS_FINE_LOCATION",
            "android.permission.ACCESS_COARSE_LOCATION",
            "android.permission.FOREGROUND_SERVICE",
            "android.permission.FOREGROUND_SERVICE_LOCATION",
            "android.permission.RECEIVE_BOOT_COMPLETED");

    @Test public void givenSourceManifest_whenListingPermissions_thenNoNetworkPermissionIsDeclared() throws Exception {
        // Given
        var declared = declaredPermissions();

        // When
        var network = new TreeSet<String>();
        for (String name : declared) {
            if (name.endsWith("INTERNET") || name.contains("NETWORK") || name.contains("WIFI")
                    || name.contains("BLUETOOTH") || name.contains("NEARBY") || name.contains("NFC")) {
                network.add(name);
            }
        }

        // Then
        assertEquals("Network permissions found: " + network, 0, network.size());
    }

    @Test public void givenSourceManifest_whenListingPermissions_thenEveryOneIsOnTheAllowList() throws Exception {
        // Given
        var declared = declaredPermissions();

        // When
        var unexpected = new TreeSet<>(declared);
        unexpected.removeAll(ALLOWED);

        // Then
        assertTrue("Unexpected permissions: " + unexpected, unexpected.isEmpty());
    }

    private static Set<String> declaredPermissions() throws Exception {
        var file = new File("src/main/AndroidManifest.xml");
        var document = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file);
        var nodes = document.getElementsByTagName("uses-permission");
        var names = new TreeSet<String>();
        for (int index = 0; index < nodes.getLength(); index++) {
            names.add(((org.w3c.dom.Element) nodes.item(index)).getAttribute("android:name"));
        }
        return names;
    }
}
