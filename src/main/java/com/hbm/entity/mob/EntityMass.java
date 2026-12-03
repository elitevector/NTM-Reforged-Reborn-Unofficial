// SPDX-FileCopyrightText: HbmMods (The Bobcat)
// SPDX-FileCopyrightText: 2026 SecretAgent12
// SPDX-License-Identifier: LGPL-3.0-only

package com.hbm.entity.mob;

import com.hbm.api.entity.IResistanceProvider;
import com.hbm.items.weapon.sedna.factory.ConfettiUtil;
import com.hbm.lib.ModDamageTypes;
import com.hbm.particle.helper.ParticleCreators;
import com.hbm.sound.ModSounds;
import com.hbm.util.EntityDamageUtil;
import com.hbm.util.EnumUtil;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import com.hbm.backport.compat.MobCompat;

public class EntityMass extends MobCompat implements Enemy, IResistanceProvider {

    public int homeX;
    public int homeY = -1;
    public int homeZ;

    public int moveTimer;
    /** null = ForgeDirection.UNKNOWN */
    public @Nullable Direction moveDir = null;

    public List<MassFragment> frags = new ArrayList<>();

    public EntityMass(EntityType<? extends EntityMass> type, Level level) {
        super(type, level);
        this.noPhysics = true;

        for (int i = 0; i < 250; i++) {
            MassFragmentType fragType =
                    EnumUtil.grabEnumSafely(
                            MassFragmentType.class,
                            random.nextInt(MassFragmentType.values().length));
            frags.add(new MassFragment(fragType, random));
        }
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes();
    }

    @Override
    protected void checkFallDamage(double ya, boolean onGround, BlockState onState, BlockPos pos) {}

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    public boolean onClimbable() {
        return false;
    }

    @Override
    public void push(double x, double y, double z) {}

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    public void die(DamageSource source) {}

    @Override
    public void travel(Vec3 travelVector) {
        this.move(MoverType.SELF, this.getDeltaMovement());
        this.setDeltaMovement(this.getDeltaMovement().scale(0.9));
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        if (source.getEntity() instanceof Player) this.discard(); // debug
        return false;
    }

    @Override
    protected void doPush(Entity touching) {
        touching.push(this);

        if (touching instanceof LivingEntity living && touching.isAlive()) {
            EntityDamageUtil.attackEntityFromNT(
                    living,
                    level().damageSources().source(ModDamageTypes.BLENDER),
                    1_000F,
                    true,
                    false,
                    0F,
                    1000F,
                    2F);
            if (!touching.isAlive()) ConfettiUtil.gib(living);
        }
    }

