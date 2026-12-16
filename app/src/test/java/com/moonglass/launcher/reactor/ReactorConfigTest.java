package com.moonglass.launcher.reactor;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public final class ReactorConfigTest {
    private static final String PAGE = "file:///android_asset/reactor/index.html?fast&q=";

    @Test public void missingQualityFallsBackToLite() {
        assertEquals(PAGE + "lite", ReactorConfig.url(null));
        assertEquals(PAGE + "lite", ReactorConfig.url(""));
        assertEquals(PAGE + "lite", ReactorConfig.url("ultra"));
    }

    @Test public void knownQualitiesAreKept() {
        assertEquals(PAGE + "lite", ReactorConfig.url("lite"));
        assertEquals(PAGE + "balanced", ReactorConfig.url("balanced"));
        assertEquals(PAGE + "full", ReactorConfig.url("full"));
    }

    @Test public void nextCyclesLiteBalancedFull() {
        assertEquals("balanced", ReactorConfig.next("lite"));
        assertEquals("full", ReactorConfig.next("balanced"));
        assertEquals("lite", ReactorConfig.next("full"));
        assertEquals("balanced", ReactorConfig.next("unknown"));
    }

    @Test public void normalizeIsStrict() {
        assertEquals("lite", ReactorConfig.normalize("LITE"));
        assertEquals("balanced", ReactorConfig.normalize("balanced"));
        assertEquals("full", ReactorConfig.normalize("full"));
    }

    @Test public void wipeOnlyAddsAFlagWhenAsked() {
        assertEquals(PAGE + "lite", ReactorConfig.url("lite", false));
        assertEquals(PAGE + "lite&wipe=1", ReactorConfig.url("lite", true));
        assertEquals(PAGE + "balanced&wipe=1", ReactorConfig.url("balanced", true));
        assertEquals(PAGE + "lite&wipe=1", ReactorConfig.url("nonsense", true));
    }
}
