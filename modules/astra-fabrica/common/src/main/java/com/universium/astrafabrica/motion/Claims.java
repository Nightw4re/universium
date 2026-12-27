package com.universium.astrafabrica.motion;

import com.mojang.authlib.GameProfile;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Asks, as the one who placed a controller, whether a movement may take its blocks away and put them where they go. The
 * question goes through the events of the loader, which is what claim mods listen to, and as a stand-in player even
 * while the owner is online. It is asked once when a movement sets off and never while blocks are being given back.
 */
public final class Claims {
    /** How a loader asks. */
    public interface Loader {
        /** A player that is not in the world, standing for a profile. */
        ServerPlayer actor(ServerLevel level, GameProfile profile);

        boolean mayBreak(ServerLevel level, ServerPlayer actor, BlockPos pos, BlockState state);

        /** May {@code next} be put where {@code pos} is? The world is left as it was. */
        boolean mayPlace(ServerLevel level, ServerPlayer actor, BlockPos pos, BlockState next);
    }

    public static @Nullable Loader loader;

    /** Stands for a controller nobody placed. */
    private static final GameProfile NOBODY = new GameProfile(
            UUID.nameUUIDFromBytes("astrafabrica".getBytes(StandardCharsets.UTF_8)), "AstraFabrica");
    private static final Logger LOG = LoggerFactory.getLogger("astrafabrica");

    private Claims() {
    }

    static boolean allow(ServerLevel level, ControllerBlockEntity controller, List<Change> changes) {
        if (loader == null) {
            return true;
        }
        UUID owner = controller.owner();
        GameProfile profile = owner == null ? NOBODY : new GameProfile(owner, controller.ownerName());
        try {
            ServerPlayer actor = loader.actor(level, profile);
            for (Change change : changes) {
                if (change.before() == change.after()) {
                    continue;
                }
                // Spawn protection and the world border, which no event tells of.
                if (!level.mayInteract(actor, change.pos())) {
                    return false;
                }
                if (Motion.real(change.before())
                        && !loader.mayBreak(level, actor, change.pos(), change.before())) {
                    return false;
                }
                if (Motion.real(change.after())
                        && !loader.mayPlace(level, actor, change.pos(), change.after())) {
                    return false;
                }
            }
            return true;
        } catch (RuntimeException e) {
            // Another mod failed on the stand-in: better nothing moves than what should not.
            LOG.warn("Could not ask whether blocks at {} may move", controller.getBlockPos(), e);
            return false;
        }
    }
}
