package com.universium.webcraft.exporter;

import net.minecraft.world.level.material.Fluid;
import net.minecraft.client.renderer.block.FluidModel;
import java.util.function.ToIntFunction;
import com.google.common.hash.Hashing;
import com.google.gson.JsonObject;
import com.mojang.logging.LogUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.MissingTextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.neoforged.fml.ModList;
import org.slf4j.Logger;

import java.io.IOException;
import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.TreeMap;

final class MachineRecipeMaterials {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final int MAX_TEXTURE_BYTES = 512 * 1024;
    private final Mekanism mekanism = Mekanism.load();
    private final HashMap<Sprite, TextureCapture> captures = new HashMap<>();
    private final TreeMap<String, byte[]> textures = new TreeMap<>();
    private final ExportDiagnostics diagnostics;

    MachineRecipeMaterials(ExportDiagnostics diagnostics) {
        this.diagnostics = diagnostics;
    }

    JsonObject fluid(Fluid fluid, Component name, long amount, ToIntFunction<FluidModel> tintOf) {
        var ingredient = material("fluid", BuiltInRegistries.FLUID.getKey(fluid), name);
        ingredient.addProperty("amountMb", amount);
        try {
            var model = Minecraft.getInstance().getModelManager().getFluidStateModelSet().get(fluid.defaultFluidState());
            var sprite = model.stillMaterial().sprite();
            int tint = tintOf.applyAsInt(model);
            addTexture(ingredient, sprite.contents().name(), tint, sprite);
        } catch (RuntimeException | LinkageError error) {
            recordTexture(ingredient, null, "sprite_lookup_failed");
            LOGGER.debug("WebCraft could not resolve the fluid sprite for {}", ingredient.get("id"), error);
        }
        return ingredient;
    }

    JsonObject jeiChemical(Object value) {
        if (mekanism == null || !mekanism.stackType().isInstance(value)) return null;
        try {
            if ((boolean) mekanism.empty().invoke(value)) return null;
            return chemical(mekanism.chemical().invoke(value), (Identifier) mekanism.id().invoke(value),
                    (long) mekanism.amount().invoke(value));
        } catch (ReflectiveOperationException error) {
            LOGGER.debug("WebCraft could not read a Mekanism chemical stack", error);
            return null;
        }
    }

    JsonObject chemical(Object key, Identifier id, long amount) {
        if (mekanism == null || !mekanism.chemicalType().isInstance(key) || id == null || amount < 1) return null;
        var ingredient = material("chemical", id, null);
        ingredient.addProperty("amount", Long.toString(amount));
        try {
            addName(ingredient, (Component) mekanism.name().invoke(key));
            addTexture(ingredient, (Identifier) mekanism.icon().invoke(key),
                    (int) mekanism.tint().invoke(key) | 0xff000000);
        } catch (ReflectiveOperationException error) {
            recordTexture(ingredient, null, "sprite_lookup_failed");
            LOGGER.debug("WebCraft could not read Mekanism chemical {}", id, error);
        }
        return ingredient;
    }

    private static JsonObject material(String kind, Identifier id, Component name) {
        var ingredient = new JsonObject();
        ingredient.addProperty("kind", kind);
        ingredient.addProperty("id", id.toString());
        if (name != null) addName(ingredient, name);
        return ingredient;
    }

    private static void addName(JsonObject ingredient, Component name) {
        String label = name.getString();
        label = label.substring(0, Math.min(label.length(), 256));
        if (!label.isBlank()) ingredient.addProperty("name", label);
    }

    private void addTexture(JsonObject ingredient, Identifier id, int tint) {
        addTexture(ingredient, id, tint, null);
    }

    private void addTexture(JsonObject ingredient, Identifier id, int tint, TextureAtlasSprite sprite) {
        if (id == null) {
            recordTexture(ingredient, null, "sprite_not_declared");
            return;
        }
        // Remember missing textures as well, since the same sprite occurs in many recipes.
        var capture = captures.computeIfAbsent(new Sprite(id, tint), key -> capture(key, sprite));
        if (capture.hash() != null) {
            ingredient.addProperty("texture", capture.hash());
        }
        recordTexture(ingredient, id.toString(), capture.reason());
    }

