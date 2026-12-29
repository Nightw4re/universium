package com.universium.astrafabrica.archive;

import com.universium.astrafabrica.Content;
import com.universium.astrafabrica.tech.TechnologyCard;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

import java.util.LinkedHashSet;
import java.util.Set;

/**
 * The blueprint archive: places for cards, which pipes and hoppers do not reach, and whom it serves with them. A card
 * of an unknown technology stays what it is.
 */
public class ArchiveBlockEntity extends BlockEntity {
    public static final int CARDS = 64;

    private final SimpleContainer cards = new SimpleContainer(CARDS) {
        @Override
        public void setChanged() {
            super.setChanged();
            ArchiveBlockEntity.this.setChanged();
        }

        @Override
        public int getMaxStackSize() {
            return 1;
        }
    };
    private @Nullable Owner owner;
    private Sharing sharing = Sharing.PRIVATE;

    public ArchiveBlockEntity(BlockPos pos, BlockState state) {
        super(Content.archive.get(), pos, state);
    }

    public SimpleContainer cards() {
        return cards;
    }

    public @Nullable Owner owner() {
        return owner;
    }

    public void own(Owner owner) {
        this.owner = owner;
        setChanged();
    }

    public Sharing sharing() {
        return sharing;
    }

    public void share(Sharing sharing) {
        this.sharing = sharing;
        setChanged();
    }

    public boolean serves(@Nullable Owner user) {
        return level != null && Owner.serves(owner, sharing, user, level);
    }

    public Set<Identifier> technologies() {
        Set<Identifier> technologies = new LinkedHashSet<>();
        for (int i = 0; i < cards.getContainerSize(); i++) {
            Identifier key = TechnologyCard.keyOf(cards.getItem(i));
            if (key != null) {
                technologies.add(key);
            }
        }
        return technologies;
    }

    @Override
    public void setLevel(Level level) {
        super.setLevel(level);
        if (level instanceof ServerLevel server) {
            ArchiveNetwork.add(server, worldPosition);
        }
    }

    @Override
    public void clearRemoved() {
        super.clearRemoved();
        if (level instanceof ServerLevel server) {
            ArchiveNetwork.add(server, worldPosition);
        }
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        if (level instanceof ServerLevel server) {
            ArchiveNetwork.remove(server, worldPosition);
        }
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        Containers.dropContents(level, pos, cards);
        cards.clearContent();
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        cards.clearContent();
        input.child("cards").ifPresent(saved -> ContainerHelper.loadAllItems(saved, cards.getItems()));
        owner = input.read("owner", Owner.CODEC).orElse(null);
        sharing = Sharing.values()[Math.clamp(input.getIntOr("sharing", 0), 0, Sharing.values().length - 1)];
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        ContainerHelper.saveAllItems(output.child("cards"), cards.getItems());
        if (owner != null) {
            output.store("owner", Owner.CODEC, owner);
        }
        output.putInt("sharing", sharing.ordinal());
    }

    /** The first empty place takes the card; false when there is none. */
    boolean take(ItemStack card) {
        for (int i = 0; i < cards.getContainerSize(); i++) {
            if (cards.getItem(i).isEmpty()) {
                cards.setItem(i, card.split(1));
                return true;
            }
        }
        return false;
    }
}
