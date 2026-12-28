package com.universium.additum;

import com.modularmods.mcgltf.api.GltfModelHandle;
import com.modularmods.mcgltf.api.MCglTFApi;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.resources.Identifier;
import net.neoforged.fml.ModList;

/**
 * Everything that touches MCglTF, which is optional: without it .glb models are not drawn and the rest of the mod
 * works as usual. No other class may name its types.
 */
final class Gltf {
    private static final boolean PRESENT = ModList.get().isLoaded("mcgltf");

    /** Forgets every registered model. */
    static void clear() {
        if (PRESENT) Api.clear();
    }

    static void register(String name) {
        if (PRESENT) Api.register(name);
    }

    static boolean ready(String name) {
        return PRESENT && Api.ready(name);
    }

    /** Only after {@link #ready}. */
    static void submit(String name, int scene, PoseStack pose, SubmitNodeCollector collector, int light, int overlay) {
        if (PRESENT) Api.submit(name, scene, pose, collector, light, overlay);
    }

    /** Loaded by the JVM only when it is used, and it is used only when MCglTF is there. */
    private static final class Api {
        private static final Map<String, GltfModelHandle> MODELS = new HashMap<>();

        static void clear() {
            MODELS.values().forEach(GltfModelHandle::close);
            MODELS.clear();
        }

        static void register(String name) {
            MODELS.put(name, MCglTFApi.get().registerModel(
                    Identifier.fromNamespaceAndPath(AdditumMod.ID, "models/" + name + ".glb")));
        }

        static boolean ready(String name) {
            GltfModelHandle handle = MODELS.get(name);
            return handle != null && handle.isReady();
        }

        static void submit(String name, int scene, PoseStack pose, SubmitNodeCollector collector, int light,
                int overlay) {
            MODELS.get(name).renderable().submit(scene, pose, collector, light, overlay);
        }
    }
}
