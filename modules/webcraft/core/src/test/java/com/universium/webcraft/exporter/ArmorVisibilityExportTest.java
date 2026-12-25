package com.universium.webcraft.exporter;

import com.google.gson.JsonObject;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class ArmorVisibilityExportTest {
    @Test
    void samplesVanillaMekaSuitAndMixedLoadoutsWithoutAssigningVisibilityById() {
        var items = new LinkedHashMap<String, String>();
        var iron = Map.of("head", "minecraft:iron_helmet", "chest", "minecraft:iron_chestplate",
                "legs", "minecraft:iron_leggings", "feet", "minecraft:iron_boots");
        var meka = Map.of("head", "mekanism:mekasuit_helmet", "chest", "mekanism:mekasuit_bodyarmor",
                "legs", "mekanism:mekasuit_pants", "feet", "mekanism:mekasuit_boots");
        iron.forEach((slot, item) -> items.put(item, slot));
        meka.forEach((slot, item) -> items.put(item, slot));
        var samples = ArmorVisibilityExport.plan(items);
        for (var entry : items.entrySet()) assertTrue(samples.contains(Map.of(entry.getValue(), entry.getKey())));
        assertTrue(samples.contains(meka));
        assertTrue(samples.contains(iron));
        var mixed = new LinkedHashMap<>(meka);
        mixed.put("chest", iron.get("chest"));
        assertTrue(samples.contains(mixed));
        assertTrue(samples.contains(Map.of("head", meka.get("head"), "feet", meka.get("feet"))));
        assertFalse(samples.contains(Map.of()));
    }

    @Test
    void preservesUnknownAndPartialInsteadOfTreatingThemAsHidden() {
        var baseline = new JsonObject();
        baseline.addProperty("head", "visible");
        baseline.addProperty("hat", "visible");
        baseline.addProperty("body", "partial");
        var equipped = new JsonObject();
        equipped.addProperty("head", "hidden");
        equipped.addProperty("hat", "partial");
        equipped.addProperty("body", "hidden");
        assertEquals("{\"head\":\"hidden\",\"hat\":\"partial\"}", ArmorVisibilityExport.compare(baseline, equipped).toString());
        assertEquals("unknown", PlayerVisibilityProbe.classify(0, 0));
        assertEquals("hidden", PlayerVisibilityProbe.classify(2, 0));
        assertEquals("partial", PlayerVisibilityProbe.classify(2, 1));
        assertEquals("visible", PlayerVisibilityProbe.classify(2, 2));
    }

    @Test
    void distinguishesMissingCubesFromAHiddenPartAndKeepsOverlaysIndependent() {
        var definition = new MeshDefinition().getRoot();
        for (String part : PlayerVisibilityProbe.PARTS) {
            var cubes = CubeListBuilder.create().addBox(0, 0, 0, 1, 1, 1);
            if (part.equals("body")) cubes.addBox(1, 0, 0, 1, 1, 1);
            definition.addOrReplaceChild(part, cubes, PartPose.ZERO);
        }
        var root = definition.bake(64, 64);
        var parts = PlayerVisibilityProbe.PARTS.stream().map(root::getChild).toList();
        var model = new Object();
        var observed = PlayerVisibilityProbe.capture(model, parts, root, () -> {
            root.getChild("head").visible = false;
            PlayerVisibilityProbe.modelRendered(model);
            for (String part : List.of("hat", "body", "jacket")) {
                root.getChild(part).visit(new PoseStack(), (pose, path, index, cube) -> {
                    if (index == 0) PlayerVisibilityProbe.cubeRendered(cube, PlayerVisibilityProbe.DISCARD, -1);
                });
            }
        });
        assertEquals("hidden", observed.get("head").getAsString());
        assertEquals("visible", observed.get("hat").getAsString());
        assertEquals("visible", observed.get("jacket").getAsString());
        assertEquals("partial", observed.get("body").getAsString());
        assertTrue(root.getChild("head").visible);
    }

    @Test
    void restoresModelStateWhenRenderingThrows() {
        var parts = new ArrayList<ModelPart>();
        PlayerVisibilityProbe.PARTS.forEach(ignored -> parts.add(new ModelPart(List.of(), Map.of())));
        var head = parts.getFirst();
        head.x = 2;
        head.yScale = 1.5F;
        var model = new Object();
        assertThrows(IllegalStateException.class, () -> PlayerVisibilityProbe.capture(model, parts, null, () -> {
            head.visible = false;
            head.skipDraw = true;
            head.x = 42;
            head.yScale = 3;
            PlayerVisibilityProbe.modelRendered(model);
            throw new IllegalStateException("fixture");
        }));
        assertTrue(head.visible);
        assertFalse(head.skipDraw);
        assertEquals(2F, head.x);
        assertEquals(1.5F, head.yScale);
        assertTrue(PlayerVisibilityProbe.capture(model, parts, null,
                () -> head.visit(new PoseStack(), (pose, path, index, cube) -> {})).isEmpty());
    }
}
