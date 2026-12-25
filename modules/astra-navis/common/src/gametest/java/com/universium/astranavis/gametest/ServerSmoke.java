package com.universium.astranavis.gametest;

import com.universium.astranavis.AstraNavis;
import com.universium.astranavis.Content;
import com.universium.astranavis.client.ShipRenderer;
import com.universium.astranavis.ship.ShipEntity;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * One of two clients on a dedicated server, joined with {@code --quickPlayMultiplayer}, flying a ship of a few blocks.
 * The property {@code astranavis.role} says which: Pilot builds and flies it, Watcher stands and walks on its deck,
 * while it moves, in space and back home. The players have to be operators. Writes SMOKE PASSED or FAILED.
 */
public final class ServerSmoke {
    private static final Logger LOG = LoggerFactory.getLogger(AstraNavis.MOD_ID);
    private final String role;
    private int step;
    private int wait = 100;
    private int patience = 4800;
    private BlockPos helm = BlockPos.ZERO;
    private Vec3 local = Vec3.ZERO;
    private Vec3 left = Vec3.ZERO;
    private int blocks;
    private double tilt;

    public ServerSmoke(String role) {
        this.role = role;
    }

    /** To be run at the end of every client tick. */
    public void tick(Minecraft minecraft) {
        if (step < 0) {
            return;
        }
        if (--patience < 0) {
            finish(minecraft, "FAILED: stuck at step " + step);
            return;
        }
        if (wait > 0) {
            wait--;
            return;
        }
        try {
            if (step == 0) {
                minecraft.options.pauseOnLostFocus = false;
                minecraft.options.getSoundSourceOptionInstance(SoundSource.MASTER).set(0.0);
                if (minecraft.player != null && minecraft.level != null && minecraft.gui.screen() == null) {
                    next(100);
                }
                return;
            }
            check(minecraft.player != null && minecraft.level != null, "still connected");
            switch (role) {
                case "Pilot" -> pilot(minecraft);
                default -> watcher(minecraft);
            }
        } catch (Throwable e) {
            LOG.error("Smoke step " + step, e);
            finish(minecraft, "FAILED: " + e);
        }
    }

    private void next(int pause) {
        LOG.info("Smoke {}: step {} done", role, step);
        step++;
        wait = pause;
        patience = 4800;
    }

    private void finish(Minecraft minecraft, String result) {
        step = -1;
        LOG.info("SMOKE {}", result);
        minecraft.stop();
    }

    private static void check(boolean condition, String what) {
        if (!condition) {
            throw new IllegalStateException(what);
        }
    }

    private static List<ShipEntity> ships(Minecraft minecraft) {
        List<ShipEntity> found = new ArrayList<>();
        for (var entity : minecraft.level.entitiesForRendering()) {
            if (entity instanceof ShipEntity ship && !ship.parts().isEmpty()) {
                found.add(ship);
            }
        }
        return found;
    }

    private static ShipEntity ship(Minecraft minecraft) {
        List<ShipEntity> found = ships(minecraft);
        return found.isEmpty() ? null : found.get(0);
    }

    private static boolean present(Minecraft minecraft, String name) {
        return minecraft.getConnection().getOnlinePlayers().stream()
                .anyMatch(info -> info.getProfile().name().equals(name));
    }

    private static void command(Minecraft minecraft, String command) {
        minecraft.player.connection.sendCommand(command);
    }

    private static void teleport(Minecraft minecraft, Vec3 to) {
        command(minecraft, "tp @s " + to.x + " " + to.y + " " + to.z);
    }

    private static void block(Minecraft minecraft, BlockPos pos, String state) {
        command(minecraft, "setblock " + pos.getX() + " " + pos.getY() + " " + pos.getZ() + " " + state);
    }

    private static void module(Minecraft minecraft, BlockPos pos, String name, Direction facing) {
        block(minecraft, pos, "astranavis:" + name + "[facing=" + facing.getSerializedName() + "]");
    }

