package com.moonglass.launcher.search;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class SearchRankingTest {
    private static int cmp(String query,
                           String lowerX, String labelX, int launchesX,
                           String lowerY, String labelY, int launchesY) {
        return SearchRanking.compare(query, lowerX, labelX, launchesX, lowerY, labelY, launchesY);
    }

    @Test public void matchesIsSubstringAndEmptyMatchesAll() {
        assertTrue(SearchRanking.matches("camera", ""));
        assertTrue(SearchRanking.matches("camera", "cam"));
        assertTrue(SearchRanking.matches("camera", "era"));
        assertFalse(SearchRanking.matches("camera", "xyz"));
    }

    @Test public void prefixMatchesComeBeforeSubstringMatches() {
        assertTrue(cmp("cam", "camera", "Camera", 0, "webcam", "Webcam", 99) < 0);
        assertTrue(cmp("cam", "webcam", "Webcam", 99, "camera", "Camera", 0) > 0);
    }

    @Test public void launchCountBreaksPrefixTies() {
        assertTrue(cmp("ca", "calendar", "Calendar", 9, "camera", "Camera", 5) < 0);
        assertTrue(cmp("ca", "camera", "Camera", 5, "calendar", "Calendar", 9) > 0);
    }

    @Test public void alphabeticalOrderBreaksFullTies() {
        assertTrue(cmp("m", "moon", "Moon", 0, "moonlight", "Moonlight", 0) < 0);
        assertTrue(cmp("", "beta", "Beta", 0, "alpha", "Alpha", 0) > 0);
    }

    @Test public void nonPrefixMatchesFallBackToLaunches() {
        assertTrue(cmp("oo", "moon", "Moon", 1, "moonlight", "Moonlight", 10) > 0);
        assertTrue(cmp("oo", "moonlight", "Moonlight", 10, "moon", "Moon", 1) < 0);
    }
}
