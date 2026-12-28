package com.universium.astranavis.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.QuadInstance;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.universium.astranavis.ship.ShipBlocks;
import com.universium.astranavis.ship.ShipEntity;
import com.universium.astranavis.ship.Turret;
import java.util.stream.Collectors;
import net.minecraft.world.entity.Entity;
import org.joml.Quaternionf;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.BlockModelRenderState;
import net.minecraft.client.renderer.block.BlockModelResolver;
import net.minecraft.client.renderer.block.model.BlockDisplayContext;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.joml.Vector3d;

/**
 * Draws the blocks of a ship where its entity is, turned as it is. Only faces that are open, in cubes the camera can
 * see, and turned towards it go to the screen. Words on signs and what else only a block entity draws are not drawn.
 */
public class ShipRenderer extends EntityRenderer<ShipEntity, ShipRenderState> {
    private static final BlockDisplayContext CONTEXT = BlockDisplayContext.create();
    /** From the middle of a cube of 16 to past its corners. */
    private static final double CUBE = 14;

    /** The faces and blocks drawn since the game started, so that a test can tell that any were. */
    public static long drawn;

    private final BlockModelResolver models;
    private final Map<ShipEntity, ShipMesh> meshes = new WeakHashMap<>();

    public ShipRenderer(EntityRendererProvider.Context context) {
        super(context);
        models = context.getBlockModelResolver();
    }

    @Override
    public ShipRenderState createRenderState() {
        return new ShipRenderState();
    }

    private ShipMesh mesh(ShipEntity ship) {
        ShipMesh mesh = meshes.get(ship);
        String turrets = ship.turretData();
        if (mesh == null || mesh.of != ship.parts() || !mesh.turrets.equals(turrets)) {
            mesh = new ShipMesh(ship.parts(), turrets, ship.turrets().stream()
                    .flatMap(turret -> turret.cells().stream()).collect(Collectors.toSet()));
            meshes.put(ship, mesh);
        }
        return mesh;
    }

    @Override
    public void extractRenderState(ShipEntity ship, ShipRenderState state, float partial) {
        super.extractRenderState(ship, state, partial);
        state.rotation.set(ship.rotation(partial));
        state.mesh = mesh(ship);
        state.blocks.clear();
        Map<BlockState, BlockModelRenderState> resolved = new HashMap<>();
        for (ShipBlocks.Part part : state.mesh.others) {
            state.blocks.add(new ShipRenderState.Block(part.at(), model(resolved, part.look())));
        }
        state.turned.clear();
        for (Turret turret : ship.turrets()) {
            Entity gunner = ship.level().getEntity(turret.gunner());
            if (gunner == null) {
                continue;
            }
            Quaternionf aim = turret.turn(turret.look(gunner.getViewVector(partial), state.rotation));
            for (ShipBlocks.Part part : ship.parts()) {
                if (turret.cells().contains(part.at())) {
                    state.turned.add(new ShipRenderState.Turned(turret.pivot(), aim, part.at(),
                            model(resolved, part.look())));
                }
            }
        }
    }

    private BlockModelRenderState model(Map<BlockState, BlockModelRenderState> resolved, BlockState state) {
        return resolved.computeIfAbsent(state, block -> {
            BlockModelRenderState made = new BlockModelRenderState();
            models.update(made, block, CONTEXT);
            return made;
        });
    }

    @Override
    protected AABB getBoundingBoxForCulling(ShipEntity ship, float partial) {
        return ship.getBoundingBox().inflate(mesh(ship).reach);
    }

    @Override
    public void submit(ShipRenderState state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        pose.pushPose();
        pose.rotate(state.rotation);
        for (ShipRenderState.Block block : state.blocks) {
            pose.pushPose();
            // The entity stands in the middle of the floor of the helm.
            pose.translate(block.at().getX() - 0.5F, block.at().getY(), block.at().getZ() - 0.5F);
            block.model().submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
            pose.popPose();
            drawn++;
        }
        for (ShipRenderState.Turned block : state.turned) {
            pose.pushPose();
            pose.translate((float) block.pivot().x - 0.5F, (float) block.pivot().y, (float) block.pivot().z - 0.5F);
            pose.rotate(block.turn());
            pose.translate((float) (block.at().getX() - block.pivot().x), (float) (block.at().getY() - block.pivot().y),
                    (float) (block.at().getZ() - block.pivot().z));
            block.model().submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
            pose.popPose();
            drawn++;
        }
        pose.translate(-0.5F, 0.0F, -0.5F);
        faces(state, pose, collector, camera);
        pose.popPose();
        super.submit(state, pose, collector, camera);
    }

    private void faces(ShipRenderState state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        // Where the camera is in the grid of the ship's blocks.
        Vector3d eye = new Vector3d(camera.pos.x - state.x, camera.pos.y - state.y, camera.pos.z - state.z);
        state.rotation.transformInverse(eye);
        eye.add(0.5, 0, 0.5);
        List<ShipMesh.Section> seen = state.mesh.sections.stream().filter(cube -> {
            Vector3d middle = state.rotation.transform(new Vector3d(cube.x + 7.5, cube.y + 8, cube.z + 7.5))
                    .add(state.x, state.y, state.z);
            return camera.cullFrustum.isVisible(new AABB(middle.x - CUBE, middle.y - CUBE, middle.z - CUBE,
                    middle.x + CUBE, middle.y + CUBE, middle.z + CUBE));
        }).toList();
        if (seen.isEmpty()) {
            return;
        }
        int light = state.lightCoords;
        collector.submitCustomGeometry(pose, Sheets.cutoutBlockItemSheet(),
                (base, buffer) -> draw(base, buffer, seen, false, eye, light));
        if (seen.stream().anyMatch(cube -> java.util.Arrays.stream(cube.clear).anyMatch(faces -> !faces.isEmpty()))) {
            collector.submitCustomGeometry(pose, Sheets.translucentBlockItemSheet(),
                    (base, buffer) -> draw(base, buffer, seen, true, eye, light));
        }
    }

    private static void draw(PoseStack.Pose base, VertexConsumer buffer, List<ShipMesh.Section> seen, boolean clear,
                             Vector3d eye, int light) {
        QuadInstance instance = new QuadInstance();
        instance.setLightCoords(light);
        instance.setOverlayCoords(OverlayTexture.NO_OVERLAY);
        PoseStack.Pose moved = base.copy();
        for (ShipMesh.Section cube : seen) {
            List<ShipMesh.Face>[] faces = clear ? cube.clear : cube.solid;
            // Down, up, north, south, west, east: seen only from beyond the nearest face of its kind in the cube.
            boolean[] turned = {eye.y < cube.y + 16, eye.y > cube.y, eye.z < cube.z + 16, eye.z > cube.z,
                    eye.x < cube.x + 16, eye.x > cube.x, true};
            for (int side = 0; side < 7; side++) {
                if (!turned[side]) {
                    continue;
                }
                for (ShipMesh.Face face : faces[side]) {
                    moved.set(base);
                    moved.translate(face.x(), face.y(), face.z());
                    instance.setColor(face.color());
                    buffer.putBakedQuad(moved, face.quad(), instance);
                    drawn++;
                }
            }
        }
    }
}
