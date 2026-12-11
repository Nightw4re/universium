package com.universium.webcraft.exporter;

import com.google.gson.JsonObject;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Records actual cube submissions from the active player's renderer, before any GPU depth or alpha tests. */
public final class PlayerVisibilityProbe {
    private static final ThreadLocal<Sample> ACTIVE = new ThreadLocal<>();
    static final List<String> PARTS = List.of("head", "hat", "body", "jacket", "rightArm", "rightSleeve",
            "leftArm", "leftSleeve", "rightLeg", "rightPants", "leftLeg", "leftPants");

    public static void modelRendered(Object model) {
        var sample = ACTIVE.get();
        if (sample == null || sample.model != model) return;
        sample.entered = true;
        for (int i = 0; i < PARTS.size(); i++) {
            var part = sample.parts.get(i);
            if (!part.visible || part.skipDraw) sample.suppressed.add(PARTS.get(i));
        }
    }

    public static void cubeRendered(ModelPart.Cube cube, VertexConsumer target, int color) {
        var sample = ACTIVE.get();
        if (sample != null && target == DISCARD && (color >>> 24) != 0) sample.drawn.add(cube);
    }

    static JsonObject capture(Object model, List<ModelPart> parts, ModelPart root, Runnable render) {
        var saved = new ArrayList<PartState>();
        var seen = Collections.newSetFromMap(new IdentityHashMap<ModelPart, Boolean>());
        var roots = root == null ? parts : List.of(root);
        for (var part : roots) {
            part.getAllParts().forEach(child -> {
                if (seen.add(child)) saved.add(new PartState(child, child.storePose(), child.getInitialPose(),
                        child.xScale, child.yScale, child.zScale, child.visible, child.skipDraw));
            });
        }
        var cubes = new LinkedHashMap<String, List<ModelPart.Cube>>();
        for (int i = 0; i < PARTS.size(); i++) {
            var members = new ArrayList<ModelPart.Cube>();
            parts.get(i).visit(new PoseStack(), (pose, path, index, cube) -> {
                if (path.isEmpty()) members.add(cube);
            });
            cubes.put(PARTS.get(i), members);
        }
        var sample = new Sample(model, parts);
        var previous = ACTIVE.get();
        ACTIVE.set(sample);
        try {
            render.run();
            var states = new JsonObject();
            if (!sample.entered) return states;
            // A renderer that bypasses the observed cube path provides no evidence of missing cubes.
            boolean observed = cubes.values().stream().flatMap(List::stream).anyMatch(sample.drawn::contains);
            cubes.forEach((name, members) -> {
                if (members.isEmpty() || (!observed && !sample.suppressed.contains(name))) return;
                long emitted = members.stream().filter(sample.drawn::contains).count();
                states.addProperty(name, classify(members.size(), emitted));
            });
            return states;
        } finally {
            if (previous == null) ACTIVE.remove();
            else ACTIVE.set(previous);
            saved.forEach(PartState::restore);
        }
    }

    static String classify(int expected, long emitted) {
        if (expected == 0) return "unknown";
        if (emitted == 0) return "hidden";
        return emitted == expected ? "visible" : "partial";
    }

    private static final class Sample {
        final Object model;
        final List<ModelPart> parts;
        final Set<String> suppressed = new HashSet<>();
        final Set<ModelPart.Cube> drawn = Collections.newSetFromMap(new IdentityHashMap<>());
        boolean entered;

        Sample(Object model, List<ModelPart> parts) {
            this.model = model;
            this.parts = parts;
        }
    }

    private record PartState(ModelPart part, PartPose pose, PartPose initialPose, float xScale, float yScale, float zScale,
                             boolean visible, boolean skipDraw) {
        void restore() {
            part.setInitialPose(initialPose);
            part.loadPose(pose);
            part.xScale = xScale;
            part.yScale = yScale;
            part.zScale = zScale;
            part.visible = visible;
            part.skipDraw = skipDraw;
        }
    }

    static final VertexConsumer DISCARD = new VertexConsumer() {
        @Override public VertexConsumer addVertex(float x, float y, float z) { return this; }
        @Override public VertexConsumer setColor(int r, int g, int b, int a) { return this; }
        @Override public VertexConsumer setColor(int color) { return this; }
        @Override public VertexConsumer setUv(float u, float v) { return this; }
        @Override public VertexConsumer setUv1(int u, int v) { return this; }
        @Override public VertexConsumer setUv2(int u, int v) { return this; }
        @Override public VertexConsumer setNormal(float x, float y, float z) { return this; }
        public VertexConsumer setLineWidth(float width) { return this; }
    };
}
