package com.mylauncher;

import java.net.URL;
import java.security.MessageDigest;

/** Shared rules for discovery, download redirects and the final installer handoff. */
public final class ReleaseChecks {
    private ReleaseChecks() {}

    public static URL https(URL url) {
        if (!"https".equals(url.getProtocol()) || url.getHost().trim().isEmpty() || url.getUserInfo() != null) {
            throw new IllegalArgumentException("An HTTPS URL without credentials is required");
        }
        return url;
    }

    public static void check(String installedId, String packageId, long installedVersion,
            long feedVersion, long archiveVersion, int deviceSdk, int minimumSdk,
            byte[] installedSigner, byte[] archiveSigner, String expectedHash, String actualHash) {
        if (!installedId.equals(packageId) || feedVersion != archiveVersion ||
                archiveVersion <= installedVersion || minimumSdk > deviceSdk ||
                installedSigner.length == 0 || !MessageDigest.isEqual(installedSigner, archiveSigner) ||
                !expectedHash.matches("[0-9a-f]{64}") || !expectedHash.equals(actualHash)) {
            throw new IllegalArgumentException("Release identity or integrity check failed");
        }
    }
}
