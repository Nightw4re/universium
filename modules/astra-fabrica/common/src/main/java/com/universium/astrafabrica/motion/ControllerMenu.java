package com.universium.astrafabrica.motion;

import com.universium.astrafabrica.Content;
import com.universium.astrafabrica.air.Breathing;
import com.universium.astrafabrica.screen.Wide;
import java.util.List;
import java.util.Objects;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * The settings of a controller. It holds no items: the values come as data slots, the changes go as menu buttons, and
 * the server checks each one. While it is open the player sees a preview of the movement.
 */
public class ControllerMenu extends AbstractContainerMenu {
    /** The data slots, in order. */
    public static final int GROUP = 0;
    public static final int GROUPS = 1;
    public static final int KIND = 2;
    public static final int WAY = 3;
    public static final int DISTANCE = 4;
    public static final int DELAY = 5;
    public static final int SPEED = 6;
    public static final int THICKNESS = 7;
    public static final int HELD = 8;
    public static final int PREVIEW = 9;
    /** Why it cannot move, as an index into {@link #REASONS} plus one; 0 when it can. */
    public static final int REASON = 10;
    public static final int BLOCKS = 11;
    public static final int BUSY = 12;
    public static final int ENDLESS = 13;
    /** Numbers of two slots each: {@link Wide}. */
    public static final int STORED = 14;
    public static final int CAPACITY = 16;
    private static final int SLOTS = 18;

    /** The buttons. */
    public static final int PREVIOUS_GROUP = 0;
    public static final int NEXT_GROUP = 1;
    public static final int ADD_GROUP = 2;
    public static final int DELETE_GROUP = 3;
    public static final int NEXT_KIND = 4;
    public static final int NEXT_WAY = 5;
    public static final int LESS_DISTANCE = 6;
    public static final int MORE_DISTANCE = 7;
    public static final int LESS_DELAY = 8;
    public static final int MORE_DELAY = 9;
    public static final int LESS_SPEED = 10;
    public static final int MORE_SPEED = 11;
    public static final int LESS_THICKNESS = 12;
    public static final int MORE_THICKNESS = 13;
    public static final int SIGNAL = 14;
    public static final int TOGGLE_PREVIEW = 15;
    public static final int PREVIOUS_KIND = 16;

    public static final List<String> REASONS = Motion.REASONS;

    private static final int NEAR = 8;
    /** How often the preview looks again, in ticks. */
    private static final int AGAIN = 20;

    private final @Nullable ControllerBlockEntity controller;
    private final @Nullable ServerPlayer viewer;
    private final ContainerData data;
    private boolean preview = true;
    private int reason;
    /** The preview the player has. */
    private @Nullable Preview sent;
    private int wait;

    /** On a client. */
    public ControllerMenu(int id, Inventory inventory) {
        super(Content.controllerMenu.get(), id);
        controller = null;
        viewer = null;
        data = new SimpleContainerData(SLOTS);
        addDataSlots(data);
    }

    public ControllerMenu(int id, Inventory inventory, ControllerBlockEntity controller) {
        super(Content.controllerMenu.get(), id);
        this.controller = controller;
        viewer = inventory.player instanceof ServerPlayer one ? one : null;
        data = new ContainerData() {
            @Override
            public int get(int slot) {
                return value(slot);
            }

            @Override
            public void set(int slot, int value) {
            }

            @Override
            public int getCount() {
                return SLOTS;
            }
        };
        addDataSlots(data);
    }

    public int get(int slot) {
        return data.get(slot);
    }

    private int value(int slot) {
        ControllerBlockEntity.Group group = controller.group();
        return switch (slot) {
            case GROUP -> controller.editing();
            case GROUPS -> controller.groups().size();
            case KIND -> group.kind().ordinal();
            case WAY -> controller.way().ordinal();
            case DISTANCE -> controller.distance();
            case DELAY -> group.delay();
            case SPEED -> group.speed();
            case THICKNESS -> group.thickness();
            case HELD -> controller.held() ? 1 : 0;
            case PREVIEW -> preview ? 1 : 0;
            case REASON -> reason;
            case BLOCKS -> group.blocks().size();
            case BUSY -> controller.spinning() ? 2 : controller.busy() ? 1 : 0;
            case ENDLESS -> supply().endless() ? 1 : 0;
            case STORED -> Wide.low(supply().stored());
            case STORED + 1 -> Wide.high(supply().stored());
            case CAPACITY -> Wide.low(supply().capacity());
            case CAPACITY + 1 -> Wide.high(supply().capacity());
            default -> 0;
        };
    }

