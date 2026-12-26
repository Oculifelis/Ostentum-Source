package com.ostentum.entity;

import com.fundamentum.summon.Summons;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jetbrains.annotations.Nullable;

import java.lang.reflect.Field;
import java.util.EnumSet;

/**
 * Amberback: a hatchling sauropod pet from the Amber Egg. It walks after its player (Fundamentum's summon keeper does the
 * following, and only puts it back beside its player when it is lost more than the summon's leash away), never targets or
 * hurts anything and cannot be hurt. Left standing it sits down after five seconds and falls
 * asleep after thirty, or as soon as its player sleeps.
 * <p>It also banks experience: orbs that land near it drift into its amber spikes, which turn from amber to experience
 * green in four steps as it fills, up to a cap. An orb is left alone when another player stands closer to it than the
 * pet does. Its player gets the whole bank back as orbs by using it with an empty hand while sneaking. The bank lives
 * on its player (summoned pets are never saved), so a dismissed and recalled pet keeps it, and every pet of one player
 * shares it. Cap, reach, seek range and the pause after a payout come from {@code ostentum/pets/amberback.json}.
 */
public class Amberback extends PathfinderMob {
    private static final EntityDataAccessor<Byte> POSE = SynchedEntityData.defineId(Amberback.class, EntityDataSerializers.BYTE);
    /** How full the bank is, 0 (empty, pure amber) to 4 (full, pure experience green). */
    private static final EntityDataAccessor<Byte> XP_STAGE = SynchedEntityData.defineId(Amberback.class, EntityDataSerializers.BYTE);
    public static final int XP_STAGES = 5;
    private static final String PET = "amberback", BANK = "ostentum:amberback_xp";
    private static final Field ORB_COUNT = orbCountField();
    private static final int SIT_AFTER = 100, SLEEP_AFTER = 600;
    private static final float BLEND = 1F / 20F;

    private int still;
    /** The bank as last seen, kept in the pet's own save too; its player's copy wins whenever its player is around. */
    private int stored;
    /** Ticks left before it takes orbs again, so a payout flies to its player instead of straight back. */
    private int pause;
    private float sit, sitPrev, sleep, sleepPrev;
    /** The orb it is walking to, if any; while set, the summon keeper's pull toward its player waits. */
    private @Nullable ExperienceOrb chase;

    public Amberback(EntityType<? extends Amberback> type, Level level) {
        super(type, level);
        this.setPermanentlyInvulnerable(true);
    }

