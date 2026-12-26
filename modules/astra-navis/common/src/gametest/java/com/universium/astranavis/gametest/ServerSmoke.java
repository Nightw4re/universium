package com.universium.astranavis.gametest;

import com.universium.astranavis.AstraNavis;
import com.universium.astranavis.Content;
import com.universium.astranavis.client.Keys;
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
import org.lwjgl.sdl.SDLVideo;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * One of two clients on a dedicated server, joined with {@code --quickPlayMultiplayer}, flying a ship of a few blocks.
 * The property {@code astranavis.role} says which: Pilot builds and flies it, Watcher stands and walks on its deck,
 * while it moves, in space and back home. Big instead joins a server whose world already holds a large ship, takes its
 * helm and flies it; {@code astranavis.ship} says where, as {@code x y z}. The players have to be operators. Writes
 * SMOKE PASSED or FAILED. Captain and one Guest, who leaves and joins again under five roles, try that a player who
 * comes back finds themselves aboard: Board, Rejoin while the ship flies, Sit, Seat, and Wreck once it is set down.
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
    private int sampled;
    private int grounded;
    private boolean hidden;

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
        // As in ClientSmoke: whoever works at the machine keeps their mouse.
        if (!hidden) {
            hidden = SDLVideo.SDL_HideWindow(minecraft.getWindow().handle());
        }
        ClientSmoke.unfocus(minecraft);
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
                case "Big" -> big(minecraft);
                case "Captain" -> captain(minecraft);
                case "Board", "Rejoin", "Sit", "Seat", "Wreck" -> guest(minecraft);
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

    /** The ship with the cannon is the one that flies, the other one is its target. */
    private static ShipEntity ship(Minecraft minecraft, boolean armed) {
        for (ShipEntity ship : ships(minecraft)) {
            boolean cannon = ship.parts().stream().anyMatch(part -> BuiltInRegistries.BLOCK
                    .getKey(part.state().getBlock()).getPath().equals("cannon"));
            if (cannon == armed) {
                return ship;
            }
        }
        return null;
    }

    private static ShipEntity ship(Minecraft minecraft) {
        ShipEntity armed = ship(minecraft, true);
        // A ship without a cannon, when that is all there is.
        return armed != null ? armed : ship(minecraft, false);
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
        module(minecraft, helm.offset(0, -1, 0), "engine", Direction.UP);
        module(minecraft, helm.offset(-1, 0, -3), "engine", Direction.SOUTH);
        module(minecraft, helm.offset(1, 0, -3), "engine", Direction.SOUTH);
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
        Keys.travel.setDown(on);
    }

    private void pilot(Minecraft minecraft) {
        switch (step) {
            case 1 -> {
                command(minecraft, "gamemode creative");
                helm = minecraft.player.blockPosition().offset(0, 8, 10);
                deck(minecraft, helm);
                module(minecraft, helm.offset(0, 0, -3), "engine", Direction.SOUTH);
                module(minecraft, helm.above(), "cannon", Direction.SOUTH);
                BlockPos store = helm.offset(-1, 0, 0);
                block(minecraft, store, "astranavis:ammunition_store");
                command(minecraft, "item replace block " + store.getX() + " " + store.getY() + " " + store.getZ()
                        + " container.0 with minecraft:firework_rocket 64");
                // Not for flying: it is what takes the ship to another dimension.
                module(minecraft, helm.offset(2, 0, 3), "travel_drive", Direction.UP);
                // Ahead of the cannon, a second ship with a wall to hit.
                BlockPos other = helm.offset(0, -1, 20);
                deck(minecraft, other);
                for (int y = 0; y < 4; y++) {
                    block(minecraft, other.offset(0, y, -2), "minecraft:oak_planks");
                }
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
                teleport(minecraft, Vec3.atBottomCenterOf(helm.offset(2, 0, 19)));
                next(40);
            }
            case 4 -> {
                press(minecraft, helm.offset(0, -1, 20));
                next(60);
            }
            case 5 -> {
                check(ships(minecraft).size() == 2, "both ships assembled: " + ships(minecraft).size());
                teleport(minecraft, Vec3.atBottomCenterOf(helm.offset(0, 1, -2)));
                next(40);
            }
            case 6 -> {
                minecraft.player.getAbilities().flying = false;
                minecraft.player.onUpdateAbilities();
                sit(minecraft, ship(minecraft));
                next(40);
            }
            case 7 -> {
                check(minecraft.player.getVehicle() instanceof ShipEntity, "using the ship seats the player");
                if (present(minecraft, "Watcher")) {
                    blocks = ship(minecraft, false).parts().size();
                    // Until the other one stands on the deck.
                    next(400);
                }
            }
            case 8 -> {
                Keys.fire.setDown(true);
                if (ship(minecraft, false).parts().size() < blocks) {
                    Keys.fire.setDown(false);
                    LOG.info("Smoke: shot off, {} of {} left", ship(minecraft, false).parts().size(), blocks);
                    next(100);
                }
            }
            case 9 -> {
                climbAndTurn(minecraft, true);
                next(120);
            }
            case 10 -> {
                climbAndTurn(minecraft, false);
                // The other one walks meanwhile.
                next(600);
            }
            case 11 -> {
                drive(minecraft, true);
                if (minecraft.level.dimension() == Content.SPACE) {
                    drive(minecraft, false);
                    next(200);
                }
            }
            case 12 -> {
                check(minecraft.player.getVehicle() instanceof ShipEntity, "still at the helm in space");
                check(ship(minecraft) != null, "the client has the ship in space");
                next(600);
            }
            case 13 -> {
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
                if (ships(minecraft).size() < 2) {
                    command(minecraft, "gamemode creative");
                    command(minecraft, "tp @s @a[name=Pilot,limit=1]");
                    wait = 40;
                    return;
                }
                check(ship(minecraft).parts().size() == 43, "told the blocks: " + ship(minecraft).parts().size());
                check(ShipRenderer.drawn > 0, "they were drawn");
                blocks = ship(minecraft, false).parts().size();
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
                if (ship(minecraft, false).parts().size() < blocks) {
                    LOG.info("Smoke: sees the block gone, {} of {} left", ship(minecraft, false).parts().size(), blocks);
                    left = ship(minecraft).position();
                    next(0);
                }
            }
            case 4 -> {
                // Ahead, not only up: that takes the engine.
                if (ship(minecraft).position().multiply(1, 0, 1).distanceTo(left.multiply(1, 0, 1)) > 5) {
                    next(200);
                }
                tilt = Math.max(tilt, Math.toDegrees(ship(minecraft).turning()
                        .transform(new org.joml.Vector3f(0, 1, 0)).angle(new org.joml.Vector3f(0, 1, 0))));
            }
            case 5 -> {
                Vec3 now = onDeck(minecraft);
                LOG.info("Smoke: deck tilted up to {} degrees on the way", tilt);
                check(minecraft.player.onGround() && now.distanceTo(local) < 0.8,
                        "carried by the moving ship: " + local + " then " + now);
                walk(minecraft, now);
                next(8);
            }
            case 6 -> {
                walked(minecraft, "over the overworld");
                next(0);
            }
            case 7 -> {
                if (minecraft.level.dimension() == Content.SPACE && ship(minecraft) != null) {
                    next(100);
                }
            }
            case 8 -> {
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
            case 9 -> {
                walked(minecraft, "in space");
                next(0);
            }
            case 10 -> {
                if (minecraft.level.dimension() != Content.SPACE && ship(minecraft) != null) {
                    next(100);
                }
            }
            case 11 -> {
                Vec3 now = onDeck(minecraft);
                check(minecraft.player.onGround() && now.distanceTo(local) < 2, "came home on the deck: " + now);
                walk(minecraft, now);
                next(8);
            }
            case 12 -> {
                walked(minecraft, "back home");
                check(minecraft.player.getHealth() == minecraft.player.getMaxHealth(), "no harm done");
                next(20);
            }
            default -> finish(minecraft, "PASSED");
        }
    }

    /** An open hull of some 3,000 blocks, with engines enough under its floor and astern. */
    private static void largeShip(Minecraft minecraft, BlockPos helm) {
        fill(minecraft, helm, -15, -1, -31, 15, -1, 31, "minecraft:oak_planks");
        for (int side : new int[] {-15, 15}) {
            fill(minecraft, helm, side, 0, -31, side, 5, 31, "minecraft:oak_planks");
        }
        for (int end : new int[] {-31, 31}) {
            fill(minecraft, helm, -15, 0, end, 15, 5, end, "minecraft:oak_planks");
        }
        fill(minecraft, helm, -4, -2, -8, 4, -2, 8, "astranavis:engine[facing=up]");
        fill(minecraft, helm, -8, 0, -30, 8, 0, -30, "astranavis:engine[facing=south]");
        module(minecraft, helm, "helm", Direction.SOUTH);
        module(minecraft, helm.offset(1, 0, 0), "creative_reactor", Direction.UP);
    }

    private static void fill(Minecraft minecraft, BlockPos at, int x, int y, int z, int toX, int toY, int toZ,
                             String state) {
        command(minecraft, "fill " + (at.getX() + x) + " " + (at.getY() + y) + " " + (at.getZ() + z) + " "
                + (at.getX() + toX) + " " + (at.getY() + toY) + " " + (at.getZ() + toZ) + " " + state);
    }

    private void captain(Minecraft minecraft) {
        boolean guest = present(minecraft, "Guest");
        switch (step) {
            case 1 -> {
                command(minecraft, "gamemode creative");
                helm = minecraft.player.blockPosition().offset(0, 8, 10);
                deck(minecraft, helm);
                module(minecraft, helm.offset(0, 0, -3), "engine", Direction.SOUTH);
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
                sit(minecraft, ship(minecraft));
                next(40);
            }
            case 4 -> {
                check(minecraft.player.getVehicle() instanceof ShipEntity, "seated");
                if (guest) {
                    next(0);
                }
            }
            case 5, 9, 11 -> {
                if (!guest) {
                    next(0);
                }
            }
            case 6 -> {
                // Circles while the guest is away, and on while they come back.
                climbAndTurn(minecraft, true);
                if (guest) {
                    next(300);
                }
            }
            case 7 -> {
                climbAndTurn(minecraft, true);
                if (!guest) {
                    climbAndTurn(minecraft, false);
                    next(200);
                }
            }
            case 8 -> {
                // The helm is free for the guest.
                minecraft.options.keyShift.setDown(true);
                if (!(minecraft.player.getVehicle() instanceof ShipEntity)) {
                    minecraft.options.keyShift.setDown(false);
                    command(minecraft, "gamemode spectator");
                    command(minecraft, "tp @s ~ ~8 ~");
                    next(0);
                }
            }
            case 10 -> {
                if (guest) {
                    next(0);
                }
            }
            case 12 -> {
                // The one who was left seated comes, and goes again.
                if (guest) {
                    next(0);
                }
            }
            case 13 -> {
                if (!guest) {
                    next(100);
                }
            }
            case 14 -> {
                command(minecraft, "gamemode creative");
                ShipEntity ship = ship(minecraft);
                // On the deck: sneaking while flying would take them out of reach.
                minecraft.player.getAbilities().flying = false;
                minecraft.player.onUpdateAbilities();
                teleport(minecraft, ship.toWorld(new Vec3(1.5, 0.05, -1.5), ship.position(), ship.turning()));
                next(200);
            }
            case 15 -> {
                // Switching out of spectating leaves them flying, so this comes after it.
                minecraft.player.getAbilities().flying = false;
                minecraft.player.onUpdateAbilities();
                ShipEntity ship = ship(minecraft);
                teleport(minecraft, ship.toWorld(new Vec3(1.5, 0.05, -1.5), ship.position(), ship.turning()));
                next(40);
            }
            case 16 -> {
                minecraft.options.keyShift.setDown(true);
                next(10);
            }
            case 17 -> {
                sit(minecraft, ship(minecraft));
                next(40);
            }
            case 18 -> {
                minecraft.options.keyShift.setDown(false);
                check(ships(minecraft).isEmpty(), "the ship is set down");
                next(20);
            }
            default -> finish(minecraft, "PASSED");
        }
    }

    private void guest(Minecraft minecraft) {
        ShipEntity ship = ship(minecraft);
        switch (step) {
            case 1 -> {
                if (role.equals("Board")) {
                    if (ship == null) {
                        command(minecraft, "gamemode creative");
                        command(minecraft, "tp @s @a[name=Captain,limit=1]");
                        wait = 40;
                        return;
                    }
                    board(minecraft);
                }
                // Time for the server to bring whoever comes back to the ship.
                next(200);
            }
            case 2 -> {
                switch (role) {
                    case "Wreck" -> {
                        check(ship == null || !ship.over(ship.toShip(minecraft.player.position())), "no ship left");
                        check(minecraft.player.getY() < -55 && minecraft.player.onGround(),
                                "at the spawn, on the ground: " + minecraft.player.position());
                    }
                    case "Seat" -> check(minecraft.player.getVehicle() instanceof ShipEntity, "back at the helm");
                    default -> {
                        check(ship != null, "the ship is there");
                        Vec3 at = onDeck(minecraft);
                        LOG.info("Smoke {}: aboard at {}", role, at);
                        // A ship that climbs is a tick further than whoever it carries.
                        check(minecraft.player.onGround() && Math.abs(at.y) < 0.5 && at.distanceTo(
                                new Vec3(1.5, 0, -1.5)) < 1.5, "on the deck where they were, ground "
                                + minecraft.player.onGround() + ": " + at);
                        left = ship.position();
                    }
                }
                check(minecraft.player.getHealth() == minecraft.player.getMaxHealth(), "no harm done");
                LOG.info("Smoke {}: at {}", role, minecraft.player.position());
                if (role.equals("Sit")) {
                    sit(minecraft, ship);
                }
                next(100);
            }
            case 3 -> {
                if (role.equals("Rejoin")) {
                    Vec3 sample = onDeck(minecraft);
                    check(Math.abs(sample.y) < 0.5, "still on the deck: " + sample);
                    grounded += minecraft.player.onGround() ? 1 : 0;
                    if (++sampled < 40) {
                        return;
                    }
                    LOG.info("Smoke Rejoin: carried at {}, standing in {} of {} ticks", sample, grounded, sampled);
                    check(grounded >= 36, "stands, not floats: " + grounded);
                    check(ship.position().distanceTo(left) > 3, "the ship is flying: " + ship.position().distanceTo(left));
                }
                if (role.equals("Sit")) {
                    check(minecraft.player.getVehicle() instanceof ShipEntity, "seated");
                    minecraft.options.keyUp.setDown(true);
                }
                next(60);
            }
            default -> {
                minecraft.options.keyUp.setDown(false);
                finish(minecraft, "PASSED");
            }
        }
    }

    private void big(Minecraft minecraft) {
        ShipEntity ship = ships(minecraft).isEmpty() ? null : ships(minecraft).get(0);
        switch (step) {
            case 1 -> {
                String at = System.getProperty("astranavis.ship");
                if (at != null) {
                    command(minecraft, "gamemode spectator");
                    command(minecraft, "tp @s " + at);
                } else if (helm.equals(BlockPos.ZERO)) {
                    // No world with a large ship was given: one is built here.
                    command(minecraft, "gamemode creative");
                    helm = minecraft.player.blockPosition().offset(0, 12, 40);
                    largeShip(minecraft, helm);
                    teleport(minecraft, Vec3.atBottomCenterOf(helm.offset(0, 0, -2)));
                    minecraft.player.getAbilities().flying = true;
                    minecraft.player.onUpdateAbilities();
                    wait = 60;
                    return;
                } else if (ship == null) {
                    press(minecraft, helm);
                    wait = 200;
                    return;
                }
                next(0);
            }
            case 2 -> {
                if (ship != null) {
                    LOG.info("Smoke: the client was told {} blocks, {} ticks after getting there", ship.parts().size(),
                            4800 - patience);
                    command(minecraft, "gamemode creative");
                    teleport(minecraft, ship.position().add(0.0, 0.5, -1.5));
                    minecraft.player.getAbilities().flying = true;
                    minecraft.player.onUpdateAbilities();
                    next(100);
                }
            }
            case 3 -> {
                sit(minecraft, ship);
                next(60);
            }
            case 4 -> {
                check(minecraft.player.getVehicle() instanceof ShipEntity, "seated at the helm of the large ship");
                left = ship.position();
                climbAndTurn(minecraft, true);
                next(300);
            }
            case 5 -> {
                climbAndTurn(minecraft, false);
                check(ship.position().distanceTo(left) > 1, "it moved: " + ship.position().distanceTo(left));
                LOG.info("Smoke: moved {} at {} fps", ship.position().distanceTo(left), minecraft.getFps());
                command(minecraft, "tick query");
                next(100);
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

    /** Starts walking along the ship, away from the reactor and the engines that stand in this lane. */
    private void walk(Minecraft minecraft, Vec3 from) {
        local = from;
        ShipEntity ship = ship(minecraft);
        Vec3 ahead = ship.toWorld(new Vec3(from.x, 0, from.z < -1 ? 8 : -8), ship.position(), ship.turning());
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
