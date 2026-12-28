package com.universium.additum;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Decides which of a companion's own sounds are due: the now and then "ambient" one, the steps, and the one of the
 * animation that has just begun. One {@link #tick} is a game tick. No Minecraft classes, so it can be tested alone.
 */
final class PetVoice {
    private String clip;
    private float sinceAmbient;
    private float sinceClip;
    private float walked;

    /**
     * @param playing animation the pet shows, or null
     * @param step    blocks it moved this tick
     * @param resting true while it sits or lies; it then keeps quiet except for its animation
     * @return keys of the sounds to play now
     */
    List<String> tick(Map<String, Companion.Sound> sounds, String playing, float step, boolean resting) {
        List<String> due = new ArrayList<>(2);
        Companion.Sound ambient = sounds.get("ambient");
        sinceAmbient += 1.0f / GlbBaker.FPS;
        if (ambient != null && !resting && sinceAmbient >= (ambient.every > 0 ? ambient.every : 12)) {
            sinceAmbient = 0;
            due.add("ambient");
        }
        Companion.Sound walk = sounds.get("walk");
        // Steps follow the ground covered, not the clock.
        walked += step;
        if (walk != null && walked >= (walk.every > 0 ? walk.every : 0.9f)) {
            walked = 0;
            due.add("walk");
        }
        Companion.Sound own = playing == null || Companion.EVENTS.contains(playing) ? null : sounds.get(playing);
        sinceClip += 1.0f / GlbBaker.FPS;
        if (!Objects.equals(playing, clip)) {
            clip = playing;
            sinceClip = 0;
            if (own != null) due.add(playing);
        } else if (own != null && own.every > 0 && sinceClip >= own.every) {
            sinceClip = 0;
            due.add(playing);
        }
        return due;
    }
}
