package com.universium.webcraft.exporter;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.resources.model.EquipmentClientInfo;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;

final class ModernArmorGeometry {
    private static final String[] PARTS = {"head", "body", "right_arm", "left_arm", "right_leg", "left_leg"};

    private ModernArmorGeometry() {}

    static JsonArray captureWorn(EntityModelSet models, IClientItemExtensions extension, ItemStack stack,
                                 EquipmentSlot slot, EquipmentClientInfo.LayerType type) {
        var vanilla = new HumanoidModel<AvatarRenderState>(models.bakeLayer(ModelLayers.PLAYER_ARMOR.get(slot)));
        var state = new AvatarRenderState();
        switch (slot) {
            case HEAD -> state.headEquipment = stack;
            case CHEST -> state.chestEquipment = stack;
            case LEGS -> state.legsEquipment = stack;
            case FEET -> state.feetEquipment = stack;
            default -> throw new IllegalArgumentException("Invalid humanoid armor slot: " + slot);
        }
        vanilla.setupAnim(state);
        Model<?> model = extension.getGenericArmorModel(stack, type, vanilla);
        if (model == vanilla) return null;
        var vertices = captureModel(model, state);
        if (vertices.isEmpty() || vertices.size() > 16_384 || vertices.size() % 32 != 0
                || !vertices.asList().stream().allMatch(value -> Float.isFinite(value.getAsFloat()))) {
            throw new IllegalArgumentException("Unsupported worn armor vertex data");
        }
        return vertices;
    }

    @SuppressWarnings("unchecked")
    private static JsonArray captureModel(Model<?> model, AvatarRenderState state) {
        // EquipmentLayerRenderer submits the selected model with the player's render state.
        ((Model<AvatarRenderState>) model).setupAnim(state);
        var mesh = new MeshVertices();
        model.renderToBuffer(new PoseStack(), mesh, 0, 0, -1);
        return mesh.data;
    }

    static JsonObject collect(EntityModelSet models) {
        var player = models.bakeLayer(ModelLayers.PLAYER);
        var slim = models.bakeLayer(ModelLayers.PLAYER_SLIM);
        var meshes = new JsonObject();
        meshes.add("mannequin", skin(player, false));
        meshes.add("mannequin_slim", skin(slim, false));
        meshes.add("skin_overlay", skin(player, true));
        meshes.add("skin_overlay_slim", skin(slim, true));
        for (var slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            var mesh = new MeshVertices();
            var model = models.bakeLayer(ModelLayers.PLAYER_ARMOR.get(slot));
            model.visit(new PoseStack(), (pose, path, index, cube) -> cube.compile(pose, mesh, 0, 0, -1));
            meshes.add(slot.getName(), mesh.data);
        }
        var result = new JsonObject();
        result.add("meshes", meshes);
        return result;
    }

    private static JsonArray skin(ModelPart root, boolean overlay) {
        var mesh = new MeshVertices();
        for (String part : PARTS) {
            root.getChild(part).visit(new PoseStack(), (pose, path, index, cube) -> {
                if (overlay != path.isEmpty()) cube.compile(pose, mesh, 0, 0, -1);
            });
        }
        return mesh.data;
    }

    private static final class MeshVertices implements VertexConsumer {
        // Added by 26.4; unused by armor meshes. Without @Override so that older versions compile it too.
        public VertexConsumer setUv3(float u, float v) { return this; }
        private final JsonArray data = new JsonArray();

        @Override public VertexConsumer addVertex(float x, float y, float z) {
            data.add(x); data.add(y); data.add(z);
            return this;
        }

        @Override public VertexConsumer setUv(float u, float v) {
            data.add(u); data.add(v);
            return this;
        }

        @Override public VertexConsumer setNormal(float x, float y, float z) {
            data.add(x); data.add(y); data.add(z);
            return this;
        }

        @Override public VertexConsumer setColor(int red, int green, int blue, int alpha) { return this; }
        @Override public VertexConsumer setColor(int color) { return this; }
        @Override public VertexConsumer setUv1(int u, int v) { return this; }
        @Override public VertexConsumer setUv2(int u, int v) { return this; }
        @Override public VertexConsumer setLineWidth(float width) { return this; }
    }
}
