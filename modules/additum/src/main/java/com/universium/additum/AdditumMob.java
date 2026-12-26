package com.universium.additum;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.component.DataComponentExactPredicate;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.BossEvent;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.MoveTowardsRestrictionGoal;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RangedAttackGoal;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.RangedAttackMob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.entity.projectile.hurtingprojectile.SmallFireball;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.Merchant;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import java.util.Optional;

/**
 * A creature built from a {@link MobDef}. The entity keeps only the definition's id and its own state; everything
 * else comes from the server's files, so editing a file changes the creatures already in the world.
 */
public class AdditumMob extends PathfinderMob implements RangedAttackMob, Merchant {
    /** What a client draws, as {@link MobDef.Look#shown}; empty until the definition is applied. */
    private static final EntityDataAccessor<String> LOOK =
            SynchedEntityData.defineId(AdditumMob.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Boolean> BABY =
            SynchedEntityData.defineId(AdditumMob.class, EntityDataSerializers.BOOLEAN);
    /** Of a look that is a .glb model, whose size a client may not know yet when it needs it. */
    private static final EntityDataAccessor<Float> WIDTH =
            SynchedEntityData.defineId(AdditumMob.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> HEIGHT =
            SynchedEntityData.defineId(AdditumMob.class, EntityDataSerializers.FLOAT);
    /** So that a client knows a right click is the mob's, and does not use what is in hand. */
    private static final EntityDataAccessor<Boolean> TRADES =
            SynchedEntityData.defineId(AdditumMob.class, EntityDataSerializers.BOOLEAN);

    private String definition = "";
    private boolean applied;
    private boolean fresh = true;
    /** Brought by a command as the friendly kind of a hostile file, or the other way round. */
    private boolean wrongKind;
    private int phase;
    private int shielded;
    private int calm;
    private BlockPos home;
    private final List<UUID> summoned = new ArrayList<>();
    private int[] cooldowns = new int[0];
    private MobDef.Ai mind;
    private ServerBossEvent bar;
    private Player customer;
    private MerchantOffers offers;
    private int offersFrom;
    private long restocked;

    protected AdditumMob(EntityType<? extends AdditumMob> type, Level level) {
        super(type, level);
    }

    /** The hostile kind: the game treats it as a monster. */
    public static final class Hostile extends AdditumMob implements Enemy {
        Hostile(EntityType<? extends AdditumMob> type, Level level) {
            super(type, level);
        }
    }

    static AttributeSupplier.Builder attributes() {
        return Mob.createMobAttributes().add(Attributes.ATTACK_DAMAGE, 3).add(Attributes.ATTACK_KNOCKBACK).add(Attributes.TEMPT_RANGE);
    }

    void define(String id) {
        definition = id;
        applied = false;
    }

    String definition() {
        return definition;
    }

    int phase() {
        return phase;
    }

    private MobDef def() {
        return Definitions.local().mobs.get(definition);
    }

    String look() {
        return entityData.get(LOOK);
    }

    boolean shownAsBaby() {
        return entityData.get(BABY);
    }

    /** However it came: the egg, a command or a saved chunk, it is itself from the start. */
    @Override
    public void onAddedToLevel() {
        super.onAddedToLevel();
        MobDef def = level().isClientSide() ? null : def();
        if (def != null && !applied) {
            // One that was saved keeps the kind it has.
            wrongKind = fresh && def.hostile != this instanceof Hostile;
            apply(def);
        }
    }

    @Override
    public void tick() {
        super.tick();
        // Not on being added: the world is no place to add another from there.
        if (wrongKind && isAlive() && level() instanceof ServerLevel server) changeKind(server);
    }

    /** The type of an entity cannot change, so one of the right type takes its place. */
    private void changeKind(ServerLevel level) {
        wrongKind = false;
        MobDef def = def();
        if (def == null) return;
        var saved = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, level.registryAccess());
        saveWithoutId(saved);
        discard();
        if (def.hostile && level.getDifficulty() == Difficulty.PEACEFUL) return;
        AdditumMob other = (def.hostile ? Mobs.HOSTILE.get() : Mobs.FRIENDLY.get())
                .create(level, EntitySpawnReason.CONVERSION);
        if (other == null) return;
        other.load(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), saved.buildResult()));
        level.addFreshEntity(other);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(LOOK, "");
        builder.define(BABY, false);
        builder.define(WIDTH, Mobs.COMPANION_SIZE);
        builder.define(HEIGHT, Mobs.COMPANION_SIZE);
        builder.define(TRADES, false);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
        super.onSyncedDataUpdated(accessor);
        if (LOOK.equals(accessor) || BABY.equals(accessor) || WIDTH.equals(accessor) || HEIGHT.equals(accessor)) {
            refreshDimensions();
        }
    }

    /** As large as what it looks like; the scale attribute is applied on top by the game. */
    @Override
    protected EntityDimensions getDefaultDimensions(Pose pose) {
        String look = entityData.get(LOOK);
        if (look.startsWith("entity:")) {
            // Server data: a client must survive whatever it says.
            Identifier id = Identifier.tryParse(look.substring(7));
            var type = id == null ? Optional.<EntityType<?>>empty() : BuiltInRegistries.ENTITY_TYPE.getOptional(id);
            if (type.isPresent()) {
                EntityDimensions size = type.get().getDimensions();
                return entityData.get(BABY) ? size.scale(0.5f) : size;
            }
        } else if (look.startsWith("block:")) {
            return EntityDimensions.scalable(1, 1);
        } else if (look.startsWith("companion:") || look.startsWith("model:")) {
            return EntityDimensions.scalable(Definitions.Body.side(entityData.get(WIDTH)),
                    Definitions.Body.side(entityData.get(HEIGHT)));
        }
        return super.getDefaultDimensions(pose);
    }

    /** Takes over everything the definition says for the current phase. */
    private void apply(MobDef def) {
        applied = true;
        if (home == null) home = blockPosition();
        MobDef.Look look = def.lookIn(phase);
        String shown = look.shown();
        Definitions.Body body = Definitions.local().bodies.get(shown);
        entityData.set(WIDTH, body == null ? Mobs.COMPANION_SIZE : body.width());
        entityData.set(HEIGHT, body == null ? Mobs.COMPANION_SIZE : body.height());
        entityData.set(LOOK, shown);
        entityData.set(BABY, look.baby);
        entityData.set(TRADES, !def.trades.isEmpty());
        var values = def.attributesIn(phase);
        set(Attributes.MAX_HEALTH, values.getOrDefault("max_health", 20.0));
        set(Attributes.MOVEMENT_SPEED, values.getOrDefault("movement_speed", 0.25));
        set(Attributes.ATTACK_DAMAGE, values.getOrDefault("attack_damage", 3.0));
        set(Attributes.ATTACK_KNOCKBACK, values.getOrDefault("attack_knockback", 0.0));
        set(Attributes.ARMOR, values.getOrDefault("armor", 0.0));
        set(Attributes.FOLLOW_RANGE, values.getOrDefault("follow_range", 24.0));
        set(Attributes.KNOCKBACK_RESISTANCE, values.getOrDefault("knockback_resistance", 0.0));
        set(Attributes.SCALE, look.scale);
        refreshDimensions();
        if (def.equips() && level() instanceof ServerLevel server) equip(server, def.equipmentIn(phase));
        if (fresh) {
            setHealth(getMaxHealth());
            fresh = false;
        }
        setCustomName(Mobs.name(def));
        think(def.aiIn(phase), !def.abilitiesIn(phase).isEmpty());
        cooldowns = new int[def.abilitiesIn(phase).size()];
        var abilities = def.abilitiesIn(phase);
        for (int i = 0; i < cooldowns.length; i++) cooldowns[i] = (int) (abilities.get(i).every * 20);
        if (def.boss_bar != null && bar == null) {
            bar = new ServerBossEvent(UUID.randomUUID(), getDisplayName(),
                    BossEvent.BossBarColor.valueOf(def.boss_bar.toUpperCase(java.util.Locale.ROOT)),
                    BossEvent.BossBarOverlay.PROGRESS);
        }
    }

    private void equip(ServerLevel level, Map<String, MobDef.Stack> worn) {
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            if (!MobDef.SLOTS.contains(slot.getName())) continue;
            MobDef.Stack wanted = worn.get(slot.getName());
            setItemSlot(slot, wanted == null ? ItemStack.EMPTY
                    : Mobs.stack(level, wanted.item, wanted.definition, wanted.count));
            setDropChance(slot, 0);
        }
    }

    private void set(net.minecraft.core.Holder<Attribute> attribute, double value) {
        AttributeInstance instance = getAttribute(attribute);
        if (instance != null) instance.setBaseValue(value);
    }

    private void think(MobDef.Ai ai, boolean able) {
        mind = ai;
        goalSelector.removeAllGoals(goal -> true);
        targetSelector.removeAllGoals(goal -> true);
        setTarget(null);
        // A bow raised in the phase before is lowered.
        setAggressive(false);
        if (ai.stay_within > 0) setHomeTo(home, ai.stay_within);
        else clearHome();

        if (ai.swim) goalSelector.addGoal(0, new FloatGoal(this));
        for (String from : ai.flee) {
            goalSelector.addGoal(1, new AvoidEntityGoal<>(this, LivingEntity.class, 8, 1.1, 1.35,
                    other -> matches(from, other)));
        }
        if (ai.panic) goalSelector.addGoal(1, new PanicGoal(this, 1.3));
        if (ai.attack.equals("melee")) goalSelector.addGoal(2, new MeleeAttackGoal(this, ai.attack_speed, true));
        if (ai.attack.equals("ranged")) {
            goalSelector.addGoal(2, new RangedAttackGoal(this, ai.attack_speed, (int) (ai.shot_every * 20), 15));
        }
        if (ai.follows != null) {
            BuiltInRegistries.ITEM.getOptional(Identifier.parse(ai.follows)).ifPresent(item ->
                    goalSelector.addGoal(3, new TemptGoal(this, 1.1, stack -> stack.is(item), false)));
        }
        if (ai.stay_within > 0) goalSelector.addGoal(5, new MoveTowardsRestrictionGoal(this, 1));
        if (ai.wander > 0) goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, ai.wander));
        if (ai.look_at_players) {
            goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 8));
            goalSelector.addGoal(9, new RandomLookAroundGoal(this));
        }

        // Turning on whoever hurt it is for one that can do something about it; others would only stop trading.
        if (ai.retaliate && (able || !ai.attack.equals("none"))) targetSelector.addGoal(1, new Retaliate(this, ai.alert_allies));
        for (String target : ai.targets) {
            if (target.equals("players")) {
                targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
            } else {
                targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, LivingEntity.class, 10, true, false,
                        (other, level) -> matches(target, other)));
            }
        }
    }

    private boolean matches(String what, LivingEntity other) {
        if (other == this || other instanceof AdditumMob mob && mob.definition.equals(definition)) return false;
        return switch (what) {
            case "players" -> other instanceof Player player && !player.isCreative() && !player.isSpectator();
            case "monsters" -> other instanceof Enemy;
            default -> BuiltInRegistries.ENTITY_TYPE.getKey(other.getType()).equals(Identifier.parse(what));
        };
    }

    /** Fighting back; others of the same definition, not of the same class, may join. */
    private static final class Retaliate extends HurtByTargetGoal {
        Retaliate(AdditumMob mob, boolean alert) {
            super(mob);
            if (alert) setAlertOthers();
        }

        @Override
        protected void alertOther(Mob other, LivingEntity target) {
            if (other instanceof AdditumMob ally && ally.definition.equals(((AdditumMob) mob).definition)) {
                super.alertOther(other, target);
            }
        }
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        MobDef def = def();
        if (def == null) return;
        if (!applied) apply(def);
        if (shielded > 0) shielded--;
        // The game's ranged goal does not say it is aiming; without this a bow is held but never raised.
        if (mind.attack.equals("ranged")) setAggressive(getTarget() != null);
        advance(level, def);
        calm(def);
        if (customer != null) {
            if (customer.containerMenu instanceof MerchantMenu && stillValid(customer)) {
                getNavigation().stop();
                getLookControl().setLookAt(customer);
            } else {
                customer = null;
            }
        }
        abilities(level, def);
        if (bar != null) bar.setProgress(getHealth() / getMaxHealth());
    }

    private void advance(ServerLevel level, MobDef def) {
        if (!isAlive()) return;
        int next = def.phaseAt(getHealth() / getMaxHealth(), phase);
        if (next == phase) return;
        float part = getHealth() / getMaxHealth();
        phase = next;
        MobDef.Phase entered = def.phases.get(next - 1);
        apply(def);
        // A phase may change the maximum; the part of it that is left stays.
        setHealth(part * getMaxHealth());
        shielded = (int) (entered.invulnerable * 20);
        if (entered.message != null) {
            for (ServerPlayer player : level.players()) {
                if (player.distanceToSqr(this) < 48 * 48) {
                    player.sendSystemMessage(Component.literal(entered.message));
                }
            }
        }
        if (entered.sound != null) {
            playSound(SoundEvent.createVariableRangeEvent(Identifier.parse(entered.sound)), 1, 1);
        }
    }

    /** A fight that was broken off starts over. */
    private void calm(MobDef def) {
        if (def.reset_after <= 0 || getTarget() != null || (phase == 0 && getHealth() >= getMaxHealth())) {
            calm = 0;
            return;
        }
        if (++calm < def.reset_after * 20) return;
        calm = 0;
        phase = 0;
        shielded = 0;
        apply(def);
        setHealth(getMaxHealth());
        getNavigation().stop();
        teleportTo(home.getX() + 0.5, home.getY(), home.getZ() + 0.5);
    }

    private void abilities(ServerLevel level, MobDef def) {
        var abilities = def.abilitiesIn(phase);
        if (abilities.size() != cooldowns.length) return;
        LivingEntity target = getTarget();
        for (int i = 0; i < cooldowns.length; i++) {
            if (cooldowns[i] > 0) {
                cooldowns[i]--;
                continue;
            }
            MobDef.Ability ability = abilities.get(i);
            if (target == null || !target.isAlive() || distanceTo(target) > ability.range) continue;
            if (use(level, ability, target)) cooldowns[i] = (int) (ability.every * 20);
        }
    }

    private boolean use(ServerLevel level, MobDef.Ability ability, LivingEntity target) {
        switch (ability.type) {
            case "area" -> {
                for (LivingEntity other : level.getEntitiesOfClass(LivingEntity.class,
                        getBoundingBox().inflate(ability.range), e -> e != this && e.distanceTo(this) <= ability.range
                                && (e == target || mind.targets.stream().anyMatch(t -> matches(t, e))))) {
                    other.hurtServer(level, damageSources().mobAttack(this), ability.damage);
                }
            }
            case "shoot" -> shoot(level, target, ability.projectile);
            case "dash" -> {
                Vec3 towards = target.position().subtract(position()).normalize();
                setDeltaMovement(towards.x * 1.4, 0.35, towards.z * 1.4);
                needsSync = true;
            }
            case "effect" -> BuiltInRegistries.MOB_EFFECT.get(Identifier.parse(ability.effect)).ifPresent(effect ->
                    target.addEffect(new MobEffectInstance(effect, (int) (ability.seconds * 20), ability.amplifier),
                            this));
            case "heal" -> {
                if (getHealth() >= getMaxHealth()) return false;
                heal(ability.amount);
            }
            case "summon" -> {
                return summon(level, ability);
            }
            default -> {
                return false;
            }
        }
        return true;
    }

    private boolean summon(ServerLevel level, MobDef.Ability ability) {
        summoned.removeIf(id -> {
            Entity entity = level.getEntity(id);
            return entity == null || !entity.isAlive();
        });
        boolean any = false;
        for (int i = 0; i < ability.count && summoned.size() < ability.max; i++) {
            BlockPos at = blockPosition().offset(random.nextInt(5) - 2, 0, random.nextInt(5) - 2);
            if (!level.getBlockState(at).getCollisionShape(level, at).isEmpty()) at = blockPosition();
            Entity entity;
            if (Definitions.local().mobs.containsKey(ability.summon)) {
                entity = Mobs.spawn(level, ability.summon, Vec3.atBottomCenterOf(at), EntitySpawnReason.MOB_SUMMONED);
            } else {
                var type = BuiltInRegistries.ENTITY_TYPE.getOptional(Identifier.parse(ability.summon)).orElse(null);
                entity = type == null ? null : type.spawn(level, at, EntitySpawnReason.MOB_SUMMONED);
            }
            if (entity == null) break;
            if (entity instanceof Mob mob && getTarget() != null) mob.setTarget(getTarget());
            summoned.add(entity.getUUID());
            any = true;
        }
        return any;
    }

    private void shoot(ServerLevel level, LivingEntity target, String what) {
        double x = target.getX() - getX();
        double z = target.getZ() - getZ();
        double y = target.getY(0.33) - getEyeY();
        if (what.equals("fireball")) {
            SmallFireball ball = new SmallFireball(level, this, new Vec3(x, y, z).normalize());
            ball.setPos(getX(), getEyeY(), getZ());
            level.addFreshEntity(ball);
        } else {
            Arrow arrow = new Arrow(level, this, new ItemStack(Items.ARROW), null);
            y = target.getY(0.33) - arrow.getY();
            Projectile.spawnProjectileUsingShoot(arrow, level, new ItemStack(Items.ARROW), x,
                    y + Math.sqrt(x * x + z * z) * 0.2, z, 1.6f, 6);
        }
    }

    @Override
    public void performRangedAttack(LivingEntity target, float power) {
        if (level() instanceof ServerLevel server) shoot(server, target, "arrow");
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        if (shielded > 0 && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return false;
        return super.hurtServer(level, source, damage);
    }

    @Override
    public boolean fireImmune() {
        MobDef def = level().isClientSide() ? null : def();
        return def != null && def.fire_immune || super.fireImmune();
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        MobDef def = def();
        return def != null && !def.persistent;
    }

    @Override
    protected int getBaseExperienceReward(ServerLevel level) {
        MobDef def = def();
        return def == null ? 0 : def.xp;
    }

    @Override
    protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean byPlayer) {
        super.dropCustomDeathLoot(level, source, byPlayer);
        MobDef def = def();
        if (def == null) return;
        for (MobDef.Reward reward : def.drops) {
            if (random.nextFloat() >= reward.chance) continue;
            int count = reward.min + random.nextInt(reward.max - reward.min + 1);
            for (int i = 0; i < count; ) {
                ItemStack stack = Mobs.stack(level, reward.item, reward.definition, count - i);
                if (stack.isEmpty()) break;
                i += stack.getCount();
                spawnAtLocation(level, stack);
            }
        }
    }

    // Trading

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (level().isClientSide()) {
            return entityData.get(TRADES) && isAlive() ? InteractionResult.SUCCESS : super.mobInteract(player, hand);
        }
        MobDef def = def();
        if (def == null || def.trades.isEmpty() || !isAlive() || getTarget() != null || customer != null) {
            return super.mobInteract(player, hand);
        }
        MerchantOffers current = getOffers();
        if (current.isEmpty()) return super.mobInteract(player, hand);
        customer = player;
        openTradingScreen(player, getDisplayName(), 1);
        return InteractionResult.SUCCESS_SERVER;
    }

    @Override
    public MerchantOffers getOffers() {
        MobDef def = def();
        if (def == null || !(level() instanceof ServerLevel server)) return new MerchantOffers();
        int from = Mobs.tradesRevision(def);
        if (offers == null || offersFrom != from) {
            offers = new MerchantOffers();
            offersFrom = from;
            restocked = server.getGameTime();
            for (MobDef.Trade trade : def.trades) {
                Optional<ItemCost> first = cost(server, trade.buy);
                ItemStack sold = Mobs.stack(server, trade.sell.item, trade.sell.definition, trade.sell.count);
                Optional<ItemCost> second = trade.buy2 == null ? Optional.empty() : cost(server, trade.buy2);
                if (first.isEmpty() || sold.isEmpty() || trade.buy2 != null && second.isEmpty()) continue;
                offers.add(new MerchantOffer(first.get(), second, sold, trade.uses, trade.xp, 0));
            }
        } else if (server.getGameTime() - restocked >= (long) (def.restock * 20)) {
            offers.forEach(MerchantOffer::resetUses);
            restocked = server.getGameTime();
        }
        return offers;
    }

    /** A cost that names a definition takes only that item, not any other made of the same generic item. */
    private static Optional<ItemCost> cost(ServerLevel level, MobDef.Stack wanted) {
        ItemStack stack = Mobs.stack(level, wanted.item, wanted.definition, wanted.count);
        if (stack.isEmpty()) return Optional.empty();
        ItemCost cost = new ItemCost(stack.getItem(), wanted.count);
        if (wanted.definition != null) {
            cost = new ItemCost(cost.item(), wanted.count, DataComponentExactPredicate.builder()
                    .expect(AdditumMod.DEFINITION.get(), wanted.definition).build());
        }
        return Optional.of(cost);
    }

    @Override
    public void setTradingPlayer(Player player) {
        customer = player;
    }

    @Override
    public Player getTradingPlayer() {
        return customer;
    }

    @Override
    public void overrideOffers(MerchantOffers offers) {
    }

    @Override
    public void notifyTrade(MerchantOffer offer) {
        offer.increaseUses();
        if (offer.getXp() > 0 && offer.shouldRewardExp() && level() instanceof ServerLevel server) {
            ExperienceOrb.award(server, position().add(0, 0.5, 0), offer.getXp());
        }
    }

    @Override
    public void notifyTradeUpdated(ItemStack stack) {
    }

    @Override
    public int getVillagerXp() {
        return 0;
    }

    @Override
    public void overrideXp(int xp) {
    }

    @Override
    public boolean showProgressBar() {
        return false;
    }

    @Override
    public SoundEvent getNotifyTradeSound() {
        return net.minecraft.sounds.SoundEvents.VILLAGER_YES;
    }

    @Override
    public boolean isClientSide() {
        return level().isClientSide();
    }

    @Override
    public boolean stillValid(Player player) {
        return isAlive() && !isRemoved() && player.isAlive() && distanceToSqr(player) < 64;
    }

    // Boss bar

    @Override
    public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        MobDef def = def();
        if (!applied && def != null) apply(def);
        if (bar != null) bar.addPlayer(player);
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        if (bar != null) bar.removePlayer(player);
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        customer = null;
        if (bar != null) bar.removeAllPlayers();
    }

    @Override
    public void remove(Entity.RemovalReason reason) {
        super.remove(reason);
        if (bar != null) bar.removeAllPlayers();
    }

    // Saving

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putString("definition", definition);
        if (fresh) return;
        output.putInt("phase", phase);
        output.putInt("shielded", shielded);
        output.store("home", BlockPos.CODEC, home);
        output.store("summoned", UUIDUtil.CODEC.listOf(), summoned);
        if (offers != null) {
            output.store("offers", MerchantOffers.CODEC, offers);
            output.putInt("offers_from", offersFrom);
            output.putLong("restocked", restocked);
        }
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        define(input.getStringOr("definition", ""));
        fresh = input.getInt("phase").isEmpty();
        phase = input.getIntOr("phase", 0);
        MobDef def = def();
        if (def != null) phase = Math.min(phase, def.phases.size());
        shielded = input.getIntOr("shielded", 0);
        home = input.read("home", BlockPos.CODEC).orElse(null);
        summoned.clear();
        input.read("summoned", UUIDUtil.CODEC.listOf()).ifPresent(summoned::addAll);
        offers = input.read("offers", MerchantOffers.CODEC).orElse(null);
        offersFrom = input.getIntOr("offers_from", 0);
        restocked = input.getLongOr("restocked", 0);
    }
}
