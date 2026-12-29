package com.universium.astrafabrica.jei;

import com.mojang.logging.LogUtils;
import com.universium.astrafabrica.AstraFabrica;
import com.universium.astrafabrica.Content;
import com.universium.astrafabrica.SyncedRecipes;
import com.universium.astrafabrica.machine.MachineKind;
import com.universium.astrafabrica.machine.MachineRecipe;
import com.universium.astrafabrica.research.ResearchField;
import com.universium.astrafabrica.stellar.StellarFuel;
import com.universium.astrafabrica.tech.TechnologyCard;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.builder.IRecipeSlotBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.widgets.IRecipeExtrasBuilder;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.recipe.types.IRecipeHolderType;
import mezz.jei.api.recipe.types.IRecipeType;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import mezz.jei.api.registration.ISubtypeRegistration;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.material.Fluid;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * The recipes of the machines in JEI, a category for each machine. They are read by their types, so those that other
 * mods give in data are shown with ours. JEI finds this class; without JEI nothing does.
 */
@JeiPlugin
public final class AstraFabricaJei implements IModPlugin {
    private static final Logger LOG = LogUtils.getLogger();
    private static final int WIDTH = 168;
    private static final int HEIGHT = 76;
    private final List<Category<?>> categories = new ArrayList<>();

    @Override
    public Identifier getPluginUid() {
        return Identifier.fromNamespaceAndPath(AstraFabrica.MOD_ID, "jei");
    }

    /** The cards are one item; a viewer is to tell them apart by their technology, not by whose they are. */
    @Override
    public void registerItemSubtypes(ISubtypeRegistration registration) {
        registration.registerSubtypeInterpreter(Content.technologyCard.get(), (stack, context) ->
                TechnologyCard.keyOf(stack));
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        IGuiHelper gui = registration.getJeiHelpers().getGuiHelper();
        long bucket = registration.getJeiHelpers().getPlatformFluidHelper().bucketVolume();
        categories.clear();
        for (MachineKind kind : MachineKind.values()) {
            if (kind != MachineKind.LABORATORY) {
                categories.add(new Machine(gui, bucket, kind));
            }
        }
        categories.add(new Research(gui, bucket));
        categories.add(new Stellar(gui, bucket));
        categories.forEach(registration::addRecipeCategories);
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        int shown = categories.stream().mapToInt(category -> category.register(registration)).sum();
        LOG.info("JEI: showing {} recipes of the machines", shown);
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        categories.forEach(category -> registration.addCraftingStation(category.type, category.machine()));
    }

    private static ItemLike item(String name) {
        return BuiltInRegistries.ITEM.getValue(Content.id(name));
    }

    private abstract static class Category<R extends Recipe<?>> implements IRecipeCategory<RecipeHolder<R>> {
        private final Supplier<RecipeType<R>> recipes;
        final IRecipeHolderType<R> type;
        private final String block;
        private final IDrawable icon;
        final long bucket;

        Category(IGuiHelper gui, long bucket, Supplier<RecipeType<R>> recipes, String block) {
            this.recipes = recipes;
            this.type = IRecipeType.create(recipes.get());
            this.block = block;
            this.icon = gui.createDrawableItemLike(item(block));
            this.bucket = bucket;
        }

        int register(IRecipeRegistration registration) {
            List<RecipeHolder<R>> known = SyncedRecipes.of(recipes.get());
            registration.addRecipes(type, known);
            return known.size();
        }

        ItemLike machine() {
            return item(block);
        }

        @Override
        public IRecipeHolderType<R> getRecipeType() {
            return type;
        }

        @Override
        public Component getTitle() {
            return Component.translatable("block.astrafabrica." + block);
        }

        @Override
        public int getWidth() {
            return WIDTH;
        }

        @Override
        public int getHeight() {
            return HEIGHT;
        }

        @Override
        public IDrawable getIcon() {
            return icon;
        }

        /** The items a batch takes, three in a row. */
        void items(IRecipeLayoutBuilder layout, List<MachineRecipe.Amount> amounts) {
            for (int i = 0; i < amounts.size(); i++) {
                MachineRecipe.Amount amount = amounts.get(i);
                IRecipeSlotBuilder slot = layout.addInputSlot(1 + i % 3 * 18, 1 + i / 3 * 18).setStandardSlotBackground()
                        .addItemStacks(amount.item().items().map(holder -> stack(holder, amount.count())).toList());
                if (amount.keep()) {
                    slot.addRichTooltipCallback((view, tooltip) ->
                            tooltip.add(Component.translatable("jei.astrafabrica.kept")));
                }
            }
        }

        private static ItemStack stack(Holder<net.minecraft.world.item.Item> item, int count) {
            return new ItemStack(item, count);
        }

        void fluid(IRecipeSlotBuilder slot, MachineRecipe.FluidAmount amount) {
            long much = amount.amount() * bucket / 1000;
            measured(slot, much);
            for (Holder<Fluid> fluid : amount.fluid()) {
                slot.add(fluid.value(), much);
            }
        }

        /** A slot of a fluid that says how much of it there is, and is filled by less than a bucket only in part. */
        void measured(IRecipeSlotBuilder slot, long much) {
            slot.setFluidRenderer(Math.max(bucket, much), false, 16, 16);
        }

