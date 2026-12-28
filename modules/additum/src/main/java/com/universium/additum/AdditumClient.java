package com.universium.additum;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.LoadingOverlay;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ComputeFovModifierEvent;
import net.neoforged.neoforge.client.event.RegisterSpecialModelRendererEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.client.event.AddClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

@Mod(value = AdditumMod.ID, dist = Dist.CLIENT)
public final class AdditumClient {
    public AdditumClient(IEventBus modBus) {
        // Fires once all mods are constructed and before the first resource reload, when MCglTF is ready.
        modBus.addListener(AddClientReloadListenersEvent.class, event -> registerModels());
        modBus.addListener(SyncClient::register);
        modBus.addListener(RegisterSpecialModelRendererEvent.class, event -> event.register(
                Identifier.fromNamespaceAndPath(AdditumMod.ID, "glb"), BowRenderer.Unbaked.MAP_CODEC));
        modBus.addListener(EntityRenderersEvent.RegisterRenderers.class, event -> {
            event.registerEntityRenderer(Mobs.FRIENDLY.get(), MobRenderer::new);
            event.registerEntityRenderer(Mobs.HOSTILE.get(), MobRenderer::new);
        });
        NeoForge.EVENT_BUS.addListener(AdditumClient::zoomWhileDrawing);
        NeoForge.EVENT_BUS.addListener(AdditumClient::oneHandWhileDrawing);
        modBus.addListener(AbilityKeys::register);
        NeoForge.EVENT_BUS.addListener(AbilityKeys::tick);
        NeoForge.EVENT_BUS.addListener(AbilityKeys::modifier);
        Modifiers.client = AbilityKeys::held;
        NeoForge.EVENT_BUS.addListener(CompanionRenderer::interact);
        NeoForge.EVENT_BUS.addListener(SyncClient::loggedOut);
        NeoForge.EVENT_BUS.addListener(AdditumClient::switchDefinitions);
        NeoForge.EVENT_BUS.addListener(SyncClient::loggingIn);
        modBus.addListener(EntityRenderersEvent.RegisterRenderers.class, event -> event.registerBlockEntityRenderer(
                AdditumMod.PLACED.get(), context -> new PlacedRenderer()));
        PlacedBlock.clientTicker = (level, pos, state, placed) -> {
            var def = placed.definition();
            if (def == null) return;
            if (def.source() instanceof Companion c && c.model == null) {
                var standIn = PlacedRenderer.standIn(placed, c);
                // Moved by nothing; ticked so that wings and tentacles do not freeze.
                if (standIn != null) {
                    Looks.tick(c, standIn, net.minecraft.world.phys.Vec3.atBottomCenterOf(pos), 0, false);
                }
            }
            var from = net.minecraft.world.phys.Vec3.atBottomCenterOf(pos);
            if (def.source() instanceof Companion c && c.type.equals("orbit")) {
                float[] size = PlacedBlock.size(placed.definitions(), def);
                if (size != null) from = from.add(0, size[1] * PlacedBlock.scale(def) / 2, 0);
            }
            Particles.emit(def.source().particles, from,
                    -state.getValue(PlacedBlock.FACING).toYRot(), false);
        };
        NeoForge.EVENT_BUS.addListener(CompanionRenderer::tick);
        NeoForge.EVENT_BUS.addListener(CompanionRenderer::submit);
        modBus.addListener(EntityRenderersEvent.AddLayers.class, AdditumClient::addLayers);
    }

    /** The game narrows the view while its own bow is drawn, and only asks for that one. */
    private static void zoomWhileDrawing(ComputeFovModifierEvent event) {
        var player = event.getPlayer();
        if (!player.isUsingItem() || !(player.getUseItem().getItem() instanceof GenericBow)) return;
        float drawn = Math.min(player.getTicksUsingItem() / 20.0f, 1);
        event.setNewFovModifier(Mth.lerp(event.getFovScale(), 1.0f,
                event.getFovModifier() * (1 - drawn * drawn * 0.15f)));
    }

    /** As with its own bow, the game shows no other hand while one is drawn; it only knows its own. */
    private static void oneHandWhileDrawing(RenderHandEvent event) {
        var player = Minecraft.getInstance().player;
        if (player != null && player.isUsingItem() && player.getUseItem().getItem() instanceof GenericBow
                && event.getHand() != player.getUsedItemHand()) {
            event.setCanceled(true);
        }
    }

    private static Definitions wanted;
    private static final List<CompletableFuture<Void>> WAITING = new ArrayList<>();

    /**
     * Draws other definitions. The switch happens on a tick without a resource reload in progress, because MCglTF
     * reads its list of models while reloading. Only the latest request is carried out.
     */
    static CompletableFuture<Void> draw(Definitions definitions) {
        wanted = definitions;
        CompletableFuture<Void> done = new CompletableFuture<>();
        WAITING.add(done);
        return done;
    }

    private static void switchDefinitions(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (wanted == null || minecraft.gui.overlay() instanceof LoadingOverlay) return;
        Definitions.useForDrawing(wanted);
        wanted = null;
        List<CompletableFuture<Void>> waiting = List.copyOf(WAITING);
        WAITING.clear();
        registerModels();
        minecraft.reloadResourcePacks().whenComplete((done, error) -> waiting.forEach(future -> {
            if (error == null) future.complete(null);
            else future.completeExceptionally(error);
        }));
    }

    /** MCglTF loads the registered models on every resource reload. */
    private static void registerModels() {
        Gltf.clear();
        Definitions definitions = Definitions.client();
        for (ArmorSet set : definitions.sets) {
            if (set.model != null) Gltf.register("set_" + set.id);
        }
        for (Companion companion : definitions.companions) {
            if (companion.model != null) Gltf.register("companion_" + companion.id);
        }
        definitions.bodies.forEach((look, body) -> {
            // A creature's own model; a companion's is registered above.
            if (look.startsWith("model:")) Gltf.register(body.mesh());
        });
        for (Definitions.Def def : definitions.byName.values()) {
            if (def.source() instanceof WeaponDef) Gltf.register("weapon_" + def.name());
            // A look of the game set down has no model of its own; the game draws it.
            boolean look = def.source() instanceof Companion c && c.model == null;
            if (def.place() != null && !look) Gltf.register("placed_" + def.name());
        }
    }

    private static void addLayers(EntityRenderersEvent.AddLayers event) {
        for (var skin : event.getSkins()) {
            attach(event.getPlayerRenderer(skin));
            attach(event.getMannequinRenderer(skin));
        }
        // Armor stands, zombies, skeletons, piglins and every other humanoid that can wear armor.
        for (var type : event.getEntityTypes()) {
            Object renderer = event.getRenderer(type);
            attach(renderer);
        }
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void attach(Object renderer) {
        if (renderer instanceof LivingEntityRenderer living && living.getModel() instanceof HumanoidModel<?> model) {
            BodyHider.track(model);
            living.addLayer(new AdditumArmorLayer(living));
        }
    }
}