    private static void deck(Minecraft minecraft, BlockPos helm) {
        // One command for the floor: a server kicks who sends dozens at once.
        BlockPos from = helm.offset(-2, -1, -3);
        BlockPos to = helm.offset(2, -1, 3);
        command(minecraft, "fill " + from.getX() + " " + from.getY() + " " + from.getZ() + " " + to.getX() + " "
                + to.getY() + " " + to.getZ() + " minecraft:oak_planks");
        module(minecraft, helm, "helm", Direction.SOUTH);
        module(minecraft, helm.offset(1, 0, 0), "reactor", Direction.UP);
        module(minecraft, helm.offset(-1, 0, 0), "lift", Direction.UP);
        module(minecraft, helm.offset(0, 0, -3), "engine", Direction.SOUTH);
        // Not for flying: it is what takes the ship to another dimension.
        module(minecraft, helm.offset(2, 0, 3), "travel_drive", Direction.UP);
    }

    private static void press(Minecraft minecraft, BlockPos at) {
        minecraft.gameMode.useItemOn(minecraft.player, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(at), Direction.NORTH, at, false));
    }

    private static void sit(Minecraft minecraft, ShipEntity ship) {
        minecraft.gameMode.interact(minecraft.player, ship, new EntityHitResult(ship), InteractionHand.MAIN_HAND);
    }

    private static void climbAndTurn(Minecraft minecraft, boolean on) {
        minecraft.options.keyUp.setDown(on);
        minecraft.options.keyJump.setDown(on);
        minecraft.options.keyLeft.setDown(on);
    }

    private static void drive(Minecraft minecraft, boolean on) {
        minecraft.options.keyJump.setDown(on);
        minecraft.options.keySprint.setDown(on);
    }

    private void pilot(Minecraft minecraft) {
        switch (step) {
            case 1 -> {
                command(minecraft, "gamemode creative");
                helm = minecraft.player.blockPosition().offset(0, 8, 10);
                deck(minecraft, helm);
                teleport(minecraft, Vec3.atBottomCenterOf(helm.offset(0, 1, -2)));
                minecraft.player.getAbilities().flying = true;
                next(60);
            }
            case 2 -> {
                minecraft.player.getAbilities().flying = true;
                minecraft.player.onUpdateAbilities();
                press(minecraft, helm);
                next(60);
            }
            case 3 -> {
                check(ship(minecraft) != null, "using the helm made a ship");
                minecraft.player.getAbilities().flying = false;
                minecraft.player.onUpdateAbilities();
                sit(minecraft, ship(minecraft));
                next(40);
            }
            case 4 -> {
                check(minecraft.player.getVehicle() instanceof ShipEntity, "using the ship seats the player");
                if (present(minecraft, "Watcher")) {
                    // Until the other one stands on the deck.
                    next(400);
                }
            }
            case 5 -> {
                climbAndTurn(minecraft, true);
                next(120);
            }
            case 6 -> {
                climbAndTurn(minecraft, false);
                // The other one walks meanwhile.
                next(600);
            }
            case 7 -> {
                drive(minecraft, true);
                if (minecraft.level.dimension() == Content.SPACE) {
                    drive(minecraft, false);
                    next(200);
                }
            }
            case 8 -> {
                check(minecraft.player.getVehicle() instanceof ShipEntity, "still at the helm in space");
                check(ship(minecraft) != null, "the client has the ship in space");
                next(600);
            }
            case 9 -> {
                if (minecraft.level.dimension() == Content.SPACE) {
                    drive(minecraft, true);
                    return;
                }
                drive(minecraft, false);
                if (minecraft.player.getVehicle() instanceof ShipEntity && ship(minecraft) != null) {
                    next(600);
                }
            }
            default -> finish(minecraft, "PASSED");
        }
    }

    private void watcher(Minecraft minecraft) {
        switch (step) {
            case 1 -> {
                if (ship(minecraft) == null) {
                    command(minecraft, "gamemode creative");
                    command(minecraft, "tp @s @a[name=Pilot,limit=1]");
                    wait = 40;
                    return;
                }
                check(ship(minecraft).parts().size() == 40, "told the blocks: " + ship(minecraft).parts().size());
                check(ShipRenderer.drawn > 0, "they were drawn");
                board(minecraft);
                next(100);
            }
            case 2 -> {
                local = onDeck(minecraft);
                check(minecraft.player.onGround() && Math.abs(local.y) < 0.2, "stands on the deck: " + local);
                left = ship(minecraft).position();
                next(0);
            }
            case 3 -> {
                // Ahead, not only up: that takes the engine.
                if (ship(minecraft).position().multiply(1, 0, 1).distanceTo(left.multiply(1, 0, 1)) > 5) {
                    next(200);
                }
                tilt = Math.max(tilt, Math.toDegrees(ship(minecraft).turning()
                        .transform(new org.joml.Vector3f(0, 1, 0)).angle(new org.joml.Vector3f(0, 1, 0))));
            }
            case 4 -> {
                Vec3 now = onDeck(minecraft);
                LOG.info("Smoke: deck tilted up to {} degrees on the way", tilt);
                check(minecraft.player.onGround() && now.distanceTo(local) < 0.8,
                        "carried by the moving ship: " + local + " then " + now);
                walk(minecraft, now);
                next(8);
            }
            case 5 -> {
                walked(minecraft, "over the overworld");
                next(0);
            }
            case 6 -> {
                if (minecraft.level.dimension() == Content.SPACE && ship(minecraft) != null) {
                    next(100);
                }
            }
            case 7 -> {
                // No air and no warmth in space: the bubbles go down and frost comes over, as the HUD shows them.
                check(minecraft.player.getAirSupply() < minecraft.player.getMaxAirSupply(),
                        "air runs out: " + minecraft.player.getAirSupply());
                check(minecraft.player.getTicksFrozen() > 0, "freezing: " + minecraft.player.getTicksFrozen());
                LOG.info("Smoke: in space, air {} and frost {}", minecraft.player.getAirSupply(),
                        minecraft.player.getTicksFrozen());
                // Not survival any more, or the cold would get them before the trip is over.
                command(minecraft, "gamemode creative");
                Vec3 now = onDeck(minecraft);
                check(minecraft.player.onGround() && now.distanceTo(local) < 2, "came to space on the deck: " + now);
                walk(minecraft, now);
                next(8);
            }
            case 8 -> {
                walked(minecraft, "in space");
                next(0);
            }
            case 9 -> {
                if (minecraft.level.dimension() != Content.SPACE && ship(minecraft) != null) {
                    next(100);
                }
            }
            case 10 -> {
                Vec3 now = onDeck(minecraft);
                check(minecraft.player.onGround() && now.distanceTo(local) < 2, "came home on the deck: " + now);
                walk(minecraft, now);
                next(8);
            }
            case 11 -> {
                walked(minecraft, "back home");
                check(minecraft.player.getHealth() == minecraft.player.getMaxHealth(), "no harm done");
                next(20);
            }
            default -> finish(minecraft, "PASSED");
        }
    }

    /** Onto the middle of the deck, in survival, where falling hurts and nobody flies. */
    private static void board(Minecraft minecraft) {
        ShipEntity ship = ship(minecraft);
        command(minecraft, "gamemode survival");
        teleport(minecraft, ship.toWorld(new Vec3(1.5, 0.05, -1.5), ship.position(), ship.turning()));
    }

    private static Vec3 onDeck(Minecraft minecraft) {
        return ship(minecraft).toShip(minecraft.player.position());
    }

    /** Starts walking along the ship, towards whichever end is farther. */
    private void walk(Minecraft minecraft, Vec3 from) {
        local = from;
        ShipEntity ship = ship(minecraft);
        Vec3 ahead = ship.toWorld(new Vec3(from.x, 0, from.z < 0 ? 8 : -8), ship.position(), ship.turning());
        minecraft.player.setYRot((float) Math.toDegrees(Math.atan2(-(ahead.x - minecraft.player.getX()),
                ahead.z - minecraft.player.getZ())));
        minecraft.options.keyUp.setDown(true);
    }

    private void walked(Minecraft minecraft, String where) {
        minecraft.options.keyUp.setDown(false);
        Vec3 now = onDeck(minecraft);
        check(minecraft.player.onGround() && Math.abs(now.y) < 0.2 && now.distanceTo(local) > 0.3,
                "walks " + where + ": " + local + " then " + now);
        LOG.info("Smoke: walked {} from {} to {}", where, local, now);
        local = now;
    }
}
