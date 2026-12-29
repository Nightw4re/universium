package com.universium.astranavis.item;

import com.universium.astranavis.Content;
import com.universium.astranavis.block.UpgradeBlock;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

/** A card for a module of a ship, of one of its tiers. */
public class UpgradeCard extends Item {
    public enum Kind {
        STRENGTH("strength_card", 6), EFFICIENCY("efficiency_card", 3);

        private final String name;
        private final int tiers;

        Kind(String name, int tiers) {
            this.name = name;
            this.tiers = tiers;
        }

        public int tiers() {
            return tiers;
        }

        public String item(int tier) {
            return name + "_" + tier;
        }

        public IntegerProperty property() {
            return this == STRENGTH ? UpgradeBlock.STRENGTH : UpgradeBlock.EFFICIENCY;
        }
    }

    private final Kind kind;
    private final int tier;

    public UpgradeCard(Properties properties, Kind kind, int tier) {
        super(properties);
        this.kind = kind;
        this.tier = tier;
    }

    public Kind kind() {
        return kind;
    }

    public int tier() {
        return tier;
    }

    public static ItemStack stack(Kind kind, int tier) {
        return new ItemStack(BuiltInRegistries.ITEM.getValue(Content.id(kind.item(tier))));
    }
}
