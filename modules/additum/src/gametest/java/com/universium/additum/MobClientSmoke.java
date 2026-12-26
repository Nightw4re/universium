package com.universium.additum;

import com.google.gson.Gson;
import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.slf4j.Logger;

/**
 * Plays the client once by itself, without sound and without anyone looking: a new world, the creatures in front of
 * the player, a boss through its phases to its death, and one that has to appear by itself. It writes SMOKE PASSED or
 * FAILED to the log.
 *
 * <p>Creatures of run/smoke/config/additum are shown too. Those with a .glb model must have been drawn with it, which
 * needs MCglTF in run/smoke/mods.
 */
@Mod(value = AdditumMod.ID, dist = Dist.CLIENT)
public final class MobClientSmoke {
    private static final Logger LOG = LogUtils.getLogger();
    private static final String[] SHOWN = {"wandering_keeper", "grave_brute", "storm_warden", "test_cube"};

    private final List<AdditumMob> mobs = new ArrayList<>();
    private final List<AdditumMob> own = new ArrayList<>();
    private int step;
    private int wait = 100;
    private int ticks;
    private int drawn;

    public MobClientSmoke() {
        if (Boolean.getBoolean("additum.smoke")) {
            NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, event -> tick(Minecraft.getInstance()));
        }
    }

    private void tick(Minecraft minecraft) {
        if (step < 0 || minecraft.gui.overlay() != null) return;
        if (++ticks > 3000) finish(minecraft, "FAILED: stuck at step " + step);
        else if (wait-- <= 0) {
            try {
                run(minecraft);
            } catch (Throwable e) {
                LOG.error("SMOKE", e);
                finish(minecraft, "FAILED: " + e);
            }
        }
    }

    private void run(Minecraft minecraft) throws IOException {
        var server = minecraft.getSingleplayerServer();
        switch (step) {
            case 0 -> {
                minecraft.options.pauseOnLostFocus = false;
                minecraft.options.getSoundSourceOptionInstance(SoundSource.MASTER).set(0.0);
                String world = "smoke-" + System.currentTimeMillis();
                LevelSettings settings = new LevelSettings(world, GameType.CREATIVE,
                        new LevelSettings.DifficultySettings(Difficulty.NORMAL, false, false), true,
                        WorldDataConfiguration.DEFAULT);
                minecraft.createWorldOpenFlows().createFreshLevel(world, settings, new WorldOptions(1, false, false),
                        WorldPresets::createTestWorldDimensions, minecraft.gui.screen());
                next(100);
            }
            case 1 -> {
                if (server == null || minecraft.player == null || minecraft.gui.screen() != null) return;
                // Before the examples are added: these are the ones whose models were loaded.
                List<String> configured = List.copyOf(Definitions.local().mobs.keySet());
                MobGameTests.define();
                MobGameTests.defineCube();
                MobDef wild = new Gson().fromJson("""
                        {"id": "test_wild", "look": {"block": "minecraft:hay_block"},
                         "natural": {"chance": 1, "max_nearby": 4}}
                        """, MobDef.class);
                wild.validate();
                server.execute(() -> {
                    var player = server.getPlayerList().getPlayers().get(0);
                    // Only where the player is, so that the choice of biome is tried too.
                    player.level().getBiome(player.blockPosition()).unwrapKey()
                            .ifPresent(biome -> wild.natural.biomes.add(biome.identifier().toString()));
                    Definitions.local().mobs.put(wild.id, wild);
                    player.teleportTo(player.getX(), player.getY(), player.getZ());
                    player.setYRot(0);
                    player.connection.teleport(player.getX(), player.getY(), player.getZ(), 0, 10);
                    for (int i = 0; i < SHOWN.length; i++) {
                        AdditumMob mob = Mobs.spawn(player.level(), SHOWN[i],
                                new Vec3(player.getX() - 6 + i * 4, player.getY(), player.getZ() + 9),
                                EntitySpawnReason.COMMAND);
                        mobs.add(mob);
                    }
                    for (int i = 0; i < configured.size(); i++) {
                        own.add(Mobs.spawn(player.level(), configured.get(i),
                                new Vec3(player.getX() - 2 + i * 2, player.getY(), player.getZ() + 6),
                                EntitySpawnReason.COMMAND));
                    }
                });
                next(100);
            }
            case 2 -> {
                check(mobs.size() == SHOWN.length && mobs.stream().allMatch(mob -> mob != null), "spawned " + mobs);
                check(MobRenderer.drawn > 0, "nothing was drawn");
                for (AdditumMob mob : own) {
                    var body = Definitions.client().bodies.get(mob.look());
                    if (body == null) continue;
                    check(MobRenderer.meshes.contains(body.mesh()), "model of " + mob.definition() + " was not drawn");
                    LOG.info("SMOKE drew {} of {}, hitbox {} x {}", body.mesh(), mob.definition(), mob.getBbWidth(),
                            mob.getBbHeight());
                }
                server.execute(() -> {
                    var level = mobs.get(2).level();
                    mobs.get(2).hurtServer((net.minecraft.server.level.ServerLevel) level,
                            level.damageSources().generic(), 250);
                    mobs.get(1).kill((net.minecraft.server.level.ServerLevel) level);
                });
                drawn = MobRenderer.drawn;
                // Creatures appear every 200 ticks.
                next(250);
            }
            case 3 -> {
                check(mobs.get(2).phase() == 2, "phase " + mobs.get(2).phase());
                check(MobRenderer.drawn > drawn, "drawing stopped");
                check(MobRenderer.failures == 0, MobRenderer.failures + " looks could not be drawn");
                int wild = server.submit(() -> {
                    var player = server.getPlayerList().getPlayers().get(0);
                    return player.level().getEntitiesOfClass(AdditumMob.class, player.getBoundingBox().inflate(96),
                            mob -> mob.definition().equals("test_wild")).size();
                }).join();
                check(wild > 0, "nothing appeared by itself");
                LOG.info("SMOKE {} appeared by themselves", wild);
                finish(minecraft, "PASSED: " + MobRenderer.drawn + " draws");
            }
            default -> {
            }
        }
    }

    private static void check(boolean ok, String what) {
        if (!ok) throw new IllegalStateException(what);
    }

    private void next(int pause) {
        step++;
        wait = pause;
    }

    private void finish(Minecraft minecraft, String result) {
        step = -1;
        LOG.info("SMOKE {}", result);
        minecraft.stop();
    }
}
