package com.universium.astrafabrica.core;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * What to do with a movement after the server did not stop cleanly. A movement changes its blocks at once, but their
 * chunks are written one at a time, so a crash can leave some chunks as before it and others as after it. A chunk is
 * written whole, so it is judged whole.
 */
public final class Torn {
    /** What a place holds: what it held before the movement, what it held after it, or something else. */
    public enum Found {
        BEFORE, AFTER, OTHER,
        /** Held for a block that was on its way when the chunk was written. */
        UNFINISHED
    }

    /** One place that the movement changed, and the chunk it is in. */
    public record Place(long chunk, Found found) {
    }

    /**
     * {@code moved} says whether the movement holds, and {@code change} has the indices of the places to bring to what
     * they hold after it.
     */
    public record Plan(boolean moved, List<Integer> change) {
    }

    private Torn() {
    }

    /**
     * A movement of which nothing reached the disk is taken back. One of which something did is finished, in the chunks
     * that show nothing of it. A chunk that shows some of it was written after it, so what else differs there a player
     * did; and a place with something else in it is never written over.
     */
    public static Plan plan(List<Place> places) {
        Set<Long> written = new HashSet<>();
        // A held place says the movement began, not that its chunk holds any of the result.
        places.stream().filter(place -> place.found() == Found.AFTER).forEach(place -> written.add(place.chunk()));
        boolean moved = !written.isEmpty() || places.stream().anyMatch(place -> place.found() == Found.UNFINISHED);
        List<Integer> change = new ArrayList<>();
        for (int i = 0; i < places.size(); i++) {
            Place place = places.get(i);
            if (place.found() == Found.UNFINISHED
                    || place.found() == Found.BEFORE && moved && !written.contains(place.chunk())) {
                change.add(i);
            }
        }
        return new Plan(moved, change);
    }
}
