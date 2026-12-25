package com.universium.webcraft.exporter;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.logging.LogUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;

import java.lang.reflect.Method;
import java.util.List;
import java.util.Map;

/** Captures the Ice and Fire armor renderer registered through Uranus on Minecraft 1.21.1. */
final class UranusArmorExport {
    private final Map<?, ?> renderers;
    private final Method texture;
    private final Method render;

    private UranusArmorExport(Class<?> api) throws ReflectiveOperationException {
        renderers = (Map<?, ?>) api.getField("RENDERERS").get(null);
        texture = api.getMethod("getArmorTexture", ItemStack.class, Entity.class, EquipmentSlot.class);
        render = api.getMethod("render", PoseStack.class, MultiBufferSource.class, LivingEntity.class,
                EquipmentSlot.class, int.class, ItemStack.class, HumanoidModel.class);
    }

    static UranusArmorExport find() {
        if (!ModList.get().isLoaded("uranus")) return null;
        try {
            return new UranusArmorExport(Class.forName("com.iafenvoy.uranus.client.render.armor.IArmorRendererBase"));
        } catch (ReflectiveOperationException | LinkageError | RuntimeException exception) {
            LogUtils.getLogger().warn("Could not access the Uranus armor renderer registry", exception);
            return null;
        }
    }

    boolean hasRenderer(ResourceLocation id, ArmorItem item) {
        return id.getNamespace().equals("iceandfire") && renderers.containsKey(item);
    }

    ArmorModelAssetsExport.Model capture(Minecraft minecraft, ResourceLocation id, ArmorItem item) {
        try {
            var renderer = renderers.get(item);
            var stack = item.getDefaultInstance();
            var slot = item.getEquipmentSlot();
            var player = minecraft.player;
            if (player == null) return null;
            var armorTexture = (ResourceLocation) texture.invoke(renderer, stack, player, slot);
            if (armorTexture == null) return null;

            var modelLayer = slot == EquipmentSlot.LEGS ? ModelLayers.PLAYER_INNER_ARMOR : ModelLayers.PLAYER_OUTER_ARMOR;
            var resting = new HumanoidModel<LivingEntity>(minecraft.getEntityModels().bakeLayer(modelLayer));
            var vertices = new ArmorGeometryExport.MeshVertices();
            render.invoke(renderer, new PoseStack(), (MultiBufferSource) type -> vertices, player, slot, 0, stack, resting);
            var mesh = vertices.data;
            if (!ArmorModelAssetsExport.valid(mesh)) return null;
            var part = new ArmorModelAssetsExport.Part(armorTexture.toString(), id + "/uranus", mesh);
            return new ArmorModelAssetsExport.Model(slot.getName(), List.of(part));
        } catch (ReflectiveOperationException | LinkageError | RuntimeException exception) {
            LogUtils.getLogger().debug("Could not capture the Uranus armor model for {}", id, exception);
            return null;
        }
    }
}
