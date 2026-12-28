package com.universium.additum;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;
import org.joml.Matrix4f;

/** Draws companions. They are purely visual: no entity exists, and each client moves them itself. */
final class CompanionRenderer {
    /** Where one follower is now and was a tick ago. */
    private static final class Follower {
        Vec3 position;
        Vec3 previous;
        float yaw;
        float previousYaw;
        /** Phase of the hop, and how strong it currently is. */
        float step;
        float moving;
        PetAnimator animator;
        /** The definition it was made for. */
        Companion companion;
        /** The stand-in of an entity look. */
        Entity dummy;
        final PetVoice voice = new PetVoice();
        final Gestures gestures = new Gestures();
        String gesture;
        /** Set while it was told to wait. */
        Stay stay;
        /** The frame table the animator was made for; other definitions bring another one. */
        Map<String, int[]> clips;
    }

    private static final Map<String, Follower> FOLLOWERS = new HashMap<>();
    private static ClientLevel level;

    static void tick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level != level) {
            FOLLOWERS.clear();
            PetState.forget();
            Lights.forget();
            level = minecraft.level;
        }
        if (level == null || minecraft.isPaused()) return;
        Particles.nextTick();
        for (Companion companion : Definitions.client().companions) {
            boolean follows = companion.type.equals("follow");
            for (AbstractClientPlayer player : level.players()) {
                String key = key(player.getUUID(), companion);
                if (!visible(player, companion)) {
                    FOLLOWERS.remove(key);
                    continue;
                }
                Follower follower = FOLLOWERS.get(key);
                boolean fresh = follower == null || follower.companion != companion;
                if (fresh) {
                    follower = spawn(player, companion);
                    FOLLOWERS.put(key, follower);
                }
                Map<String, int[]> clips = companion.model == null && companion.animations != null
                        ? PetAnimator.POSES : Definitions.client().clips.get(companion.id);
                if (follower.clips != clips) {
                    follower.clips = clips;
                    follower.animator = clips == null ? null : new PetAnimator(companion.animations, clips);
                }
                if (follows) {
                    follower.stay = stay(player, companion);
                    if (follower.stay == null) {
                        move(follower, player, companion.follow,
                                Definitions.client().reach.getOrDefault(companion.id, 0.3f));
                    } else {
                        wait(follower, follower.stay);
                    }
                } else {
                    follower.previous = follower.position;
                    follower.position = player.position()
                            .add(offset(companion.orbit, level.getGameTime() % 1_000_000L / 20.0));
                }
                if (!here(follower.stay)) continue;
                float step = fresh ? 0
                        : (float) Math.hypot(follower.position.x - follower.previous.x,
                                follower.position.z - follower.previous.z);
                if (follower.dummy != null) {
                    Looks.tick(companion, follower.dummy, follower.position, step, fresh);
                    if (follower.animator != null && companion.model == null) {
                        Looks.pose(companion, follower.dummy, follower.animator.clip());
                    }
                    String next = follower.gestures.tick(companion.gestures, follows && step > 0.02f);
                    if (!java.util.Objects.equals(next, follower.gesture)) {
                        Looks.gesture(companion, follower.dummy, follower.gesture, next);
                        follower.gesture = next;
                    }
                }
                speak(follower, follows ? step : 0);
                if (!inTheEyes(player, companion)) Particles.emit(companion.particles,
                        follows ? follower.position.add(0, companion.follow.hover, 0) : follower.position,
                        (follows ? follower.yaw
                                : level.getGameTime() % 1_000_000L / 20.0 * companion.orbit.spin) + companion.yaw,
                        !follows || step > 0.02f);
                // Orbits are too quick to carry a light of their own; theirs is at the player.
                Lights.want(level, follows ? follower.position.add(0, 0.5, 0) : player.getEyePosition(),
                        companion.light);
            }
        }
        for (AbstractClientPlayer player : level.players()) {
            if (player.isSpectator() || player.isInvisible()) continue;
            for (var slot : net.minecraft.world.entity.EquipmentSlot.values()) {
                if (!slot.isArmor()) continue;
                var def = GenericItem.definition(Definitions.client(), player.getItemBySlot(slot));
                if (def == null || def.piece() == null) continue;
                Lights.want(level, player.getEyePosition(), def.piece().light);
                Particles.worn(player, slot, def.piece().particles);
            }
        }
        Lights.apply(level);
    }

    private static void speak(Follower follower, float step) {
        Companion companion = follower.companion;
        if (companion.sounds.isEmpty()) return;
        PetAnimator animator = follower.animator;
        for (String key : follower.voice.tick(companion.sounds,
                animator == null || animator.clip() == null ? follower.gesture : animator.clip(), step,
                follower.stay != null || animator != null && animator.down())) {
            Companion.Sound sound = companion.sounds.get(key);
            Vec3 at = follower.position;
            level.playLocalSound(at.x, at.y, at.z, PetSounds.event(sound), SoundSource.NEUTRAL, sound.volume,
                    sound.pitch, false);
        }
    }

    private static Follower spawn(AbstractClientPlayer player, Companion companion) {
        Follower follower = new Follower();
        follower.companion = companion;
        double back = Math.toRadians(player.getYRot());
        follower.position = player.position().add(Math.sin(back) * companion.follow.distance, 0,
                -Math.cos(back) * companion.follow.distance);
        if (!companion.type.equals("follow")) {
            follower.position = player.position()
                    .add(offset(companion.orbit, level.getGameTime() % 1_000_000L / 20.0));
        }
        follower.previous = follower.position;
        follower.yaw = follower.previousYaw = -player.getYRot();
        follower.dummy = Looks.create(companion, level);
        if (follower.dummy != null) {
            Definitions.client().reach.put(companion.id,
                    Math.min(1.0f, follower.dummy.getBbWidth() * companion.scale / 2));
            Definitions.client().height.put(companion.id, follower.dummy.getBbHeight() * companion.scale);
        }
        return follower;
    }

    private static Vec3 offset(Companion.Orbit orbit, double seconds) {
        double[] at = orbit.at(seconds);
        return new Vec3(at[0], at[1], at[2]);
    }

    /** The wait order on the item of a companion; others' items are only known while held. */
    private static Stay stay(AbstractClientPlayer player, Companion companion) {
        if (!companion.needsItem()) return null;
        PetState.Pet told = player == Minecraft.getInstance().player ? null
                : PetState.of(player.getUUID(), companion.id);
        if (told != null) return told.stay();
        ItemStack stack = player == Minecraft.getInstance().player ? GenericItem.find(player, companion)
                : GenericItem.active(player.getMainHandItem(), companion) ? player.getMainHandItem()
                : player.getOffhandItem();
        return stack.get(AdditumMod.STAY.get());
    }

    private static boolean here(Stay stay) {
        return stay == null || stay.dimension().equals(level.dimension().identifier().toString())
                && Double.isFinite(stay.x() + stay.y() + stay.z() + stay.yaw());
    }

    private static void wait(Follower follower, Stay stay) {
        follower.position = follower.previous = new Vec3(stay.x(), stay.y(), stay.z());
        follower.yaw = follower.previousYaw = stay.yaw();
        follower.moving = 0;
        if (follower.animator != null) follower.animator.waitTick(stay.pose());
    }

    /** Ticks left before another click on a pet counts, so that holding the button does not flip it. */
    private static long commandedAt;

    /**
     * Right click on a pet does what its "click" or "sneak_click" says; without them the owner tells it to stay or to
     * follow, and with sneak changes the pose it waits in.
     */
    static void interact(InputEvent.InteractionKeyMappingTriggered event) {
        Minecraft minecraft = Minecraft.getInstance();
        var player = minecraft.player;
        if (!event.isUseItem() || player == null || level == null || player.isSpectator()) return;
        var connection = minecraft.getConnection();
        if (connection == null || !connection.hasChannel(PetCommand.TYPE)) return;
        Vec3 eye = player.getEyePosition();
        Vec3 end = eye.add(player.getViewVector(1).scale(4.5));
        // Anything the crosshair is on in front of the pet wins.
        double nearest = minecraft.hitResult == null || minecraft.hitResult.getType() == HitResult.Type.MISS
                ? Double.MAX_VALUE : minecraft.hitResult.getLocation().distanceToSqr(eye) + 0.25;
        Companion aimed = null;
        Follower pet = null;
        AbstractClientPlayer keeper = null;
        String order = null;
        String held = Modifiers.held(player);
        boolean sneak = player.isShiftKeyDown();
        boolean empty = player.getMainHandItem().isEmpty() && connection.hasChannel(PetClick.TYPE);
        for (AbstractClientPlayer owner : level.players()) {
            boolean own = owner == player;
            for (Companion companion : Definitions.client().companions) {
                if (!companion.type.equals("follow") || !companion.needsItem()) continue;
                Companion.Click does = companion.onClick(held);
                String wanted;
                if (does.reward() && empty && (own || does.anyone)) wanted = "reward";
                // With something in hand, a pet that gives a reward can still be told what to do.
                else if (does.reward()) wanted = own ? sneak ? "pose" : "stay" : null;
                else wanted = own && !does.action.equals("none") ? does.action : null;
                if (wanted == null) continue;
                Follower follower = FOLLOWERS.get(key(owner.getUUID(), companion));
                if (follower == null || !here(follower.stay)) continue;
                double half = Math.max(0.25, Definitions.client().reach.getOrDefault(companion.id, 0.3f));
                double tall = Math.max(0.4, Definitions.client().height.getOrDefault(companion.id, 0.6f));
                Vec3 at = follower.position.add(0, companion.follow.hover, 0);
                var box = new AABB(at.x - half, at.y, at.z - half, at.x + half, at.y + tall, at.z + half);
                var hit = box.clip(eye, end);
                if (hit.isPresent() && hit.get().distanceToSqr(eye) < nearest) {
                    nearest = hit.get().distanceToSqr(eye);
                    aimed = companion;
                    pet = follower;
                    keeper = owner;
                    order = wanted;
                }
            }
        }
        if (aimed == null) return;
        event.setCanceled(true);
        long now = level.getGameTime();
        boolean repeat = now >= commandedAt && now - commandedAt < 8;
        commandedAt = now;
        if (repeat) {
            event.setSwingHand(false);
            return;
        }
        event.setSwingHand(true);
        if (order.equals("reward")) {
            ClientPacketDistributor.sendToServer(new PetClick(keeper.getUUID(), aimed.id, held));
            return;
        }
        boolean stay = pet.stay == null;
        int pose = -1;
        if (order.equals("pose") && pet.animator != null && !aimed.animations.rest.isEmpty()) {
            stay = true;
            pose = (pet.animator.stage() + 1) % aimed.animations.rest.size();
        }
        // A new order leaves it where it is; changing the pose keeps the spot.
        Vec3 spot = pet.position;
        ClientPacketDistributor.sendToServer(
                new PetCommand(aimed.id, stay, pose, spot.x, spot.y, spot.z, pet.yaw));
    }

    private static void move(Follower follower, AbstractClientPlayer player, Companion.Follow settings,
            double half) {
        follower.previous = follower.position;
        follower.previousYaw = follower.yaw;
        Vec3 target = player.position();
        double dx = target.x - follower.position.x;
        double dz = target.z - follower.position.z;
        double distance = Math.sqrt(dx * dx + dz * dz);
        if (distance > settings.teleport || Math.abs(target.y - follower.position.y) > settings.teleport) {
            follower.position = follower.previous = target;
            return;
        }
        // A resting pet only gets up once the player is clearly leaving.
        double reach = settings.distance + (follower.animator != null && follower.animator.down() ? 0.7 : 0);
        double step = distance > reach ? Math.min(settings.speed, (distance - settings.distance) * 0.25) : 0;
        boolean wantsToMove = step > 0.02;
        if (follower.animator != null && follower.animator.down()) step = 0;
        Vec3 at = follower.position;
        Gait.Position next = Gait.advance(new Gait.Position(at.x, at.y, at.z), distance > 0 ? dx / distance : 0,
                distance > 0 ? dz / distance : 0, step, half, (x, z, from) -> ground(player, x, z, from), target.y);
        // Climbing in front of a ledge covers no ground yet.
        step = Math.hypot(next.x() - at.x, next.z() - at.z);
        follower.position = new Vec3(next.x(), next.y(), next.z());

        boolean walking = step > 0.02;
        if (follower.animator != null) follower.animator.tick(wantsToMove, (float) step);
        follower.moving += ((walking ? 1 : 0) - follower.moving) * 0.3f;
        follower.step += (float) step * 4.0f;
        // Face where it is going, or the player when standing still (glTF models look towards +Z).
        float wanted = (float) Math.toDegrees(Math.atan2(dx, dz));
        float turn = ((wanted - follower.yaw) % 360 + 540) % 360 - 180;
        follower.yaw += turn * 0.35f;
    }

    /** Height of the floor at a spot, looking down; NaN if there is none within reach. */
    private static double ground(AbstractClientPlayer player, double x, double z, double from) {
        HitResult hit = player.level().clip(new ClipContext(new Vec3(x, from, z), new Vec3(x, from - 6, z),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        return hit.getType() == HitResult.Type.BLOCK ? hit.getLocation().y : Double.NaN;
    }

    static void submit(SubmitCustomGeometryEvent event) {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel world = minecraft.level;
        if (world == null) return;
        float partial = minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        Vec3 camera = event.getLevelRenderState().cameraRenderState.pos;
        double seconds = (world.getGameTime() % 1_000_000L + partial) / 20.0;
        for (Companion companion : Definitions.client().companions) {
            String mesh = companion.model == null ? null : "companion_" + companion.id;
            if (mesh != null && !Gltf.ready(mesh)) continue;
            for (AbstractClientPlayer player : world.players()) {
                if (!visible(player, companion) || inTheEyes(player, companion)) continue;
                Follower follower = FOLLOWERS.get(key(player.getUUID(), companion));
                Vec3 position;
                float yaw;
                int scene = 0;
                boolean follows = companion.type.equals("follow");
                if (!follows) {
                    position = player.getPosition(partial).add(offset(companion.orbit, seconds));
                    yaw = (float) (seconds * companion.orbit.spin % 360);
                } else {
                    if (follower == null || !here(follower.stay)) continue;
                    // An animated pet brings its own gait, and so do the legs of an entity.
                    double hop = follower.animator != null || follower.dummy instanceof LivingEntity ? 0
                            : Math.abs(Math.sin(follower.step)) * companion.follow.hop * follower.moving;
                    // Only with the table of the model that is loaded now.
                    if (follower.animator != null && follower.clips == Definitions.client().clips.get(companion.id)) {
                        scene = follower.animator.scene();
                    }
                    position = follower.previous.lerp(follower.position, partial)
                            .add(0, hop + companion.follow.lift(seconds), 0);
                    yaw = follower.previousYaw + (follower.yaw - follower.previousYaw) * partial;
                }
                PoseStack pose = event.getPoseStack();
                pose.pushPose();
                pose.translate(position.x - camera.x, position.y - camera.y, position.z - camera.z);
                pose.mulPose(new Matrix4f().rotationY((float) Math.toRadians(yaw + companion.yaw)));
                if (!follows) {
                    // Around its own middle, which is where a flying object is drawn.
                    pose.mulPose(new Matrix4f()
                            .rotationX((float) Math.toRadians(seconds * companion.orbit.spin_x % 360))
                            .rotateZ((float) Math.toRadians(seconds * companion.orbit.spin_z % 360)));
                }
                pose.scale(companion.scale, companion.scale, companion.scale);
                int light = companion.glow != null && companion.glow.bright ? LightCoordsUtil.FULL_BRIGHT
                        : LightCoordsUtil.getLightCoords(world,
                                BlockPos.containing(position.x, position.y + 0.3, position.z));
                if (mesh != null) {
                    Gltf.submit(mesh, scene, pose, event.getSubmitNodeCollector(), light,
                            net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY);
                } else if (companion.entity != null || companion.block != null) {
                    Looks.submit(event.getSubmitNodeCollector(), event.getLevelRenderState().cameraRenderState, companion,
                            follower == null ? null : follower.dummy, pose, light, partial,
                            follows);
                }
                pose.popPose();
                if (companion.glow != null) {
                    // An orbiting thing is centred on its position, a following one stands on it.
                    double up = follows
                            ? Definitions.client().height.getOrDefault(companion.id, companion.scale) / 2 : 0;
                    Halo.submit(event.getSubmitNodeCollector(), event.getLevelRenderState().cameraRenderState,
                            event.getPoseStack(), companion.glow, position.subtract(camera).add(0, up, 0), seconds);
                }
            }
        }
    }

    /** Whether it is hidden from the one looking through the eyes of its owner. */
    private static boolean inTheEyes(AbstractClientPlayer player, Companion companion) {
        Minecraft minecraft = Minecraft.getInstance();
        return !companion.first_person && player == minecraft.player
                && minecraft.options.getCameraType().isFirstPerson();
    }

    private static boolean visible(AbstractClientPlayer player, Companion companion) {
        if (player.isSpectator() || player.isInvisible()) return false;
        if (!companion.needsItem()) return true;
        Predicate<ItemStack> own = stack -> GenericItem.active(stack, companion);
        if (own.test(player.getMainHandItem()) || own.test(player.getOffhandItem())) return true;
        // Only the local player's inventory is known to the client; about others the server tells.
        if (player != Minecraft.getInstance().player) return PetState.of(player.getUUID(), companion.id) != null;
        return companion.show.equals("inventory") && player.getInventory().contains(own);
    }

    private static String key(UUID player, Companion companion) {
        return player + "/" + companion.id;
    }
}
