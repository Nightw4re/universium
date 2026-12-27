package com.universium.astrafabrica.core;

import static com.universium.astrafabrica.core.Torn.Found.AFTER;
import static com.universium.astrafabrica.core.Torn.Found.BEFORE;
import static com.universium.astrafabrica.core.Torn.Found.OTHER;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import org.junit.jupiter.api.Test;

class TornTest {
    private static Torn.Place in(long chunk, Torn.Found found) {
        return new Torn.Place(chunk, found);
    }

    @Test
    void aMovementThatNeverReachedTheDiskIsTakenBack() {
        assertEquals(new Torn.Plan(false, List.of()), Torn.plan(List.of(in(0, BEFORE), in(1, BEFORE), in(1, OTHER))));
    }

    @Test
    void oneThatReachedItInPartIsFinishedInTheChunksLeftBehind() {
        assertEquals(new Torn.Plan(true, List.of(1, 2)),
                Torn.plan(List.of(in(0, AFTER), in(1, BEFORE), in(1, BEFORE))));
    }

    @Test
    void whatAPlayerDidInAWrittenChunkStays() {
        // Broken after the movement, the place looks as it did before it.
        assertEquals(new Torn.Plan(true, List.of()), Torn.plan(List.of(in(0, AFTER), in(0, BEFORE))));
    }

    @Test
    void placesStillHeldForAMovementAreFinished() {
        assertEquals(new Torn.Plan(true, List.of(0, 1)),
                Torn.plan(List.of(in(0, Torn.Found.UNFINISHED), in(1, BEFORE))));
    }

    @Test
    void aPlaceBesideAHeldOneIsStillMoved() {
        assertEquals(new Torn.Plan(true, List.of(0, 1)),
                Torn.plan(List.of(in(0, Torn.Found.UNFINISHED), in(0, BEFORE))));
    }

    @Test
    void whatAPlayerPutThereIsNotWrittenOver() {
        assertEquals(new Torn.Plan(true, List.of()), Torn.plan(List.of(in(0, AFTER), in(1, OTHER))));
    }
}
