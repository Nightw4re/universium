package com.universium.additum;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.logging.LogUtils;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.ArmedEntityRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntitySpawnRequest;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import org.slf4j.Logger;

/**
 * Draws an {@link AdditumMob} as what its definition looks like. For an entity look a stand-in that is never put
 * into the world mirrors the mob's movement and feeds that entity's own renderer.
 */
final class MobRenderer extends EntityRenderer<AdditumMob, MobRenderer.State> {
    private static final Logger LOG = LogUtils.getLogger();

    static final class State extends EntityRenderState {
        EntityRenderState inner;
        ItemStackRenderState item;
        float yaw;
        float scale;
        /** The .glb model of a companion or model look. */
        String mesh;
        int scene;
        float turn;
        float size;
        boolean hurt;
    }

    /** The animation of one creature with a .glb model. */
    private static final class Puppet {
        Map<String, int[]> clips;
        PetAnimator animator;
        int tick;
    }

    private final Map<AdditumMob, Puppet> puppets = new WeakHashMap<>();

    private record Stand(String look, boolean baby, Entity entity) {}

    private final Map<AdditumMob, Stand> stands = new WeakHashMap<>();
    private static int nextId = -1_000_000;
    /** How often a creature was drawn, and how often its look could not be; read by the client smoke test. */
    static int drawn;
    static int failures;
    /** The .glb models that have been drawn; read by the client smoke test. */
    static final Set<String> meshes = new HashSet<>();

    MobRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(AdditumMob mob, State state, float partial) {
        super.extractRenderState(mob, state, partial);
        state.inner = null;
        state.item = null;
        state.mesh = null;
        String look = mob.look();
        state.scale = mob.getScale();
        state.yaw = mob.getPreciseBodyRotation(partial);
        state.shadowRadius = mob.getBbWidth() * 0.7f;
        if (look.startsWith("block:")) {
            // Server data: a client must survive whatever it says.
            Identifier name = Identifier.tryParse(look.substring(6));
            if (name == null) return;
            var item = BuiltInRegistries.BLOCK.getOptional(name).map(Block::asItem)
                    .orElseGet(() -> BuiltInRegistries.ITEM.getValue(name));
            state.item = new ItemStackRenderState();
            Minecraft.getInstance().getItemModelResolver().updateForTopItem(state.item, new ItemStack(item),
                    ItemDisplayContext.NONE, Minecraft.getInstance().level, null, 0);
        } else if (look.startsWith("companion:") || look.startsWith("model:")) {
            model(mob, state, look);
        } else if (look.startsWith("entity:")) {
            Entity stand = stand(mob, look);
            if (stand == null) return;
            try {
                follow(mob, stand);
                var inner = Minecraft.getInstance().getEntityRenderDispatcher().extractEntity(stand, partial);
                inner.lightCoords = state.lightCoords;
                inner.shadowRadius = 0;
                inner.shadowPieces.clear();
                inner.nameTag = null;
                // The stand-in never ticks, so a swing of the arm is taken from the creature itself.
                if (inner instanceof ArmedEntityRenderState armed) {
                    armed.currentSwing = mob.getCurrentSwing();
                    armed.swingAnimation = mob.getSwingAnimation(partial);
                }
                state.inner = inner;
            } catch (Throwable e) {
                failures++;
                LOG.warn("Additum: {} cannot be drawn", look, e);
                stands.put(mob, new Stand(look, mob.shownAsBaby(), null));
            }
        }
    }

    /** A .glb model, walking in step with the creature and settling down while it stands. */
    private void model(AdditumMob mob, State state, String look) {
        Definitions.Body body = Definitions.client().bodies.get(look);
        // Still loading, or MCglTF is missing.
        if (body == null || !Gltf.ready(body.mesh())) return;
        state.mesh = body.mesh();
        state.turn = body.yaw();
        state.size = body.scale();
        state.hurt = mob.hurtTime > 0 || mob.deathTime > 0;
        state.scene = 0;
        var clips = body.clips();
        if (clips == null) return;
        Puppet puppet = puppets.computeIfAbsent(mob, key -> new Puppet());
        if (puppet.clips != clips) {
            puppet.clips = clips;
            puppet.animator = new PetAnimator(body.animations(), clips);
            puppet.tick = mob.tickCount;
        }
        float step = (float) Math.hypot(mob.getX() - mob.xo, mob.getZ() - mob.zo);
        boolean moving = step > 0.005f;
        // The creature does not wait for it to stand up, so it is up at once rather than sliding.
        if (moving && puppet.animator.down()) puppet.animator = new PetAnimator(body.animations(), clips);
        // Out of sight it is not drawn; a few ticks are enough to catch up.
        puppet.tick = Math.max(puppet.tick, mob.tickCount - 5);
        for (; puppet.tick < mob.tickCount; puppet.tick++) {
            // A larger creature takes longer strides.
            puppet.animator.tick(moving, step / Math.max(0.1f, state.scale));
        }
        state.scene = puppet.animator.scene();
    }