    @Override
    public void aiStep() {
        super.aiStep();

        if (level().isClientSide()) {
            for (MassFragment frag : this.frags) frag.updateMovement();

        } else {

            // 1.7.10 spawns the sweat client side; here the server sends it
            if (random.nextInt(40) == 0) {
                ParticleCreators.sweat(
                        level(), this, Blocks.REDSTONE_BLOCK.defaultBlockState(), 5);
            }

            // entity following
            if (this.getTarget() != null) {
                LivingEntity target = this.getTarget();
                Vec3 vec =
                        new Vec3(
                                target.getX() - getX(),
                                target.getY() - getY(),
                                target.getZ() - getZ());
                if (vec.length() > 1) {
                    vec = vec.normalize().scale(0.25);
                    this.setDeltaMovement(vec);
                }

                // patrol
            } else {

                this.moveTimer--;

                if (this.moveTimer <= 0) {
                    Direction newDir = Direction.from3DDataValue(random.nextInt(6));
                    if (moveDir == null || newDir != moveDir.getOpposite()) {
                        this.moveDir = newDir;
                        this.moveTimer = 100 + random.nextInt(200);
                    }

                    if (random.nextInt(3) == 0
                            && level().getHeight(
                                            Heightmap.Types.WORLD_SURFACE,
                                            (int) Math.floor(getX()),
                                            (int) Math.floor(getZ()))
                                    < getY() - 2) {
                        this.moveDir = Direction.DOWN;
                    }
                }

                if (homeY < 0) {
                    this.homeX = (int) Math.floor(getX());
                    this.homeY = (int) Math.floor(getY());
                    this.homeZ = (int) Math.floor(getZ());
                }

                int range = 50;

                if (getY() > homeY + range) this.moveDir = Direction.DOWN;
                else if (getY() < homeY - range) this.moveDir = Direction.UP;
                else if (getX() > homeX + range) this.moveDir = Direction.WEST;
                else if (getX() < homeX - range) this.moveDir = Direction.EAST;
                else if (getZ() > homeZ + range) this.moveDir = Direction.NORTH;
                else if (getZ() < homeZ - range) this.moveDir = Direction.SOUTH;

                if (this.getY() < 0) this.moveDir = Direction.UP;

                int offX = moveDir == null ? 0 : moveDir.getStepX();
                int offY = moveDir == null ? 0 : moveDir.getStepY();
                int offZ = moveDir == null ? 0 : moveDir.getStepZ();
                this.setDeltaMovement(offX * 0.2, offY * 0.2, offZ * 0.2);

                // break intersecting blocks
                if ((this.tickCount + this.getId()) % 10 == 0) {
                    int x = (int) Math.floor(getX());
                    int y = (int) Math.floor(getY() + 1.5);
                    int z = (int) Math.floor(getZ());

                    for (int i = x - 1; i <= x + 1; i++) {
                        for (int j = y - 1; j <= y + 1; j++) {
                            for (int k = z - 1; k <= z + 1; k++) {
                                if (j > 0) level().destroyBlock(new BlockPos(i, j, k), false);
                            }
                        }
                    }
                }
            }

            if ((this.tickCount + this.getId()) % 100 == 0)
                level().playSound(
                                null,
                                getX(),
                                getY(),
                                getZ(),
                                ModSounds.MASS_SCREAM.get(),
                                SoundSource.HOSTILE,
                                10F,
                                1F);
            if (random.nextInt(2) == 0)
                level().playSound(
                                null,
                                getX(),
                                getY(),
                                getZ(),
                                ModSounds.ASSEMBLER_STRIKE.get(),
                                SoundSource.HOSTILE,
                                1F,
                                0.5F + random.nextFloat() * 0.25F);
            if (random.nextInt(20) == 0)
                level().playSound(
                                null,
                                getX(),
                                getY(),
                                getZ(),
                                ModSounds.CRATE_BREAK.get(),
                                SoundSource.HOSTILE,
                                1F,
                                0.5F + random.nextFloat() * 0.25F);
        }
    }

    /** 1.7.10 updateEntityActionState (AI disabled): target the first visible player. */
    @Override
    protected void customServerAiStep(ServerLevel level) {

        LivingEntity target = this.getTarget();

        if (target != null) {
            if (this.distanceToSqr(target) > 150 * 150) this.setTarget(null);
            if (!target.isAlive()) this.setTarget(null);
        }

        if (this.tickCount % 20 == 0 && this.getTarget() == null) {

            List<Player> players =
                    level.getEntitiesOfClass(Player.class, this.getBoundingBox().inflate(150));
            for (Player player : players) {
                if (this.hasLineOfSight(player)) {
                    this.setTarget(player);
                    break;
                }
            }
        }
    }

    public static class MassFragment {

        public MassFragmentType type;
        public double posX;
        public double posY;
        public double posZ;
        public double prevX;
        public double prevY;
        public double prevZ;
        public double targetX;
        public double targetY;
        public double targetZ;
        public RandomSource rand;
        public double yaw;
        public double pitch;
        public double roll;
        public double prevYaw;
        public double prevPitch;
        public double prevRoll;
        public double yawSpeed;
        public double pitchSpeed;
        public double rollSpeed;

        public static final double SPEED = 0.05D; // per-axis speed of parts moving
        public static final double LIMIT = 1.25D; // size limit (radius)

        public MassFragment(MassFragmentType type, RandomSource rand) {
            this.type = type;
            this.rand = rand;
            this.setDefaultPos(rand);
        }

        public MassFragment setPos(double x, double y, double z) {
            this.posX = this.prevX = this.targetX = x;
            this.posY = this.prevY = this.targetY = y;
            this.posZ = this.prevZ = this.targetZ = z;
            return this;
        }

