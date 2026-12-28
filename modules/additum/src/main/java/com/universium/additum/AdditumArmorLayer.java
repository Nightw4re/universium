package com.universium.additum;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.HashSet;
import java.util.Set;
import org.joml.Matrix4f;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.world.item.ItemStack;

final class AdditumArmorLayer<S extends HumanoidRenderState, M extends HumanoidModel<S>> extends RenderLayer<S, M> {
    AdditumArmorLayer(RenderLayerParent<S, M> parent) {
        super(parent);
    }

    @Override
    public void submit(PoseStack pose, SubmitNodeCollector collector, int light, S state, float yRot, float xRot) {
        if (state.isBaby) return;
        Set<String> drawn = new HashSet<>();
        piece(state.headEquipment, pose, collector, light, state, drawn);
        piece(state.chestEquipment, pose, collector, light, state, drawn);
        piece(state.legsEquipment, pose, collector, light, state, drawn);
        piece(state.feetEquipment, pose, collector, light, state, drawn);
    }

    private void piece(ItemStack stack, PoseStack pose, SubmitNodeCollector collector, int light, S state,
            Set<String> drawn) {
        if (stack.isEmpty()) return;
        Definitions.Def def = GenericItem.definition(Definitions.client(), stack);
        if (def == null || def.piece() == null) return;
        String mesh = "set_" + def.set().id;
        if (!Gltf.ready(mesh)) return;

        M model = getParentModel();
        int overlay = LivingEntityRenderer.getOverlayCoords(state, 0.0f);
        for (ArmorSet.Part part : def.piece().parts) {
            // Two pieces may share a node; it is drawn once.
            if (!drawn.add(def.set().id + "/" + part.node)) continue;
            ModelPart bone = bone(model, part.bone);
            pose.pushPose();
            model.root().translateAndRotate(pose);
            // The thinning is meant for the body only.
            float x = bone.xScale;
            float z = bone.zScale;
            if (BodyHider.shrunk(model, bone)) bone.xScale = bone.zScale = 1;
            bone.translateAndRotate(pose);
            bone.xScale = x;
            bone.zScale = z;
            // glTF is Y-up and faces +Z; entity models are Y-down and face -Z.
            pose.mulPose(new Matrix4f().rotationX((float) Math.PI));
            Gltf.submit(mesh, part.scene, pose, collector, light, overlay);
            pose.popPose();
        }
    }

    static ModelPart bone(HumanoidModel<?> model, String name) {
        return switch (name) {
            case "head" -> model.head;
            case "body" -> model.body;
            case "left_arm" -> model.leftArm;
            case "right_arm" -> model.rightArm;
            case "left_leg" -> model.leftLeg;
            default -> model.rightLeg;
        };
    }
}
