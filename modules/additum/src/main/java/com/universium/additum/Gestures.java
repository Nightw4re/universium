package com.universium.additum;

import java.util.List;

/**
 * When an entity look plays one of the entity's own animations: each every so often while the pet is not walking,
 * one at a time. One {@link #tick} is a game tick. No Minecraft classes, so it can be tested alone.
 */
final class Gestures {
    private float[] since = new float[0];
    private String playing;
    private float left;

    /** The animation to show now, or null. */
    String tick(List<Companion.Gesture> gestures, boolean walking) {
        if (since.length != gestures.size()) since = new float[gestures.size()];
        float tick = 1.0f / GlbBaker.FPS;
        for (int i = 0; i < since.length; i++) since[i] += tick;
        left -= tick;
        if (walking || left <= 0) playing = null;
        if (walking || playing != null) return playing;
        for (int i = 0; i < since.length; i++) {
            if (since[i] >= gestures.get(i).every) {
                since[i] = 0;
                left = gestures.get(i).lasts;
                return playing = gestures.get(i).animation;
            }
        }
        return null;
    }
}
