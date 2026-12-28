package com.universium.additum;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.world.item.ItemStack;

/** Hides the wearer's own body parts that a worn piece replaces ("hide" in the set definition). */
public final class BodyHider {
    /** Only the wearer's own models; vanilla armor on other slots uses separate models and stays untouched. */
    private static final Map<HumanoidModel<?>, Set<ModelPart>> MODELS = new WeakHashMap<>();

    /** Parts made thinner for the model last set up; the armor itself must not get thinner with them. */
    private static final Map<HumanoidModel<?>, Set<ModelPart>> SHRUNK = new WeakHashMap<>();

    static boolean shrunk(HumanoidModel<?> model, ModelPart part) {
        return SHRUNK.getOrDefault(model, Set.of()).contains(part);
    }

    static void track(HumanoidModel<?> model) {
        MODELS.putIfAbsent(model, new HashSet<>());
    }

    public static void apply(HumanoidModel<?> model, HumanoidRenderState state) {
        Set<ModelPart> hidden = MODELS.get(model);
        if (hidden == null) return;
        // Models are shared between entities, so undo what was hidden for the previous one.
        // Spectator visibility is set by the game itself and must not be overridden.
        boolean spectator = state instanceof AvatarRenderState avatar && avatar.isSpectator;
        if (!spectator) hidden.forEach(part -> part.visible = true);
        hidden.clear();
        Set<ModelPart> shrunk = SHRUNK.computeIfAbsent(model, key -> new HashSet<>());
        shrunk.forEach(part -> part.xScale = part.zScale = 1);
        shrunk.clear();
        if (spectator || state.isBaby) return;
        List<Definitions.Def> worn = new ArrayList<>();
        for (ItemStack stack : List.of(state.headEquipment, state.chestEquipment, state.legsEquipment,
                state.feetEquipment)) {
            add(worn, stack);
        }
        for (var piece : worn) {
            for (String bone : piece.piece().hide) {
                ModelPart part = AdditumArmorLayer.bone(model, bone);
                if (!covered(worn, piece.set(), bone)) {
                    // Something of the body has to stay, or there would be a hole; thin, the armor covers it.
                    if (piece.set().shrink < 1) {
                        part.xScale = part.zScale = piece.set().shrink;
                        shrunk.add(part);
                    }
                    continue;
                }
                if (part.visible) {
                    part.visible = false;
                    hidden.add(part);
                }
            }
        }
    }

    /** True when everything the set draws on this bone is drawn by what is worn, so no hole is left. */
    private static boolean covered(List<Definitions.Def> worn, ArmorSet set, String bone) {
        // A node listed in two pieces (a waist, say) is there when either of them is worn.
        return set.pieces.values().stream()
                .flatMap(piece -> piece.parts.stream())
                .filter(part -> part.bone.equals(bone))
                .allMatch(part -> worn.stream().anyMatch(other -> other.set() == set
                        && other.piece().parts.stream().anyMatch(own -> own.node.equals(part.node))));
    }

    private static void add(List<Definitions.Def> worn, ItemStack stack) {
        if (stack.isEmpty()) return;
        Definitions.Def def = GenericItem.definition(Definitions.client(), stack);
        if (def == null || def.piece() == null) return;
        // Never remove a body part while there is no model to take its place.
        if (Gltf.ready("set_" + def.set().id)) worn.add(def);
    }
}