        static void text(IRecipeExtrasBuilder extras, int y, Component line) {
            extras.addText(line, WIDTH, 10).setPosition(0, y);
        }

        static Component cost(int power, int time) {
            return Component.translatable("jei.astrafabrica.cost", String.format("%,d", (long) power * time),
                    seconds(time));
        }

        static String seconds(int ticks) {
            return ticks % 20 == 0 ? String.valueOf(ticks / 20) : String.format("%.1f", ticks / 20.0);
        }
    }

    private static final class Machine extends Category<MachineRecipe> {
        Machine(IGuiHelper gui, long bucket, MachineKind kind) {
            super(gui, bucket, Content.machineRecipes.get(kind), kind.block);
        }

        @Override
        public void setRecipe(IRecipeLayoutBuilder layout, RecipeHolder<MachineRecipe> holder, IFocusGroup focuses) {
            MachineRecipe recipe = holder.value();
            items(layout, recipe.items());
            for (int i = 0; i < recipe.fluids().size(); i++) {
                fluid(layout.addInputSlot(59, 1 + i * 18).setStandardSlotBackground(), recipe.fluids().get(i));
            }
            recipe.card().ifPresent(card -> layout.addInputSlot(59, 37).setStandardSlotBackground()
                    .add(TechnologyCard.of(card)).addRichTooltipCallback((view, tooltip) ->
                            tooltip.add(Component.translatable("jei.astrafabrica.kept"))));
            List<ItemStackTemplate> results = recipe.results();
            for (int i = 0; i < results.size(); i++) {
                layout.addOutputSlot(111 + i % 2 * 18, 1 + i / 2 * 18).setOutputSlotBackground().add(results.get(i));
            }
            recipe.fluidResult().ifPresent(made -> {
                long much = made.amount() * bucket / 1000;
                IRecipeSlotBuilder slot = layout.addOutputSlot(results.isEmpty() ? 111 : 149, 1)
                        .setOutputSlotBackground().add(made.fluid(), much);
                measured(slot, much);
            });
        }

        @Override
        public void createRecipeExtras(IRecipeExtrasBuilder extras, RecipeHolder<MachineRecipe> holder,
                                       IFocusGroup focuses) {
            extras.addAnimatedRecipeArrow(Math.max(holder.value().time(), 1)).setPosition(82, 19);
            holder.value().card().ifPresent(card -> text(extras, 56,
                    Component.translatable("jei.astrafabrica.card", TechnologyCard.name(card))));
            text(extras, 66, cost(holder.value().power(), holder.value().time()));
        }
    }

    private static final class Research extends Category<ResearchField> {
        Research(IGuiHelper gui, long bucket) {
            super(gui, bucket, Content.researchRecipes, MachineKind.LABORATORY.block);
        }

        @Override
        public void setRecipe(IRecipeLayoutBuilder layout, RecipeHolder<ResearchField> holder, IFocusGroup focuses) {
            ResearchField field = holder.value();
            List<MachineRecipe.Amount> taken = new ArrayList<>(field.samples());
            taken.add(new MachineRecipe.Amount(net.minecraft.world.item.crafting.Ingredient.of(item("lab_sample")),
                    1, false));
            taken.add(new MachineRecipe.Amount(net.minecraft.world.item.crafting.Ingredient.of(
                    item("blank_data_card")), 1, false));
            items(layout, taken);
            field.fluid().ifPresent(amount -> fluid(layout.addInputSlot(59, 1).setStandardSlotBackground(), amount));
            List<ItemStack> given = new ArrayList<>(field.cards().stream()
                    .map(card -> TechnologyCard.of(card.technology())).toList());
            // A prototype of a mod that is not installed is not there to be shown.
            field.prototypes().forEach(prototype -> BuiltInRegistries.ITEM.getOptional(prototype.item())
                    .ifPresent(made -> given.add(new ItemStack(made))));
            layout.addOutputSlot(111, 19).setOutputSlotBackground().addItemStacks(given);
        }

        @Override
        public void createRecipeExtras(IRecipeExtrasBuilder extras, RecipeHolder<ResearchField> holder,
                                       IFocusGroup focuses) {
            ResearchField field = holder.value();
            extras.addAnimatedRecipeArrow(field.time()).setPosition(82, 19);
            text(extras, 56, Component.translatable("jei.astrafabrica.chance", Math.round(field.chance() * 100)));
            text(extras, 66, cost(field.power(), field.time()));
        }
    }

    private static final class Stellar extends Category<StellarFuel> {
        Stellar(IGuiHelper gui, long bucket) {
            super(gui, bucket, Content.stellarFuels, "stellar_generator");
        }

        @Override
        public void setRecipe(IRecipeLayoutBuilder layout, RecipeHolder<StellarFuel> holder, IFocusGroup focuses) {
            fluid(layout.addInputSlot(76, 19).setStandardSlotBackground(), holder.value().fluid());
        }

        @Override
        public void createRecipeExtras(IRecipeExtrasBuilder extras, RecipeHolder<StellarFuel> holder,
                                       IFocusGroup focuses) {
            StellarFuel fuel = holder.value();
            text(extras, 56, Component.translatable("jei.astrafabrica.fuel", String.format("%,d", fuel.power()),
                    seconds(fuel.time())));
        }
    }
}
