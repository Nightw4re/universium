package com.universium.astraporta.block;

import com.mojang.serialization.Codec;
import com.universium.astraporta.AstraPorta;
import com.universium.astraporta.Content;
import com.universium.astraporta.gate.EnergyIntake;
import com.universium.astraporta.gate.GateRecord;
import com.universium.astraporta.gate.PowerPort;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import java.util.function.Supplier;

/** The store of a Gate Battery. It takes and gives at most its transfer each tick and never makes energy. */
public class BatteryEntity extends BlockEntity implements PowerPort {
    private long energy;
    private long received;
    private long sent;
    private long tick = Long.MIN_VALUE;

    public BatteryEntity(BlockPos pos, BlockState state) {
        super(Content.batteryEntity.get(), pos, state);
    }

    @Override
    public long amount() {
        return energy;
    }

    @Override
    public long capacity() {
        // A capacity lowered in the settings keeps what is stored.
        return Math.max(AstraPorta.settings().batteryCapacity(), energy);
    }

    @Override
    public long insert(long amount) {
        newTick();
        long taken = Math.max(0, Math.min(amount, Math.min(capacity() - energy,
                AstraPorta.settings().batteryTransfer() - received)));
        energy += taken;
        received += taken;
        return taken;
    }

    @Override
    public boolean gives() {
        return true;
    }

    @Override
    public long extract(long amount) {
        newTick();
        long given = Math.max(0, Math.min(amount,
                Math.min(energy, AstraPorta.settings().batteryTransfer() - sent)));
        energy -= given;
        sent += given;
        return given;
    }

    @Override
    public State state() {
        newTick();
        return new State(energy, 0, received, sent);
    }

    @Override
    public void restore(State state) {
        energy = state.energy();
        received = state.received();
        sent = state.sent();
    }

    @Override
    public void commit() {
        setChanged();
    }

    private void newTick() {
        long now = level == null ? 0 : level.getGameTime();
        if (tick != now) {
            tick = now;
            received = 0;
            sent = 0;
        }
    }

    /** Feeds the gates whose Core or Interface touch the battery. */
    static void tick(Level level, BlockPos pos, BlockState state, BatteryEntity battery) {
        if (battery.energy == 0 || !(level instanceof ServerLevel server)) {
            return;
        }
        for (Direction side : Direction.values()) {
            BlockPos beside = pos.relative(side);
            if (!server.isLoaded(beside)) {
                continue;
            }
            Supplier<GateRecord> gate = null;
            if (server.getBlockEntity(beside) instanceof CoreEntity core) {
                gate = core::bound;
            } else if (server.getBlockState(beside).getBlock() == Content.gateInterface.get()) {
                gate = () -> InterfaceBlock.gate(server, beside);
            }
            EnergyIntake intake = gate == null ? null : EnergyIntake.find(server.getServer(), gate);
            if (intake == null) {
                continue;
            }
            battery.newTick();
            long offered = Math.min(battery.energy, AstraPorta.settings().batteryTransfer() - battery.sent);
            long taken = offered > 0 ? intake.insert(offered) : 0;
            if (taken > 0) {
                battery.extract(taken);
                intake.commit();
                battery.commit();
            }
        }
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putLong("energy", energy);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        energy = input.getLongOr("energy", 0);
    }

    /** A mined battery keeps what it holds. */
    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        if (energy > 0) {
            components.set(Content.storedEnergy.get(), energy);
        }
    }

    @Override
    protected void applyImplicitComponents(DataComponentGetter components) {
        super.applyImplicitComponents(components);
        energy = components.getOrDefault(Content.storedEnergy.get(), 0L);
    }

    @Override
    @SuppressWarnings("deprecation")
    public void removeComponentsFromTag(ValueOutput output) {
        output.discard("energy");
    }

    /** How the stored energy of a battery item is written. */
    public static final Codec<Long> CODEC = Codec.LONG;
}
