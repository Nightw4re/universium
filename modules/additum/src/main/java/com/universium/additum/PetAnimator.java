package com.universium.additum;

import java.util.Map;

/**
 * Picks the frame a following pet shows. It walks in step with the distance covered; standing, it blinks, now and
 * then does something, and after a while settles down stage by stage. It gets up again before it walks on.
 * One {@link #tick} is a game tick. No Minecraft classes, so it can be tested alone.
 */
final class PetAnimator {
    private static final float TICK = 1.0f / GlbBaker.FPS;
    /** Getting up is this much faster than settling down. */
    private static final float RISE = 3;
    /** Pause between two runs of the idle animation. */
    private static final float PAUSE = 2;
    /** The rest stages an entity look has instead of animations: still poses, one frame each. */
    static final Map<String, int[]> POSES = Map.of("sit", new int[] {1, 1}, "sleep", new int[] {2, 1});

    private final Companion.Animations settings;
    private final Map<String, int[]> clips;
    private String clip;
    private boolean resting;
    private float time;
    private float still;
    private float sinceExtra;
    private float waited;

    PetAnimator(Companion.Animations settings, Map<String, int[]> clips) {
        this.settings = settings;
        this.clips = clips;
    }

    /** The animation it shows, or null. */
    String clip() {
        return clip;
    }

    /** True while it is sitting or lying and therefore cannot move. */
    boolean down() {
        return resting && time > 0;
    }

    /** The scene to draw; 0 is the standing pose. */
    int scene() {
        int[] frames = clip == null ? null : clips.get(clip);
        if (frames == null) return 0;
        return frames[0] + Math.max(0, Math.min(frames[1] - 1, Math.round(time * GlbBaker.FPS)));
    }

    /**
     * @param wantsToMove the player has moved away
     * @param step        blocks actually moved this tick, 0 while {@link #down}
     */
    void tick(boolean wantsToMove, float step) {
        waited = 0;
        if (wantsToMove) {
            still = 0;
            if (down()) {
                rise();
                return;
            }
            resting = false;
            play(settings.walk, Math.min(step / settings.walk_speed, TICK * settings.walk_max));
            return;
        }
        still += TICK;
        sinceExtra += TICK;
        int stage = -1;
        for (int i = 0; i < settings.rest.size(); i++) {
            if (still >= settings.rest.get(i).after) stage = i;
        }
        if (stage >= 0) {
            settle(stage);
            return;
        }
        if (down()) {
            rise();
            return;
        }
        resting = false;
        if (settings.extra != null && settings.extra.equals(clip) && time < duration(clip)) {
            time += TICK;
        } else if (settings.extra != null && sinceExtra >= settings.extra_every) {
            sinceExtra = 0;
            clip = settings.extra;
            time = 0;
        } else {
            play(settings.idle, TICK);
            if (clip != null && time >= duration(clip) + PAUSE - TICK) time = 0;
        }
    }

    /** The rest stage it is in, or -1. */
    int stage() {
        for (int i = 0; resting && i < settings.rest.size(); i++) {
            if (settings.rest.get(i).animation.equals(clip)) return i;
        }
        return -1;
    }

    /**
     * One tick of having been told to wait: it takes the first rest stage at once and, with {@code pose} -1, goes
     * on to the later ones as time passes.
     */
    void waitTick(int pose) {
        if (settings.rest.isEmpty()) {
            tick(false, 0);
            return;
        }
        waited += TICK;
        still = 0;
        int stage = 0;
        for (int i = 1; i < settings.rest.size(); i++) {
            if (waited >= settings.rest.get(i).after - settings.rest.get(0).after) stage = i;
        }
        settle(pose >= 0 && pose < settings.rest.size() ? pose : stage);
    }

    private void settle(int stage) {
        Companion.Rest wanted = settings.rest.get(stage);
        if (resting && wanted.animation.equals(clip)) {
            time = Math.min(duration(clip), time + TICK);
            return;
        }
        // Skipping ahead in the animation only works from the pose the stage before it ends in.
        boolean continues = resting && stage > 0 && settings.rest.get(stage - 1).animation.equals(clip)
                && time >= duration(clip);
        float from = continues ? wanted.from : 0;
        if (from == 0 && down()) {
            // The next stage starts standing, so get up first.
            rise();
            return;
        }
        clip = wanted.animation;
        resting = true;
        time = from;
    }

    private void rise() {
        time -= TICK * RISE;
        if (time <= 0) {
            time = 0;
            clip = null;
            resting = false;
        }
    }

    /** Continues a looping clip. The idle clip gets a pause after each run, during which its last frame stays. */
    private void play(String name, float advance) {
        if (name == null) {
            clip = null;
            time = 0;
            return;
        }
        if (!name.equals(clip)) {
            clip = name;
            time = 0;
        }
        float length = duration(name) + (name.equals(settings.idle) ? PAUSE : TICK);
        time = (time + advance) % length;
    }

    private float duration(String name) {
        int[] frames = clips.get(name);
        return frames == null ? 0 : (frames[1] - 1) * TICK;
    }
}
