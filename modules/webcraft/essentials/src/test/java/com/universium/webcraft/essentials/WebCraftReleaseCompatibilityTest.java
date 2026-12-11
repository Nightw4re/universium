package com.universium.webcraft.essentials;

import org.apache.maven.artifact.versioning.DefaultArtifactVersion;
import org.apache.maven.artifact.versioning.VersionRange;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class WebCraftReleaseCompatibilityTest {
    @Test
    void acceptsTheCompiledApiAndOtherCompatibleVersionsWithNeoForgeVersionOrdering() throws Exception {
        var supported = VersionRange.createFromVersionSpec(System.getProperty("universium.webcraftApiRange"));
        assertTrue(supported.containsVersion(version(System.getProperty("universium.webcraftApiVersion"))));
        assertTrue(supported.containsVersion(version("1.0.0-beta.2")));
        assertTrue(supported.containsVersion(version("1.0.0-rc.2")));
        assertTrue(supported.containsVersion(version("1.0.3")));
        assertFalse(supported.containsVersion(version("1.0.0-beta.1")));
        assertFalse(supported.containsVersion(version("1.1.0-alpha.0")));
        assertFalse(supported.containsVersion(version("1.1.0-beta.1")));
    }

    private static DefaultArtifactVersion version(String value) {
        return new DefaultArtifactVersion(value);
    }
}