        public MassFragment setDefaultPos(RandomSource rand) {
            double x = rand.nextDouble() * LIMIT * 2 - LIMIT;
            double y = rand.nextDouble() * LIMIT * 2 - LIMIT;
            double z = rand.nextDouble() * LIMIT * 2 - LIMIT;
            if (rand.nextInt(3) != 0) {
                if (rand.nextInt(3) == 0) {
                    x = 1D;
                } else if (rand.nextBoolean()) {
                    y = 1D;
                } else {
                    z = 1D;
                }
                if (rand.nextBoolean()) {
                    x *= -1;
                    y *= -1;
                    z *= -1;
                }
            }
            return setPos(x, y, z);
        }

        public void updateMovement() {
            this.prevX = this.posX;
            this.prevY = this.posY;
            this.prevZ = this.posZ;
            this.prevYaw = this.yaw;
            this.prevPitch = this.pitch;
            this.prevRoll = this.roll;

            // if we've reached our target, choose another one
            if (Math.abs(posX - targetX) < SPEED
                    && Math.abs(posY - targetY) < SPEED
                    && Math.abs(posZ - targetZ) < SPEED) {

                // choose one axis and move to a random point within the limit
                if (rand.nextInt(3) == 0) {
                    this.targetX = rand.nextDouble() * LIMIT * 2 - LIMIT;
                } else if (rand.nextBoolean()) {
                    this.targetY = rand.nextDouble() * LIMIT * 2 - LIMIT;
                } else {
                    this.targetZ = rand.nextDouble() * LIMIT * 2 - LIMIT;
                }

                // the bit that moves shit
            } else {
                if (Math.abs(posX - targetX) >= SPEED)
                    if (posX < targetX) posX += SPEED;
                    else posX -= SPEED;
                if (Math.abs(posY - targetY) >= SPEED)
                    if (posY < targetY) posY += SPEED;
                    else posY -= SPEED;
                if (Math.abs(posZ - targetZ) >= SPEED)
                    if (posZ < targetZ) posZ += SPEED;
                    else posZ -= SPEED;
            }

            // randomly bop the part, altering its spin
            double speedVariation = 5D;
            if (rand.nextInt(20) == 0) this.yawSpeed += rand.nextGaussian() * speedVariation;
            if (rand.nextInt(20) == 0) this.pitchSpeed += rand.nextGaussian() * speedVariation;
            if (rand.nextInt(20) == 0) this.rollSpeed += rand.nextGaussian() * speedVariation;

            double angularVelocityLimit = 15;
            this.yawSpeed = Mth.clamp(yawSpeed, -angularVelocityLimit, angularVelocityLimit);
            this.pitchSpeed = Mth.clamp(pitchSpeed, -angularVelocityLimit, angularVelocityLimit);
            this.rollSpeed = Mth.clamp(rollSpeed, -angularVelocityLimit, angularVelocityLimit);

            this.yaw += this.yawSpeed;
            this.pitch += this.pitchSpeed;
            this.roll += this.rollSpeed;

            // angle limit crap
            if (this.yaw >= 360D) {
                this.yaw -= 360D;
                this.prevYaw -= 360D;
            }
            if (this.yaw < 0D) {
                this.yaw += 360D;
                this.prevYaw += 360D;
            }
            if (this.pitch >= 360D) {
                this.pitch -= 360D;
                this.prevPitch -= 360D;
            }
            if (this.pitch < 0D) {
                this.pitch += 360D;
                this.prevPitch += 360D;
            }
            if (this.roll >= 360D) {
                this.roll -= 360D;
                this.prevRoll -= 360D;
            }
            if (this.roll < 0D) {
                this.roll += 360D;
                this.prevRoll += 360D;
            }
        }
    }

    public static enum MassFragmentType {
        GEAR("Gear"),
        BEAM("Beam"),
        PANEL("Panel"),
        BAR("Bar"),
        ANGLE("Angle"),
        PIPE("Pipe"),
        DRILL("Drill");

        public final String model;

        private MassFragmentType(String model) {
            this.model = model;
        }
    }

    @Override
    public float[] getCurrentDTDR(DamageSource damage, float amount, float pierceDT, float pierce) {
        return new float[] {10_000F, 5F};
    }

    @Override
    public void onDamageDealt(DamageSource damage, float amount) {}
}