    public long wide(int slot) {
        return Wide.join(data.get(slot), data.get(slot + 1));
    }

    /** The energy beside the controller, which a turret fires with. */
    private Breathing.Supply supply() {
        ServerLevel level = (ServerLevel) controller.getLevel();
        return Breathing.of(level.getServer()).supply(level, controller.getBlockPos());
    }

    @Override
    public boolean clickMenuButton(Player player, int button) {
        if (controller == null || !(player instanceof ServerPlayer one) || !stillValid(player)) {
            return false;
        }
        if (button == TOGGLE_PREVIEW) {
            preview = !preview;
        } else if (button == PREVIOUS_GROUP || button == NEXT_GROUP) {
            int count = controller.groups().size();
            controller.edit(Math.floorMod(controller.editing() + (button == NEXT_GROUP ? 1 : -1), count));
        } else if (controller.busy() || !set((ServerLevel) one.level(), button)) {
            return false;
        }
        wait = 0;
        return true;
    }

    private boolean set(ServerLevel level, int button) {
        ControllerBlockEntity.Group group = controller.group();
        int most = group.kind() == ControllerBlockEntity.Kind.ROTATE ? 2 : Motion.farthest(level.getServer());
        int distance = Math.clamp(controller.distance(), 1, most);
        switch (button) {
            case ADD_GROUP -> controller.edit(controller.groups().size());
            case DELETE_GROUP -> controller.delete();
            case NEXT_KIND, PREVIOUS_KIND -> {
                var kinds = ControllerBlockEntity.Kind.values();
                controller.kind(kinds[Math.floorMod(group.kind().ordinal() + (button == NEXT_KIND ? 1 : -1),
                        kinds.length)]);
            }
            case NEXT_WAY -> controller.moves(
                    Direction.values()[(controller.way().ordinal() + 1) % Direction.values().length], distance);
            case LESS_DISTANCE, MORE_DISTANCE -> controller.moves(controller.way(),
                    Math.clamp(distance + (button == MORE_DISTANCE ? 1 : -1), 1, most));
            case LESS_DELAY, MORE_DELAY -> controller.timing(group.delay() + (button == MORE_DELAY ? 5 : -5),
                    group.speed());
            case LESS_SPEED, MORE_SPEED -> controller.timing(group.delay(),
                    group.speed() + (button == MORE_SPEED ? 1 : -1));
            case LESS_THICKNESS, MORE_THICKNESS -> controller.thickness(
                    group.thickness() + (button == MORE_THICKNESS ? 1 : -1));
            case SIGNAL -> controller.held(!controller.held());
            default -> {
                return false;
            }
        }
        return true;
    }

    /** Looks at the movement again now and then, and tells the player what came out. */
    @Override
    public void broadcastChanges() {
        if (controller != null && viewer != null && --wait < 0) {
            wait = AGAIN;
            Preview seen = Motion.preview((ServerLevel) viewer.level(), controller, this);
            Preview now = preview ? seen : null;
            if (!Objects.equals(now, sent)) {
                sent = now;
                controller.show(viewer, now);
            }
        }
        super.broadcastChanges();
    }

    void reason(@Nullable String why) {
        reason = why == null ? 0 : REASONS.indexOf(Motion.known(why)) + 1;
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        if (controller != null && viewer != null && !controller.isRemoved()) {
            controller.show(viewer, null);
        }
    }

    @Override
    public ItemStack quickMoveStack(Player player, int slot) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        if (controller == null) {
            return true;
        }
        return !controller.isRemoved() && player.level() == controller.getLevel()
                && player.blockPosition().closerThan(controller.getBlockPos(), NEAR)
                && player instanceof ServerPlayer one && Selection.mayChange((ServerLevel) one.level(), one, controller);
    }
}