    static AttributeSupplier.Builder attributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 20.0).add(Attributes.MOVEMENT_SPEED, 0.3);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(3, new SeekOrbs());
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8.0F));
        this.goalSelector.addGoal(7, new RandomLookAroundGoal(this));
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(POSE, (byte) 0);
        builder.define(XP_STAGE, (byte) 0);
    }

    /** It never picks a target, whatever asks it to. */
    @Override
    public void setTarget(@Nullable LivingEntity target) {
        super.setTarget(null);
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide()) {
            int pose = this.entityData.get(POSE);
            sitPrev = sit;
            sleepPrev = sleep;
            sit = approach(sit, pose >= 1 ? 1F : 0F);
            sleep = approach(sleep, pose == 2 ? 1F : 0F);
            return;
        }
        boolean moving = this.getDeltaMovement().horizontalDistanceSqr() > 2.5E-4 || !this.getNavigation().isDone();
        still = moving ? 0 : still + 1;
        ServerPlayer owner = Summons.owner(this);
        byte pose = 0;
        if (!moving) {
            if (still > SLEEP_AFTER || owner != null && owner.isSleeping()) {
                pose = 2;
            } else if (still > SIT_AFTER) {
                pose = 1;
            }
        }
        if (this.entityData.get(POSE) != pose) {
            this.entityData.set(POSE, pose);
        }
        if (owner != null) {
            stored = bank(owner);
        }
        if (pause > 0) {
            pause--;
        } else if (this.level() instanceof ServerLevel level) {
            gather(level, owner);
        }
        int cap = cap();
        byte stage = (byte) (stored <= 0 ? 0 : stored >= cap ? XP_STAGES - 1 : 1 + (int) ((long) stored * (XP_STAGES - 2) / cap));
        if (this.entityData.get(XP_STAGE) != stage) {
            this.entityData.set(XP_STAGE, stage);
        }
    }

    private static int cap() {
        return Math.max(1, PetData.get(PET, "xp_cap", 1395));
    }

    /** Its own path finder, which lets an orb it is walking to win over the summon keeper's every-tick call to its player. */
    @Override
    protected PathNavigation createNavigation(Level level) {
        return new GroundPathNavigation(this, level) {
            @Override
            public boolean moveTo(Entity entity, double speed) {
                return chase == null && super.moveTo(entity, speed);
            }
        };
    }

    /** Whether it may take {@code orb}: no player other than its own stands closer to the orb than {@code dist}. */
    private boolean mayTake(ServerLevel level, ExperienceOrb orb, double dist, @Nullable ServerPlayer owner) {
        return level.getNearestPlayer(orb.getX(), orb.getY(), orb.getZ(), dist,
            player -> player != owner && !player.isSpectator()) == null;
    }

    /** Walks to the nearest orb it may take while it has room and its player is close; banking happens in {@link #gather}. */
    private final class SeekOrbs extends Goal {
        private int repath;

        SeekOrbs() {
            this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
        }

        private boolean ready() {
            if (pause > 0 || stored >= cap() || !(level() instanceof ServerLevel)) {
                return false;
            }
            ServerPlayer owner = Summons.owner(Amberback.this);
            double range = PetData.get(PET, "seek_owner_range", 20.0);
            return owner == null || distanceToSqr(owner) < range * range;
        }

        @Override
        public boolean canUse() {
            if (tickCount % 5 != 0 || !ready()) {
                return false;
            }
            ServerLevel level = (ServerLevel) level();
            ServerPlayer owner = Summons.owner(Amberback.this);
            double seek = PetData.get(PET, "seek_radius", 12.0);
            ExperienceOrb best = null;
            double bestDist = seek * seek;
            for (ExperienceOrb orb : level.getEntitiesOfClass(ExperienceOrb.class, getBoundingBox().inflate(seek))) {
                double d = distanceToSqr(orb);
                if (!orb.isRemoved() && d < bestDist && mayTake(level, orb, Math.sqrt(d), owner)) {
                    best = orb;
                    bestDist = d;
                }
            }
            chase = best;
            return best != null;
        }

        @Override
        public boolean canContinueToUse() {
            double seek = PetData.get(PET, "seek_radius", 12.0) + 4.0;
            return chase != null && !chase.isRemoved() && ready() && distanceToSqr(chase) < seek * seek;
        }

        @Override
        public void start() {
            repath = 0;
        }

        @Override
        public void stop() {
            chase = null;
            getNavigation().stop();
        }

        @Override
        public void tick() {
            if (chase == null) {
                return;
            }
            getLookControl().setLookAt(chase, 30.0F, 30.0F);
            if (--repath <= 0) {
                repath = 10;
                getNavigation().moveTo(chase.getX(), chase.getY(), chase.getZ(), 1.25);
            }
        }
    }

    /** Pulls in nearby orbs and banks those that reach it, up to the cap; the rest of a split orb is dropped again. */
    private void gather(ServerLevel level, @Nullable ServerPlayer owner) {
        int room = cap() - stored;
        if (room <= 0) {
            return;
        }
        double reach = PetData.get(PET, "absorb_radius", 3.0);
        Vec3 heart = this.position().add(0, this.getBbHeight() * 0.6, 0);
        int gained = 0;
        for (ExperienceOrb orb : level.getEntitiesOfClass(ExperienceOrb.class, this.getBoundingBox().inflate(reach))) {
            if (orb.isRemoved() || room <= 0) {
                continue;
            }
            Vec3 to = heart.subtract(orb.position());
            double dist = to.length();
            if (dist > reach) {
                continue;
            }
            if (!mayTake(level, orb, dist, owner)) {
                continue;
            }
            if (dist > 0.9) {
                orb.setDeltaMovement(orb.getDeltaMovement().scale(0.6).add(to.scale(0.18 / dist)));
                continue;
            }
            int total = orb.getValue() * orbCount(orb);
            int take = Math.min(total, room);
            orb.discard();
            if (total > take) {
                ExperienceOrb.award(level, orb.position(), total - take);
            }
            room -= take;
            gained += take;
        }
        if (gained > 0) {
            setBank(owner, stored + gained);
            level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.NEUTRAL, 0.1F,
                (this.random.nextFloat() - this.random.nextFloat()) * 0.35F + 0.9F);
        }
    }

    /** Sneaking with an empty hand, its player takes the whole bank back as orbs. */
    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND || !player.isShiftKeyDown() || !player.getItemInHand(hand).isEmpty()) {
            return super.mobInteract(player, hand);
        }
        if (this.level() instanceof ServerLevel level && player == Summons.owner(this)) {
            int amount = bank((ServerPlayer) player);
            if (amount > 0) {
                setBank((ServerPlayer) player, 0);
                pause = Math.max(0, PetData.get(PET, "drain_cooldown", 100));
                ExperienceOrb.award(level, this.position().add(0, this.getBbHeight() * 0.6, 0), amount);
                this.entityData.set(XP_STAGE, (byte) 0);
            }
        }
        return InteractionResult.SUCCESS;
    }

    private static int bank(ServerPlayer owner) {
        return Math.max(0, owner.getPersistentData().getIntOr(BANK, 0));
    }

    private void setBank(@Nullable ServerPlayer owner, int amount) {
        stored = Math.max(0, amount);
        if (owner != null) {
            owner.getPersistentData().putInt(BANK, stored);
        }
    }

    private static int orbCount(ExperienceOrb orb) {
        try {
            return ORB_COUNT == null ? 1 : Math.max(1, ORB_COUNT.getInt(orb));
        } catch (ReflectiveOperationException | RuntimeException e) {
            return 1;
        }
    }

    /** An orb merged from several stands for its count of pickups; the field is private, so it is read by name. */
    private static @Nullable Field orbCountField() {
        for (String name : new String[] {"count", "f_147072_"}) {
            try {
                Field f = ExperienceOrb.class.getDeclaredField(name);
                f.setAccessible(true);
                return f;
            } catch (ReflectiveOperationException | RuntimeException ignored) {
                // try the next name
            }
        }
        return null;
    }

    /** How full its bank is, 0 (empty) to 4 (full), for its spikes. */
    public int xpStage() {
        return Mth.clamp(this.entityData.get(XP_STAGE), 0, XP_STAGES - 1);
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putInt("xp", stored);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        stored = Math.max(0, input.getIntOr("xp", 0));
    }

    private static float approach(float v, float target) {
        return v < target ? Math.min(target, v + BLEND) : Math.max(target, v - BLEND);
    }

    /** How far it has sat down, 0..1, smoothed between ticks. */
    public float sit(float partial) {
        return Mth.lerp(partial, sitPrev, sit);
    }

    /** How far it has fallen asleep, 0..1, smoothed between ticks. */
    public float sleep(float partial) {
        return Mth.lerp(partial, sleepPrev, sleep);
    }

    @Override
    public boolean isPickable() {
        return true;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean isAttackable() {
        return false;
    }
}
