package com.universium.astraporta.world;

import com.universium.astraporta.AstraPorta;
import com.universium.astraporta.core.geometry.GateShape;
import com.universium.astraporta.core.geometry.ScanResult;
import com.universium.astraporta.core.security.Access.Permission;
import com.universium.astraporta.gate.GateRecord;
import com.universium.astraporta.gate.GateRegistry;
import com.universium.astraporta.gate.Gates;
import com.universium.astraporta.gate.Upgrade;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.Optional;
import java.util.UUID;

/**
 * The emergency return: every traveller has the gate they last went through, and can be brought back to it. It never
 * dials and tells no address. Where that gate no longer takes them, they come to their own spawn point.
 */
public final class WayBack {
    public enum Result {
        /** Back beside the gate. */
        GATE,
        /** The gate is gone or closed to them: at their spawn point. */
        SPAWN,
        /** They have not gone through a gate yet. */
        NONE
    }

    /** How far beside the opening a place to stand is looked for. */
    private static final int REACH = 2;

    private WayBack() {
    }

    public static Result go(ServerPlayer player) {
        GateRegistry registry = GateRegistry.get(player.level().getServer());
        UUID from = registry.returnOf(player.getUUID());
        if (from == null) {
            return Result.NONE;
        }
        GateRecord gate = registry.byId(from);
        Optional<TeleportTransition> beside = gate == null ? Optional.empty() : beside(player, gate);
        player.teleport(beside.orElseGet(
                () -> player.findRespawnPositionAndUseSpawnBlock(false, TeleportTransition.DO_NOTHING)));
        return beside.isPresent() ? Result.GATE : Result.SPAWN;
    }

    /** A safe place in front of or behind the gate, if the gate still takes this player. */
    private static Optional<TeleportTransition> beside(ServerPlayer player, GateRecord gate) {
        Identifier dimension = Identifier.tryParse(gate.dimension());
        ServerLevel level = dimension == null ? null : player.level().getServer()
                .getLevel(ResourceKey.create(Registries.DIMENSION, dimension));
        // A raised shield keeps out whoever may not switch it.
        boolean shielded = gate.shieldOn && gate.count(Upgrade.SHIELD_MODULE) > 0 && gate.shield.amount() > 0
                && !gate.access.may(player.getUUID(), Permission.SHIELD);
        if (level == null || gate.state() != GateRecord.State.PLACED || shielded
                || !AstraPorta.platform().mayTravel(player)) {
            return Optional.empty();
        }
        level.getChunkAt(gate.pos());
        ScanResult scan = Gates.scan(level, gate.pos());
        if (!scan.ok()) {
            return Optional.empty();
        }
        GateShape shape = scan.shape();
        int lowest = shape.opening().stream().mapToInt(pos -> pos.y()).min().orElse(0);
        for (int away = 1; away <= REACH; away++) {
            for (int side : new int[] {away, -away}) {
                for (var cell : shape.opening()) {
                    if (cell.y() != lowest) {
                        continue;
                    }
                    BlockPos beside = Gates.block(shape.plane().at(shape.plane().u(cell), shape.plane().v(cell),
                            shape.w() + side));
                    // The gate may stand on the ground, with the ground before it a block below the opening.
                    for (BlockPos stand : new BlockPos[] {beside, beside.below()}) {
                        if (safe(level, player, stand)) {
                            return Optional.of(new TeleportTransition(level, Vec3.atBottomCenterOf(stand), Vec3.ZERO,
                                    player.getYRot(), player.getXRot(), TeleportTransition.DO_NOTHING));
                        }
                    }
                }
            }
        }
        return Optional.empty();
    }

    /** Room to stand, on something solid. */
    private static boolean safe(ServerLevel level, ServerPlayer player, BlockPos stand) {
        AABB box = player.getDimensions(player.getPose()).makeBoundingBox(Vec3.atBottomCenterOf(stand));
        return level.getWorldBorder().isWithinBounds(box) && level.noCollision(player, box)
                && level.getBlockState(stand.below()).isSolidRender() && level.getFluidState(stand).isEmpty();
    }
}
