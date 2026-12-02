// SPDX-FileCopyrightText: HbmMods (The Bobcat)
// SPDX-FileCopyrightText: 2026 SecretAgent12
// SPDX-License-Identifier: LGPL-3.0-only

package com.hbm.blockentity.machine;

import com.hbm.api.control.IControlReceiver;
import com.hbm.api.energymk2.IBatteryItem;
import com.hbm.api.energymk2.IEnergyHandlerMK2;
import com.hbm.api.energymk2.ItemEnergyTransfer;
import com.hbm.api.fluidmk2.IFluidHandlerMK2;
import com.hbm.api.redstoneoverradio.IRORInteractive;
import com.hbm.api.redstoneoverradio.IRORValueProvider;
import com.hbm.backport.Nbt;
import com.hbm.backport.storage.ValueInput;
import com.hbm.backport.storage.ValueOutput;
import com.hbm.blockentity.Audible;
import com.hbm.blockentity.BlockEntityMachineBase;
import com.hbm.blocks.ModBlockEntities;
import com.hbm.entity.ModEntities;
import com.hbm.entity.missile.EntityRocketLambda;
import com.hbm.inventory.IGUIProvider;
import com.hbm.inventory.container.MenuLaunchpadLambda;
import com.hbm.inventory.fluid.NTMFluids;
import com.hbm.inventory.fluid.tank.FluidTankAccess;
import com.hbm.inventory.fluid.tank.FluidTankNTM;
import com.hbm.items.ISatChip;
import com.hbm.items.ModItems;
import com.hbm.items.machine.ItemCassette;
import com.hbm.items.machine.ItemFluidContainerInfinite;
import com.hbm.packet.SyncField;
import com.hbm.packet.SyncUnitSchema;
import com.hbm.particle.CoolingTowerParticleOptions;
import com.hbm.sound.AudioSystem;
import com.hbm.sound.AudioWrapper;
import com.hbm.sound.ModSounds;
import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import org.jspecify.annotations.Nullable;

