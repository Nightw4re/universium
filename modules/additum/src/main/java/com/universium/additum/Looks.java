package com.universium.additum;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.logging.LogUtils;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.fox.Fox;
import net.minecraft.world.entity.animal.rabbit.Rabbit;
import net.minecraft.world.entity.animal.squid.Squid;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntitySpawnRequest;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;
import org.slf4j.Logger;

/**
 * Companions that look like something the game already has: an entity, a block or an item, of this or any other mod.
 * An entity look is a stand-in that is never put into the world and never ticks; it only feeds its renderer.
 */
final class Looks {
    private static final Logger LOG = LogUtils.getLogger();
    /** Looks that could not be built or drawn; not tried again for these definitions. */
    private static final Set<Companion> BROKEN = new HashSet<>();

    private static int nextId = -1;
    /** Length of the game's hop animation. */
    private static final int HOP_TICKS = 15;

    static Entity create(Companion companion, ClientLevel level) {
        if (companion.entity == null || BROKEN.contains(companion)) return null;
        try {
            // Only a picture: the rules for spawning, such as no monsters on peaceful, do not apply.
            var type = BuiltInRegistries.ENTITY_TYPE.getOptional(Identifier.parse(companion.entity)).orElse(null);
            Entity entity = type == null || !type.canSummon() ? null : type.create(level, new EntitySpawnRequest(EntitySpawnReason.COMMAND, true));
            if (entity == null) {
                broken(companion, "no entity " + companion.entity + " can be shown", null);
                return null;
            }
            // The level numbers only what it holds, and renderers ask for the number. Negative ones are free.
            entity.setId(nextId--);
            if (companion.baby) {
                if (entity instanceof Mob mob) mob.setBaby(true);
                else LOG.warn("Additum: {}: {} has no young one", companion.id, companion.entity);
            }
            entity.setSilent(true);
            if (entity instanceof EndCrystal crystal) crystal.setShowBottom(false);
            return entity;
        } catch (Throwable e) {
            broken(companion, "the entity cannot be created", e);
            return null;
        }
    }

    /** Moves the stand-in along and runs what its renderer animates by. */
    static void tick(Companion companion, Entity entity, Vec3 position, float step, boolean fresh) {
        if (BROKEN.contains(companion)) return;
        try {
            if (!fresh) entity.setOldPosAndRot();
            entity.setPos(position.x, position.y, position.z);
            if (fresh) entity.setOldPosAndRot();
            entity.tickCount++;
            if (entity instanceof EndCrystal crystal) crystal.time++;
            // What these move by is worked out when they tick, which a stand-in never does.
            if (entity instanceof Rabbit rabbit) {
                if (step <= 0.02f) rabbit.hopAnimationState.stop();
                else if (!rabbit.hopAnimationState.isStarted() || entity.tickCount % HOP_TICKS == 0) {
                    rabbit.hopAnimationState.start(entity.tickCount);
                }
            }
            if (entity instanceof Squid squid) {
                squid.oldTentacleAngle = squid.tentacleAngle;
                squid.tentacleAngle = (float) Math.abs(Math.sin(entity.tickCount * 0.12)) * 0.8f;
            }
            if (entity instanceof LivingEntity living) {
                // Shorter legs take more steps over the same ground.
                living.walkAnimation.update(Math.min(1, step * 4), 0.4f, Math.clamp(1 / companion.scale, 0.25f, 4));
            }
        } catch (Throwable e) {
            broken(companion, "the entity cannot be moved", e);
        }
    }

    /** Sits it down or puts it to sleep ({@code pose} "sit" or "sleep"), or lets it stand (null). */
    static void pose(Companion companion, Entity entity, String pose) {
        if (BROKEN.contains(companion)) return;
        try {
            boolean sit = "sit".equals(pose);
            if (entity instanceof Fox fox) {
                fox.setSitting(sit);
                fox.setSleeping("sleep".equals(pose));
            } else if (entity instanceof TamableAnimal animal) {
                // Wolves, cats and parrots only sit; their lying down needs ticks a stand-in does not get.
                animal.setInSittingPose(pose != null);
            }
        } catch (Throwable e) {
            broken(companion, "it cannot take the pose", e);
        }
    }

    /**
     * Starts the entity's own animation {@code next} and stops {@code previous}. Only public fields that are an
     * animation state can be named, whatever a server sends.
     */
    static void gesture(Companion companion, Entity entity, String previous, String next) {
        if (BROKEN.contains(companion)) return;
        try {
            AnimationState old = state(entity, previous);
            if (old != null) old.stop();
            AnimationState wanted = state(entity, next);
            if (wanted != null) wanted.start(entity.tickCount);
            else if (next != null) LOG.warn("Additum: {}: it has no animation {}", companion.id, next);
        } catch (Throwable e) {
            broken(companion, "the animation cannot be played", e);
        }
    }

    private static AnimationState state(Entity entity, String name) throws IllegalAccessException {
        if (name == null) return null;
        for (var field : entity.getClass().getFields()) {
            if (field.getType() == AnimationState.class && field.getName().equals(name + "AnimationState")) {
                return (AnimationState) field.get(entity);
            }
        }
        return null;
    }

    /**
     * Draws the look at the origin of {@code pose}, which is already placed, turned and scaled.
     *
     * @param standing true for a companion on the ground, false for one centred on its position
     */
    static void submit(SubmitCustomGeometryEvent event, Companion companion, Entity entity, PoseStack shared,
            int light, float partial, boolean standing) {
        if (BROKEN.contains(companion)) return;
        // A copy: a renderer of another mod that fails half way must not leave the shared stack unbalanced.
        PoseStack pose = new PoseStack();
        pose.last().set(shared.last());
        try {
            if (companion.entity != null) {
                if (entity == null) return;
                if (!standing) pose.translate(0, -entity.getBbHeight() / 2, 0);
                var dispatcher = Minecraft.getInstance().getEntityRenderDispatcher();
                EntityRenderState state = dispatcher.extractEntity(entity, partial);
                state.lightCoords = light;
                state.shadowRadius = 0;
                state.shadowPieces.clear();
                state.nameTag = null;
                state.displayFireAnimation = false;
                state.outlineColor = 0;
                dispatcher.submit(state, event.getLevelRenderState().cameraRenderState, 0, 0, 0, pose,
                        event.getSubmitNodeCollector());
            } else {
                Item item = item(companion.block);
                if (item == Items.AIR) {
                    broken(companion, companion.block + " has nothing to show", null);
                    return;
                }
                // The model of an item is centred.
                if (standing) pose.translate(0, 0.5f, 0);
                var state = new ItemStackRenderState();
                Minecraft.getInstance().getItemModelResolver().updateForTopItem(state, new ItemStack(item),
                        ItemDisplayContext.NONE, Minecraft.getInstance().level, null, 0);
                state.submit(pose, event.getSubmitNodeCollector(), light, OverlayTexture.NO_OVERLAY, 0);
            }
        } catch (Throwable e) {
            broken(companion, "it cannot be drawn", e);
        }
    }

    private static Item item(String id) {
        Identifier name = Identifier.parse(id);
        return BuiltInRegistries.BLOCK.getOptional(name).map(Block::asItem)
                .filter(found -> found != Items.AIR)
                .orElseGet(() -> BuiltInRegistries.ITEM.getOptional(name).orElse(Items.AIR));
    }

    private static void broken(Companion companion, String why, Throwable error) {
        BROKEN.add(companion);
        LOG.warn("Additum: {}: {}", companion.id, why, error);
    }
}
