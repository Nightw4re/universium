package com.universium.webcraft.exporter;

import com.google.gson.JsonObject;
import com.mojang.authlib.GameProfile;
import com.mojang.blaze3d.vertex.PoseStack;
import com.universium.webcraft.exporter.mixin.ArmorVisibilityStorageAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.client.renderer.SubmitNodeStorage;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;
import net.minecraft.world.item.ItemStack;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;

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
                return PlayerSkin.insecure(DefaultPlayerSkin.getDefaultSkin().body(), null, null,
                        slim ? PlayerModelType.SLIM : PlayerModelType.WIDE);
            }
            @Override public boolean isModelPartShown(PlayerModelPart part) { return part != PlayerModelPart.CAPE; }
            @Override public void onEquipItem(EquipmentSlot slot, ItemStack previous, ItemStack current) {}
        };
        player.setPos(minecraft.player.getX(), minecraft.player.getY(), minecraft.player.getZ());
        loadout.forEach((slot, id) -> player.setItemSlot(EquipmentSlot.byName(slot),
                BuiltInRegistries.ITEM.getValue(Identifier.parse(id)).getDefaultInstance()));
        var renderer = minecraft.getEntityRenderDispatcher().getPlayerRenderer(player);
        var model = renderer.getModel();
        return PlayerVisibilityProbe.capture(model, List.of(model.head, model.hat, model.body, model.jacket,
                model.rightArm, model.rightSleeve, model.leftArm, model.leftSleeve,
                model.rightLeg, model.rightPants, model.leftLeg, model.leftPants), model.root(), () -> {
            var state = renderer.createRenderState();
            renderer.extractRenderState(player, state, 0);
            var camera = new CameraRenderState();
            camera.pos = minecraft.getEntityRenderDispatcher().camera.position();
            var submissions = new SubmitNodeStorage();
            renderer.submit(state, new PoseStack(), submissions, camera);
            for (var order : submissions.getSubmitsPerOrder().values()) {
                var storage = (ArmorVisibilityStorageAccessor) order.getModelSubmits();
                Stream.concat(storage.webcraft$solidModels().values().stream().flatMap(List::stream),
                        storage.webcraft$translucentModels().stream().map(SubmitNodeStorage.TranslucentModelSubmit::modelSubmit))
                        .filter(submit -> submit.model() == model).forEach(ClientArmorVisibility::render);
            }
        });
    }

    private static <S> void render(SubmitNodeStorage.ModelSubmit<S> submit) {
        var pose = new PoseStack();
        pose.last().set(submit.pose());
        var model = submit.model();
        model.setupAnim(submit.state());
        PlayerVisibilityProbe.modelRendered(model);
        model.renderToBuffer(pose, PlayerVisibilityProbe.DISCARD, submit.lightCoords(), submit.overlayCoords(), submit.tintedColor());
    }
}
