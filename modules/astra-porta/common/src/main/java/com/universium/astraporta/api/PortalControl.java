package com.universium.astraporta.api;

import net.minecraft.nbt.CompoundTag;

/**
 * The data interface of a gate, offered by its Portal Interfaces. Other mods read it freely. Dialing and closing work
 * only when the gate's owner has put an automation module into the Core.
 */
public interface PortalControl {
    /** Address, state, destination and energy; empty when the block is not part of a gate. */
    CompoundTag status();

    /** False when control is not enabled or the dialing was refused. */
    boolean dial(String address);

    /** Closes a connection this gate dialed. False when there is none or control is not enabled. */
    boolean close();
}
