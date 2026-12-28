package com.universium.astrafabrica.forge;

import java.util.EnumMap;
import java.util.Map;
import com.universium.astrafabrica.Content;
import com.universium.astrafabrica.block.AmmoStoreBlockEntity;
import com.universium.astrafabrica.block.ThermalDynamoBlockEntity;
import com.universium.astrafabrica.machine.MachineBlockEntity;
import net.minecraft.core.Direction;
import net.minecraft.world.Container;
import net.minecraft.world.WorldlyContainer;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.capabilities.ICapabilityProvider;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.event.AttachCapabilitiesEvent;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.wrapper.InvWrapper;
import net.minecraftforge.items.wrapper.SidedInvWrapper;
import org.jspecify.annotations.Nullable;

/**
 * Lets the pipes of other mods reach what a block keeps; Forge does that of its own only for the game's blocks.
 * Hoppers need nothing.
 */
final class ItemPort {
    private ItemPort() {
    }

    static void register() {
        AttachCapabilitiesEvent.BlockEntities.BUS.addListener(ItemPort::attach);
    }

    private static void attach(AttachCapabilitiesEvent.BlockEntities event) {
        var block = event.getObject();
        if (!(block instanceof MachineBlockEntity || block instanceof ThermalDynamoBlockEntity
                || block instanceof AmmoStoreBlockEntity)) {
            return;
        }
        Container container = (Container) block;
        // One per face and one for no face, made once: a pipe keeps what it was given and must learn when it goes.
        Map<Direction, LazyOptional<IItemHandler>> faces = new EnumMap<>(Direction.class);
        if (container instanceof WorldlyContainer sided) {
            for (Direction side : Direction.values()) {
                faces.put(side, LazyOptional.of(() -> new SidedInvWrapper(sided, side)));
            }
        }
        // Without a face a sided block is met as from above, so that what it was given cannot be drawn back out.
        LazyOptional<IItemHandler> whole = LazyOptional.of(() -> container instanceof WorldlyContainer sided
                ? new SidedInvWrapper(sided, Direction.UP) : new InvWrapper(container));
        event.addCapability(Content.id("items"), new ICapabilityProvider() {
            @Override
            public <T> LazyOptional<T> getCapability(Capability<T> capability, @Nullable Direction side) {
                if (capability != ForgeCapabilities.ITEM_HANDLER) {
                    return LazyOptional.empty();
                }
                return (side == null ? whole : faces.getOrDefault(side, whole)).cast();
            }
        });
        event.addListener(whole::invalidate);
        faces.values().forEach(face -> event.addListener(face::invalidate));
    }
}
