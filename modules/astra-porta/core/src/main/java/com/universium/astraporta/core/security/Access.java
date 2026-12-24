package com.universium.astraporta.core.security;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Who may do what with a gate. A gate without an owner, such as a found one, can be used by anyone. */
public final class Access {
    public enum Permission {
        OPERATE, DIAL, CLOSE, CONFIGURE, KEYS, SHIELD, SCOUT
    }

    private static final Set<Permission> VISITOR =
            EnumSet.of(Permission.OPERATE, Permission.DIAL, Permission.CLOSE, Permission.SCOUT);

    private UUID owner;
    private boolean open;
    private final Map<UUID, EnumSet<Permission>> members = new HashMap<>();

    public boolean may(UUID player, Permission permission) {
        if (player.equals(owner)) {
            return true;
        }
        EnumSet<Permission> granted = members.get(player);
        if (granted != null && granted.contains(permission)) {
            return true;
        }
        return (open || owner == null) && VISITOR.contains(permission);
    }

    public UUID owner() {
        return owner;
    }

    public void owner(UUID value) {
        owner = value;
    }

    /** Whether strangers may use the gate. */
    public boolean open() {
        return open;
    }

    public void open(boolean value) {
        open = value;
    }

    public Map<UUID, EnumSet<Permission>> members() {
        return members;
    }

    public void grant(UUID player, Set<Permission> permissions) {
        if (permissions.isEmpty()) {
            members.remove(player);
        } else {
            members.put(player, EnumSet.copyOf(permissions));
        }
    }
}
