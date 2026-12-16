package com.moonglass.launcher.search;

/** Pure ranking rules shared by the drawer search and its unit tests. */
public final class SearchRanking {
    private SearchRanking() {}

    /** Labels are expected to be lower-case already; queries are lower-cased by the caller. */
    public static boolean matches(String lowerLabel, String lowerQuery) {
        return lowerQuery.isEmpty() || lowerLabel.contains(lowerQuery);
    }

    /**
     * Same order as the original drawer: prefix matches first, then most launches,
     * then case-insensitive label order.
     */
    public static int compare(String query,
                              String lowerX, String labelX, int launchesX,
                              String lowerY, String labelY, int launchesY) {
        boolean px = lowerX.startsWith(query);
        boolean py = lowerY.startsWith(query);
        if (px != py) return px ? -1 : 1;
        int byLaunches = Integer.compare(launchesY, launchesX);
        return byLaunches != 0 ? byLaunches : labelX.compareToIgnoreCase(labelY);
    }
}