    private void recordTexture(JsonObject ingredient, String sprite, String reason) {
        diagnostics.checkedMaterial(ingredient.get("kind").getAsString(), ingredient.get("id").getAsString(), sprite, reason);
    }

    private TextureCapture capture(Sprite texture, TextureAtlasSprite knownSprite) {
        try {
            var sprite = knownSprite == null
                    ? Minecraft.getInstance().getAtlasManager().getAtlasOrThrow(TextureAtlas.LOCATION_BLOCKS).getSprite(texture.id())
                    : knownSprite;
            var contents = sprite.contents();
            int width = contents.width();
            int height = contents.height();
            if (contents.name().equals(MissingTextureAtlasSprite.getLocation())) {
                return new TextureCapture(null, "sprite_missing_from_atlas");
            }
            if (width < 1 || height < 1 || width > 1024 || height > 1024) {
                return new TextureCapture(null, "sprite_dimensions_unsupported");
            }

            var frame = pixels(sprite, 0, texture.tint());
            if (!frame.visible()) return new TextureCapture(null, "transparent_sprite");
            byte[] png = frame.encode();
            if (png.length > MAX_TEXTURE_BYTES) return new TextureCapture(null, "sprite_exceeds_size_limit");
            String hash = Hashing.sha256().hashBytes(png).toString();
            textures.putIfAbsent(hash, png);
            return new TextureCapture(hash, null);
        } catch (IOException | RuntimeException | LinkageError error) {
            LOGGER.debug("WebCraft could not capture machine recipe sprite {}", texture.id(), error);
            return new TextureCapture(null, "sprite_capture_failed");
        }
    }

    private static PngPixels pixels(TextureAtlasSprite sprite, int frame, int tint) {
        int width = sprite.contents().width();
        int height = sprite.contents().height();
        var pixels = new int[width * height];
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                pixels[y * width + x] = tint(ClientCompat.spritePixel(sprite, frame, x, y), tint);
            }
        }
        return new PngPixels(width, height, pixels);
    }

    // NativeImage packs pixels as ABGR, while NeoForge supplies an ARGB tint.
    private static int tint(int pixel, int tint) {
        int red = (pixel & 255) * ((tint >>> 16) & 255) / 255;
        int green = ((pixel >>> 8) & 255) * ((tint >>> 8) & 255) / 255;
        int blue = ((pixel >>> 16) & 255) * (tint & 255) / 255;
        int alpha = (pixel >>> 24) * (tint >>> 24) / 255;
        return alpha << 24 | blue << 16 | green << 8 | red;
    }

    void write(ExportArchive.EntryWriter writer) throws IOException {
        for (var entry : textures.entrySet()) {
            String path = "catalog-data/machine-recipes/textures/" + entry.getKey();
            writer.write(path + ".png", entry.getValue());
        }
    }

    private record Sprite(Identifier id, int tint) {}
    private record TextureCapture(String hash, String reason) {}

    // JEI can expose Mekanism API objects. Keep that API optional and out of the exporter classpath.
    private record Mekanism(Class<?> stackType, Class<?> chemicalType, Method empty, Method chemical, Method id,
                            Method amount, Method name, Method icon, Method tint) {
        static Mekanism load() {
            if (!ModList.get().isLoaded("mekanism")) return null;
            try {
                var stack = Class.forName("mekanism.api.chemical.ChemicalStack");
                var chemical = Class.forName("mekanism.api.chemical.Chemical");
                return new Mekanism(stack, chemical, stack.getMethod("isEmpty"), stack.getMethod("getChemical"),
                        stack.getMethod("getTypeRegistryName"), stack.getMethod("getAmount"),
                        chemical.getMethod("getTextComponent"), chemical.getMethod("getIcon"), chemical.getMethod("getTint"));
            } catch (ReflectiveOperationException | LinkageError error) {
                LOGGER.warn("WebCraft could not initialize Mekanism recipe ingredients", error);
                return null;
            }
        }
    }
}
