package com.universium.webcraft.exporter;

import com.google.gson.JsonObject;
import com.mojang.authlib.GameProfile;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.item.ItemStack;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.UUID;

final class ClientArmorVisibility {
    private static final UUID CLASSIC_ID = UUID.nameUUIDFromBytes("WebCraftPreviewClassic".getBytes(StandardCharsets.UTF_8));
    private static final UUID SLIM_ID = UUID.nameUUIDFromBytes("WebCraftPreviewSlim".getBytes(StandardCharsets.UTF_8));

    private ClientArmorVisibility() {}

    static JsonObject capture(Minecraft minecraft, Map<String, String> loadout, boolean slim) {
        if (minecraft.level == null || minecraft.player == null || minecraft.getEntityRenderDispatcher().camera == null) {
            return new JsonObject();
        }
        var player = new RemotePlayer(minecraft.level, new GameProfile(slim ? SLIM_ID : CLASSIC_ID, "WebCraftPreview")) {
            @Override public PlayerSkin getSkin() {
                return new PlayerSkin(DefaultPlayerSkin.getDefaultTexture(), null, null, null,
                        slim ? PlayerSkin.Model.SLIM : PlayerSkin.Model.WIDE, false);
            }
            @Override public boolean isModelPartShown(PlayerModelPart part) { return part != PlayerModelPart.CAPE; }
            @Override public void onEquipItem(EquipmentSlot slot, ItemStack previous, ItemStack current) {}
        };
        player.setPos(minecraft.player.getX(), minecraft.player.getY(), minecraft.player.getZ());
        loadout.forEach((slot, id) -> player.setItemSlot(EquipmentSlot.byName(slot),
                BuiltInRegistries.ITEM.get(ResourceLocation.parse(id)).getDefaultInstance()));
        var renderer = (PlayerRenderer) minecraft.getEntityRenderDispatcher().getRenderer(player);
        var model = renderer.getModel();
        return capture(model, () -> renderer.render(player, 0, 0, new PoseStack(), ignored -> PlayerVisibilityProbe.DISCARD, 0xF000F0));
    }

    private static JsonObject capture(PlayerModel<?> model, Runnable render) {
        var left = model.leftArmPose;
        var right = model.rightArmPose;
        boolean crouching = model.crouching, riding = model.riding, young = model.young;
        float attack = model.attackTime, swim = model.swimAmount;
        try {
            return PlayerVisibilityProbe.capture(model, List.of(model.head, model.hat, model.body, model.jacket,
                    model.rightArm, model.rightSleeve, model.leftArm, model.leftSleeve,
                    model.rightLeg, model.rightPants, model.leftLeg, model.leftPants), null, render);
        } finally {
            model.leftArmPose = left;
            model.rightArmPose = right;
            model.crouching = crouching;
            model.riding = riding;
            model.young = young;
            model.attackTime = attack;
            model.swimAmount = swim;
        }
    }
}