public class BlockEntityLaunchpadLambda extends BlockEntityMachineBase
        implements FluidTankAccess,
                IEnergyHandlerMK2,
                IFluidHandlerMK2,
                IGUIProvider,
                IControlReceiver,
                IRORValueProvider,
                IRORInteractive,
                SyncUnitSchema,
                Audible {

    public static final int SLOT_COUNT = 7;
    public static final long MAX_POWER = 1_000_000L;
    public static final long CONSUMPTION = 10_000L;
    public static final int TANK_CAPACITY = 64_000;
    public static final int LAUNCH_FUEL = 24_000;

    public static final int INDEX_DOORS = 0;
    public static final int INDEX_ERECTOR = 1;
    public static final int INDEX_ROTOR = 2;
    public static final int INDEX_CLAMPS = 3;
    public static final int INDEX_PISTONS = 4;

    public static final int COUNTDOWN_DURATION = 200;

    private static final int[] ACCESSIBLE = {0, 1}; // lambda, satellite

    @SyncField(units = 1L)
    public long power;

    @SyncField(units = 1L << 1)
    public final FluidTankNTM fuelTank = new FluidTankNTM(TANK_CAPACITY);

    @SyncField(units = 1L << 2)
    public final FluidTankNTM oxidizerTank = new FluidTankNTM(TANK_CAPACITY);

    private final FluidTankNTM[] tanks = {fuelTank, oxidizerTank};

    @SyncField(units = 1L << 4)
    public final float[] positions = new float[5];

    public final float[] prevPositions = new float[5];
    public final float[] speed = new float[5];

    @SyncField(units = 1L << 4)
    public final float[] target = new float[5];

    public final float[] syncPositions = new float[5];
    protected int turnProgress;

    /** True if the rocket has been placed on the silo door, detaches the rendering from the erector */
    @SyncField(units = 1L << 3)
    public boolean erected = false;

    /** True if the erector is moving up, placing the rocket on the silo door */
    @SyncField(units = 1L << 3)
    public boolean erecting = false;

    // yeah fuck it i'm not gonna make a state for every single thing that moves so here's a
    // counter with ambiguous and unexplained values
    public int animationProgress = 0;
    public int animationDelay = 0;

    @SyncField(units = 1L << 3)
    public boolean autolaunch = false;

    @SyncField(units = 1L << 3)
    public int countdown;

    private final @Nullable AudioWrapper[] audios = new AudioWrapper[4];

    public BlockEntityLaunchpadLambda(BlockPos pos, BlockState state) {
        super(ModBlockEntities.LAUNCHPAD_LAMBDA.get(), pos, state, SLOT_COUNT);
        fuelTank.setTankType(NTMFluids.GASOLINE_LEADED);
        oxidizerTank.setTankType(NTMFluids.PEROXIDE);
    }

    @Override
    public void tickServer() {
        long priorPower = power;
        power += ItemEnergyTransfer.extract(this, 6, MAX_POWER - power, false);

        boolean filled = fuelTank.loadTank(2, 3, inventory);
        filled |= oxidizerTank.loadTank(4, 5, inventory);
        if (filled || power != priorPower) setChanged();

        if (!this.hasRocketLoaded()) {
            this.erected = false;
            this.erecting = false;
            this.countdown = 0;
        }

        if (this.power >= CONSUMPTION) {
            this.updateStates();
            this.move();
            this.power -= CONSUMPTION;
            setChanged();

            if (this.autolaunch && this.erected && this.canLaunch() && this.countdown <= 0) {
                this.countdown = COUNTDOWN_DURATION;
            }
        }

        this.networkPackNT(300);
    }

    @Override
    public void tickClient() {
        for (int i = 0; i < this.positions.length; i++) {

            this.prevPositions[i] = this.positions[i];

            if (this.turnProgress > 0) {
                this.positions[i] =
                        this.positions[i]
                                + ((this.syncPositions[i] - this.positions[i])
                                        / (float) this.turnProgress);
                --this.turnProgress;
            } else {
                this.positions[i] = this.syncPositions[i];
            }
        }

        double cx = worldPosition.getX() + 0.5D;
        double cy = worldPosition.getY();
        double cz = worldPosition.getZ() + 0.5D;

        if (this.erected
                && this.hasOxidizer()
                && level.getNearestPlayer(cx, cy + 2D, cz, 100D, false) != null) {
            CoolingTowerParticleOptions vapour =
                    new CoolingTowerParticleOptions.Builder()
                            .setLift(0F)
                            .setBaseScale(0.5F)
                            .setMaxScale(2F)
                            .setLife(70 + level.getRandom().nextInt(30))
                            .noWind()
                            .alphaMod(2F)
                            .setStrafe(0.075F)
                            .build();
            for (int i = 0; i < 3; i++) {
                level.addParticle(
                        vapour,
                        cx + level.getRandom().nextGaussian() * 0.25D,
                        cy + 2D,
                        cz + level.getRandom().nextGaussian() * 0.25D,
                        0D,
                        0D,
                        0D);
            }
        }

        handleSound(
                0,
                this.syncPositions[INDEX_DOORS] > 0F && this.syncPositions[INDEX_DOORS] < 3F);
        handleSound(1, !this.finishedMoving(INDEX_ERECTOR) && this.wasMoving(INDEX_ERECTOR));
        handleSound(
                2,
                this.syncPositions[INDEX_ROTOR] > 0F && this.syncPositions[INDEX_ROTOR] < 180F);
        handleSound(3, this.countdown > 0);

        if (this.wasMoving(INDEX_CLAMPS) && this.syncPositions[INDEX_CLAMPS] == 90F)
            AudioSystem.playMachineSound(
                    level,
                    worldPosition,
                    cx,
                    cy + 12D,
                    cz,
                    ModSounds.DOOR_SLIDING_SEAL_STOP.get(),
                    SoundSource.BLOCKS,
                    25F,
                    0.75F);
    }

    protected void handleSound(int index, boolean isRunning) {

        if (isRunning) {

            if (this.audios[index] == null) {
                this.audios[index] = createSound(index);
                if (this.audios[index] == null) return;
                this.audios[index].startSound(worldPosition);

            } else if (!this.audios[index].isPlaying()) {
                this.audios[index].stopSound();
                this.audios[index] = createSound(index);
                if (this.audios[index] == null) return;
                this.audios[index].startSound(worldPosition);
            }

            double[] pos = getSoundPosition(index);
            this.audios[index].keepAlive();
            this.audios[index].updatePosition((float) pos[0], (float) pos[1], (float) pos[2]);

        } else {

            if (this.audios[index] != null) {
                this.audios[index].stopSound();
                this.audios[index] = null;

                if (Math.abs(this.positions[INDEX_ERECTOR] - this.prevPositions[INDEX_ERECTOR]) > 5)
                    return;

                double[] pos = getSoundPosition(index);
                if (index == 0) stopSound(pos, ModSounds.DOOR_GARAGE_STOP.get(), 35F, 1F);
                if (index == 1 && this.target[INDEX_ERECTOR] == 25F)
                    stopSound(pos, ModSounds.DOOR_WGH_BIG_STOP.get(), 25F, 0.5F);
                if (index == 1 && this.target[INDEX_ERECTOR] != 25F)
                    stopSound(pos, ModSounds.DOOR_WGH_STOP.get(), 25F, 1F);
                if (index == 2) stopSound(pos, ModSounds.DOOR_WGH_BIG_STOP.get(), 25F, 0.75F);
            }
        }
    }

    private void stopSound(double[] pos, SoundEvent sound, float volume, float pitch) {
        AudioSystem.playMachineSound(
                level,
                worldPosition,
                pos[0],
                pos[1],
                pos[2],
                sound,
                SoundSource.BLOCKS,
                getVolume(volume),
                pitch);
    }

    protected @Nullable AudioWrapper createSound(int index) {

        double[] pos = getSoundPosition(index);
        float x = (float) pos[0], y = (float) pos[1], z = (float) pos[2];

        if (index == 0)
            return AudioSystem.getLoopedSound(
                    ModSounds.DOOR_GARAGE_MOVE.get(),
                    SoundSource.BLOCKS,
                    x,
                    y,
                    z,
                    getVolume(2.0F),
                    35F,
                    1.0F,
                    10);
        if (index == 1)
            return AudioSystem.getLoopedSound(
                    ModSounds.DOOR_WGH_START.get(),
                    SoundSource.BLOCKS,
                    x,
                    y,
                    z,
                    getVolume(2.0F),
                    35F,
                    1.0F,
                    10);
        if (index == 2)
            return AudioSystem.getLoopedSound(
                    ModSounds.DOOR_WGH_BIG_START.get(),
                    SoundSource.BLOCKS,
                    x,
                    y,
                    z,
                    getVolume(2.0F),
                    35F,
                    0.75F,
                    10);
        if (index == 3)
            return AudioSystem.getLoopedSound(
                    ModSounds.SIREN_TRACK[ItemCassette.TrackType.SIREN.ordinal()].get(),
                    SoundSource.BLOCKS,
                    x,
                    y,
                    z,
                    getVolume(10F),
                    50F,
                    1F,
                    20);

        return null;
    }

    protected double[] getSoundPosition(int index) {

        double x = worldPosition.getX() + 0.5;
        double y = worldPosition.getY() + 3;
        double z = worldPosition.getZ() + 0.5;

        if (index == 2) {
            y += 12;
        }

        return new double[] {x, y, z};
    }

    private void stopAudio() {
        for (int i = 0; i < audios.length; i++) {
            if (audios[i] != null) {
                audios[i].stopSound();
                audios[i] = null;
            }
        }
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        stopAudio();
    }

    public void updateStates() {

        // rocket is being erected
        if (finishedAllMoving() && this.erecting && !this.erected) {

            if (this.erectorDown() && this.doorsClosed()) {
                this.setTarget(INDEX_DOORS, 3F, 3F, 60);
                this.setTarget(INDEX_PISTONS, 0F, 1F, 1);
                this.setTarget(INDEX_CLAMPS, 0F, 1F, 1);
                this.setTarget(INDEX_ROTOR, 180F, 180F, 1);
            } else if (this.erectorDown() && this.doorsOpen()) {
                this.animationDelay = 20;
                this.setTarget(INDEX_ERECTOR, 27F, 27F, 100);
            } else if (this.erectorUp() && this.rotorDown()) {
                this.animationDelay = 20;
                this.setTarget(INDEX_ROTOR, 0F, 180F, 60);
                this.setTarget(INDEX_DOORS, 0F, 3F, 60);
            } else if (this.erectorUp() && this.rotorUp() && this.doorsClosed()) {
                this.animationDelay = 20;
                this.setTarget(INDEX_ERECTOR, 25F, 2F, 60);
            } else if (this.erectorCenter() && this.rotorUp() && this.doorsClosed()) {
                this.erected = true;
                this.markChanged();
            } else {
                // oops, we've gone off-script, just run everything back
                this.erecting = false;
                this.markChanged();
            }
        }

        // return erector when countdown hits T-1
        if (this.erected && this.countdown <= 20 && this.countdown > 0) {
            this.erecting = false;
            this.markChanged();
        }

        // return erector post launch
        if (finishedAllMoving() && !this.erecting) {

            // keep the fucking doors closed
            this.setTarget(INDEX_DOORS, 0F, 3F, 60);

            if (this.clampsOn()) {
                this.setTarget(INDEX_PISTONS, 0.75F, 0.75F, 20);
            } else if (this.clampsOff() && this.clampsDown()) {
                this.animationDelay = 10;
                this.setTarget(INDEX_CLAMPS, 90F, 90F, 40);
            } else if (this.clampsUp() && !this.erectorDown()) {
                this.animationDelay = 20;
                this.setTarget(INDEX_ERECTOR, 0F, 25F, 100);
            } else if (this.erectorDown() && this.doorsClosed()) {

                if (this.hasRocketLoaded()) {
                    this.erecting = true;
                    this.markChanged();
                }
            }
        }

        if (this.erected && this.countdown > 0) {
            this.countdown--;

            if (this.countdown <= 0) {
                this.markChanged();
                level.playSound(
                        null,
                        worldPosition,
                        ModSounds.SOYUZ_TAKEOFF.get(),
                        SoundSource.BLOCKS,
                        100F,
                        1.1F);
                this.liftOff();
            }
        }
    }

    public void liftOff() {

        double x = worldPosition.getX() + 0.5;
        double y = worldPosition.getY() + 2;
        double z = worldPosition.getZ() + 0.5;

        EntityRocketLambda rocket = new EntityRocketLambda(ModEntities.LAMBDA_ROCKET.get(), level);
        rocket.moveTo(x, y, z, 0F, 0F);
        rocket.setSat(getItem(1).copy());
        level.addFreshEntity(rocket);

        fuelTank.setFill(fuelTank.getFill() - LAUNCH_FUEL);
        oxidizerTank.setFill(oxidizerTank.getFill() - LAUNCH_FUEL);

        setItem(0, ItemStack.EMPTY);
        setItem(1, ItemStack.EMPTY);

        this.erected = false;

        this.markChanged();
        setChanged();
    }

    // please kill me
    public boolean doorsClosed() {
        return this.positions[INDEX_DOORS] == 0F;
    }

    public boolean doorsOpen() {
        return this.positions[INDEX_DOORS] == 3F;
    }

    public boolean erectorDown() {
        return this.positions[INDEX_ERECTOR] == 0F;
    }

    public boolean erectorCenter() {
        return this.positions[INDEX_ERECTOR] == 25F;
    }

    public boolean erectorUp() {
        return this.positions[INDEX_ERECTOR] == 27F;
    }

    public boolean rotorUp() {
        return this.positions[INDEX_ROTOR] == 0F;
    }

    public boolean rotorDown() {
        return this.positions[INDEX_ROTOR] == 180F;
    }

    public boolean clampsOn() {
        return this.positions[INDEX_PISTONS] == 0F;
    }

    public boolean clampsOff() {
        return this.positions[INDEX_PISTONS] == 0.75F;
    }

    public boolean clampsUp() {
        return this.positions[INDEX_CLAMPS] == 90F;
    }

    public boolean clampsDown() {
        return this.positions[INDEX_CLAMPS] == 0F;
    }

    @Override
    public String[] getFunctionInfo() {
        return new String[] {
            PREFIX_VALUE + "countdown",
            PREFIX_VALUE + "power",
            PREFIX_VALUE + "fuel",
            PREFIX_VALUE + "oxidizer",
            PREFIX_VALUE + "isauto",
            PREFIX_VALUE + "canlaunch",
            PREFIX_FUNCTION + "launch",
            PREFIX_FUNCTION + "setauto" + NAME_SEPARATOR + "on/off"
        };
    }

    @Override
    public @Nullable String provideRORValue(String name) {
        if ((PREFIX_VALUE + "countdown").equals(name)) return "" + this.countdown;
        if ((PREFIX_VALUE + "power").equals(name)) return "" + this.power;
        if ((PREFIX_VALUE + "fuel").equals(name)) return "" + this.fuelTank.getFill();
        if ((PREFIX_VALUE + "oxidizer").equals(name)) return "" + this.oxidizerTank.getFill();
        if ((PREFIX_VALUE + "isauto").equals(name)) return this.autolaunch ? "1" : "0";
        if ((PREFIX_VALUE + "canlaunch").equals(name)) return this.canLaunch() ? "1" : "0";
        return null;
    }

    @Override
    public @Nullable String runRORFunction(String name, String[] params) {
        if ((PREFIX_FUNCTION + "setauto").equals(name) && params.length == 1) {
            this.autolaunch = IRORInteractive.parseBool(params[0]);
            this.markChanged();
            return null;
        } else if ((PREFIX_FUNCTION + "launch").equals(name)) {
            if (canLaunch()) this.countdown = COUNTDOWN_DURATION;
            return null;
        }

        return null;
    }

    public void setTarget(int index, float target, float span, int duration) {
        if (span <= 0) span = 1F;
        this.target[index] = target;
        this.speed[index] = span / duration;
    }

    public void move() {

        if (this.animationDelay > 0) this.animationDelay--;

        for (int i = 0; i < this.positions.length; i++) {

            this.prevPositions[i] = this.positions[i];
            if (this.animationDelay > 0) continue;

            if (Math.abs(this.positions[i] - this.target[i]) <= this.speed[i]) {
                this.positions[i] = this.target[i];
            } else if (this.positions[i] < this.target[i]) {
                this.positions[i] += this.speed[i];
            } else {
                this.positions[i] -= this.speed[i];
            }
        }
    }

    public boolean canLaunch() {
        if (!this.hasRocketLoaded()) return false;
        if (!this.hasAllFuel()) return false;
        if (this.power < CONSUMPTION) return false;
        ItemStack satellite = getItem(1);
        if (satellite.isEmpty()) return false;
        if (!this.canPlaceItem(1, satellite)) return false;
        if (BlockEntityLaunchpadSoyuz.needsOrbiter(satellite)) return false;

        return true;
    }

    public boolean hasRocketLoaded() {
        return getItem(0).is(ModItems.MISSILE_LAMBDA.get());
    }

    public boolean finishedMoving(int index) {
        return this.positions[index] == this.target[index];
    }

    public boolean wasMoving(int index) {
        return this.positions[index] != this.prevPositions[index];
    }

    public boolean finishedAllMoving() {
        for (int i = 0; i < this.positions.length; i++) if (!finishedMoving(i)) return false;
        return true;
    }

    public float getInterpPos(int index, float interp) {
        return prevPositions[index] + (positions[index] - prevPositions[index]) * interp;
    }

    public boolean hasAllFuel() {
        return hasJetFuel() && hasOxidizer();
    }

    public boolean hasJetFuel() {
        return this.fuelTank.getFill() >= LAUNCH_FUEL;
    }

    public boolean hasOxidizer() {
        return this.oxidizerTank.getFill() >= LAUNCH_FUEL;
    }

    static boolean isFluidContainer(ItemStack stack, FluidTankNTM tank) {
        if (stack.isEmpty()) return false;
        if (stack.getItem() instanceof ItemFluidContainerInfinite) return true;
        return tank.containerContent(stack) > 0;
    }

    @Override
    public int[] getSlotsForFace(Direction side) {
        return ACCESSIBLE;
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        if (slot == 0) return stack.is(ModItems.MISSILE_LAMBDA.get());
        if (slot == 1)
            return stack.getItem() instanceof ISatChip
                    && !BlockEntityLaunchpadSoyuz.needsOrbiter(stack);
        if (slot == 2) return isFluidContainer(stack, fuelTank);
        if (slot == 3) return false;
        if (slot == 4) return isFluidContainer(stack, oxidizerTank);
        if (slot == 5) return false;
        if (slot == 6) return IBatteryItem.isBattery(stack);
        return true;
    }

    @Override
    protected double interactionRangeSq() {
        return 24D * 24D;
    }

    @Override
    public boolean hasPermission(Player player) {
        return stillValid(player);
    }

    @Override
    public void receiveControl(CompoundTag data) {

        if (data.contains("auto")) {
            this.autolaunch = Nbt.getBooleanOr(data, "auto", autolaunch);
            this.markChanged();
            setChanged();
        }

        if (data.contains("launch")) {

            if (canLaunch()) {
                this.countdown = COUNTDOWN_DURATION;
            }
        }
    }

    @Override
    public long getPower() {
        return power;
    }

    @Override
    public void setPower(long value) {
        if (power != value) setChanged();
        power = value;
    }

    @Override
    public long getMaxPower() {
        return MAX_POWER;
    }

    @Override
    public int tankCount() {
        return tanks.length;
    }

    @Override
    public FluidTankNTM tank(int index) {
        return tanks[index];
    }

    @Override
    public boolean canReceiveFluid(Fluid type) {
        for (FluidTankNTM tank : tanks) {
            if (tank.joins(type)) return true;
        }
        return false;
    }

    @Override
    public void forEachTank(Consumer<FluidTankNTM> visitor) {
        for (FluidTankNTM tank : tanks) visitor.accept(tank);
    }

    @Override
    public long getDemand(Fluid type, int pressure) {
        if (pressure != 0) return 0;
        long demand = 0;
        for (FluidTankNTM tank : tanks)
            if (tank.accepts(type)) demand += tank.getMaxFill() - tank.getFill();
        return demand;
    }

    @Override
    public long transferFluid(Fluid type, int pressure, long amount) {
        if (pressure != 0) return amount;
        long left = amount;
        for (FluidTankNTM tank : tanks) {
            if (left <= 0) break;
            if (tank.accepts(type))
                left -= tank.fill(type, (int) Math.min(left, Integer.MAX_VALUE), true);
        }
        if (left != amount) setChanged();
        return left;
    }

    @Override
    protected boolean syncMuffled() {
        return true;
    }

    @Override
    public long syncUnitMask() {
        return super.syncUnitMask() | 0x1fL;
    }

    @Override
    public void writeSyncUnit(int unit, ByteBuf output) {
        switch (unit) {
            case 0 -> output.writeLong(power);
            case 1 -> fuelTank.packetSerialize(output);
            case 2 -> oxidizerTank.packetSerialize(output);
            case 3 -> {
                output.writeBoolean(erecting);
                output.writeBoolean(erected);
                output.writeBoolean(autolaunch);
                output.writeInt(countdown);
            }
            case 4 -> {
                for (float value : target) output.writeFloat(value);
                for (float position : positions) output.writeFloat(position);
            }
            default -> super.writeSyncUnit(unit, output);
        }
    }

    @Override
    public void readSyncUnit(int unit, ByteBuf input) {
        switch (unit) {
            case 0 -> power = input.readLong();
            case 1 -> fuelTank.packetDeserialize(input);
            case 2 -> oxidizerTank.packetDeserialize(input);
            case 3 -> {
                erecting = input.readBoolean();
                erected = input.readBoolean();
                autolaunch = input.readBoolean();
                countdown = input.readInt();
            }
            case 4 -> {
                for (int i = 0; i < target.length; i++) target[i] = input.readFloat();
                for (int i = 0; i < syncPositions.length; i++) {
                    float value = input.readFloat();
                    if (syncPositions[i] != value) {
                        syncPositions[i] = value;
                        turnProgress = 3;
                    }
                }
            }
            default -> super.readSyncUnit(unit, input);
        }
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        power = input.getLongOr("power", 0L);
        input.child("fuel").ifPresent(fuelTank::deserialize);
        input.child("oxidizer").ifPresent(oxidizerTank::deserialize);
        loadFloats(input, "positions", positions);
        loadFloats(input, "speed", speed);
        loadFloats(input, "target", target);
        erected = input.getBooleanOr("erected", false);
        erecting = input.getBooleanOr("erecting", false);
        animationProgress = input.getIntOr("animationProgress", 0);
        animationDelay = input.getIntOr("animationDelay", 0);
        autolaunch = input.getBooleanOr("autolaunch", false);
        countdown = input.getIntOr("countdown", 0);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putLong("power", power);
        fuelTank.serialize(output.child("fuel"));
        oxidizerTank.serialize(output.child("oxidizer"));
        saveFloats(output, "positions", positions);
        saveFloats(output, "speed", speed);
        saveFloats(output, "target", target);
        output.putBoolean("erected", erected);
        output.putBoolean("erecting", erecting);
        output.putInt("animationProgress", animationProgress);
        output.putInt("animationDelay", animationDelay);
        output.putBoolean("autolaunch", autolaunch);
        output.putInt("countdown", countdown);
    }

    private static void loadFloats(ValueInput input, String key, float[] values) {
        input.read(key, Codec.FLOAT.listOf())
                .ifPresent(
                        saved -> {
                            for (int i = 0; i < values.length && i < saved.size(); i++)
                                values[i] = saved.get(i);
                        });
    }

    private static void saveFloats(ValueOutput output, String key, float[] values) {
        List<Float> saved = new ArrayList<>(values.length);
        for (float value : values) saved.add(value);
        output.store(key, Codec.FLOAT.listOf(), saved);
    }

    @Override
    protected Component getDefaultName() {
        return Component.translatable(getBlockState().getBlock().getDescriptionId());
    }

    @Override
    public Component getDisplayName() {
        return getName();
    }

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
        return new MenuLaunchpadLambda(containerId, inventory, this);
    }
}