    private Entity stand(AdditumMob mob, String look) {
        Stand stand = stands.get(mob);
        if (stand != null && stand.look.equals(look) && stand.baby == mob.shownAsBaby()) return stand.entity;
        Entity entity = null;
        try {
            var type = BuiltInRegistries.ENTITY_TYPE.getOptional(Identifier.parse(look.substring(7))).orElse(null);
            if (type != null && type.canSummon()) {
                entity = type.create(mob.level(), new EntitySpawnRequest(EntitySpawnReason.COMMAND, true));
            }
            if (entity != null) {
                entity.setId(nextId--);
                entity.setSilent(true);
                if (mob.shownAsBaby() && entity instanceof Mob young) young.setBaby(true);
            } else {
                failures++;
                LOG.warn("Additum: no entity {} can be shown", look);
            }
        } catch (Throwable e) {
            failures++;
            LOG.warn("Additum: {} cannot be created", look, e);
        }
        stands.put(mob, new Stand(look, mob.shownAsBaby(), entity));
        return entity;
    }

    private static void follow(AdditumMob mob, Entity stand) {
        boolean ticked = stand.tickCount != mob.tickCount;
        stand.tickCount = mob.tickCount;
        stand.setPos(mob.getX(), mob.getY(), mob.getZ());
        stand.xo = mob.xo;
        stand.yo = mob.yo;
        stand.zo = mob.zo;
        stand.xOld = mob.xOld;
        stand.yOld = mob.yOld;
        stand.zOld = mob.zOld;
        stand.setYRot(mob.getYRot());
        stand.setXRot(mob.getXRot());
        stand.yRotO = mob.yRotO;
        stand.xRotO = mob.xRotO;
        if (stand instanceof LivingEntity living) {
            living.yBodyRot = mob.yBodyRot;
            living.yBodyRotO = mob.yBodyRotO;
            living.yHeadRot = mob.yHeadRot;
            living.yHeadRotO = mob.yHeadRotO;
            living.hurtTime = mob.hurtTime;
            living.deathTime = mob.deathTime;
            living.setHealth(mob.getHealth() > 0 ? living.getMaxHealth() : 0);
            var scale = living.getAttribute(Attributes.SCALE);
            if (scale != null) scale.setBaseValue(mob.getScale());
            if (ticked) living.walkAnimation.update(mob.walkAnimation.speed(), 1, 1);
            for (EquipmentSlot slot : EquipmentSlot.values()) {
                ItemStack worn = mob.getItemBySlot(slot);
                if (!ItemStack.matches(living.getItemBySlot(slot), worn)) living.setItemSlot(slot, worn.copy());
            }
        }
        if (stand instanceof Mob other) other.setAggressive(mob.isAggressive());
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        if (state.inner != null) {
            Minecraft.getInstance().getEntityRenderDispatcher().submit(state.inner, camera, 0, 0, 0, pose, collector);
        } else if (state.item != null) {
            pose.pushPose();
            pose.mulPose(new org.joml.Matrix4f().rotationY((float) Math.toRadians(180 - state.yaw)));
            pose.scale(state.scale, state.scale, state.scale);
            pose.translate(0, 0.5f, 0);
            state.item.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
            pose.popPose();
        } else if (state.mesh != null) {
            meshes.add(state.mesh);
            pose.pushPose();
            // glTF models look towards +Z, as a mob with yaw 0 does.
            pose.mulPose(new org.joml.Matrix4f().rotationY((float) Math.toRadians(state.turn - state.yaw)));
            float size = state.scale * state.size;
            pose.scale(size, size, size);
            Gltf.submit(state.mesh, state.scene, pose, collector, state.lightCoords,
                    OverlayTexture.pack(OverlayTexture.u(0), OverlayTexture.v(state.hurt)));
            pose.popPose();
        }
        if (state.inner != null || state.item != null || state.mesh != null) drawn++;
        super.submit(state, pose, collector, camera);
    }
}
