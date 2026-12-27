package com.universium.astrafabrica.api;

import com.universium.astrafabrica.motion.ControllerBlockEntity;
import com.universium.astrafabrica.motion.Motion;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import org.jspecify.annotations.Nullable;

/**
 * What other mods do with the moving parts, on the server. A controller is named by its level and place. Reasons are the
 * ends of the language keys {@code astrafabrica.motion.stopped.*}; a rule of another mod may name its own, shown as a
 * general refusal where it is not known.
 */
public final class Movers {
    public enum State {
        CLOSED, OPENING, OPEN, CLOSING,
        /** Spinning groups go round; the others are closed. */
        SPINNING
    }

    /** May the blocks of these places change, for the one who placed the controller? */
    @FunctionalInterface
    public interface Rule {
        /** Null to allow, else why not. */
        @Nullable String refusal(ServerLevel level, @Nullable UUID owner, Collection<BlockPos> places);
    }

    /**
     * Told when a movement arrives. A movement that ends because its controller is broken, or that a crash cut and
     * recovery finished, is not told of.
     */
    @FunctionalInterface
    public interface Arrival {
        void arrived(ServerLevel level, BlockPos controller, boolean open);
    }

    /** There is no controller at the place. */
    public static final String NO_CONTROLLER = "no_controller";

    private static final List<Rule> RULES = new CopyOnWriteArrayList<>();
    private static final List<Arrival> ARRIVALS = new CopyOnWriteArrayList<>();

    private Movers() {
    }

    /** Adds a rule every movement and spinning has to pass, once when the mods load. */
    public static void rule(Rule rule) {
        RULES.add(rule);
    }

    public static void onArrival(Arrival arrival) {
        ARRIVALS.add(arrival);
    }

    /** The first rule that says no. */
    public static @Nullable String refusal(ServerLevel level, @Nullable UUID owner, Collection<BlockPos> places) {
        for (Rule rule : RULES) {
            String no = rule.refusal(level, owner, places);
            if (no != null) {
                return no;
            }
        }
        return null;
    }

    public static void arrived(ServerLevel level, BlockPos controller, boolean open) {
        ARRIVALS.forEach(one -> one.arrived(level, controller, open));
    }

    /**
     * Opens the groups of a controller, or turns them back that way. Null when they are open or on their way there,
     * else why not. A controller that holds its groups open with its signal goes back at the next change of it.
     */
    public static @Nullable String open(ServerLevel level, BlockPos controller) {
        return head(level, controller, true);
    }

    /** As {@link #open}, the other way. */
    public static @Nullable String close(ServerLevel level, BlockPos controller) {
        return head(level, controller, false);
    }

    private static @Nullable String head(ServerLevel level, BlockPos pos, boolean open) {
        ControllerBlockEntity controller = controller(level, pos);
        if (controller == null) {
            return NO_CONTROLLER;
        }
        controller.forgetRequest();
        boolean headed = controller.moving() != null ? controller.moving().open() : controller.open();
        return headed == open ? null : Motion.move(level, controller);
    }

    /** Null when there is no controller there. */
    public static @Nullable State state(ServerLevel level, BlockPos pos) {
        ControllerBlockEntity controller = controller(level, pos);
        if (controller == null) {
            return null;
        }
        if (controller.moving() != null) {
            return controller.moving().open() ? State.OPENING : State.CLOSING;
        }
        return controller.open() ? State.OPEN : controller.spinning() || controller.pilot() != null ? State.SPINNING : State.CLOSED;
    }

    /** How much of the movement under way is done, from 0 to 1; 1 at rest. */
    public static float progress(ServerLevel level, BlockPos pos) {
        ControllerBlockEntity controller = controller(level, pos);
        return controller == null || controller.moving() == null ? 1 : Math.clamp(
                (level.getGameTime() - controller.moving().start()) / (float) controller.moving().duration(), 0, 1);
    }

    /**
     * Whether the doors are shut and whole: closed, not on the way, and there are blocks picked for groups that open and
     * every one of them is there. It says nothing about whether the blocks themselves hold air.
     */
    public static boolean sealed(ServerLevel level, BlockPos pos) {
        ControllerBlockEntity controller = controller(level, pos);
        return controller != null && !controller.open() && controller.moving() == null && controller.whole();
    }

    private static @Nullable ControllerBlockEntity controller(ServerLevel level, BlockPos pos) {
        return level.isLoaded(pos) && level.getBlockEntity(pos) instanceof ControllerBlockEntity found ? found : null;
    }
}
