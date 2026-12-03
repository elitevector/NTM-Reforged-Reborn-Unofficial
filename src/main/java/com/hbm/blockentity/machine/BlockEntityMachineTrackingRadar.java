// SPDX-FileCopyrightText: HbmMods (The Bobcat)
// SPDX-FileCopyrightText: 2026 SecretAgent12
// SPDX-License-Identifier: LGPL-3.0-only

package com.hbm.blockentity.machine;

import com.hbm.api.control.IControlReceiver;
import com.hbm.api.energymk2.IBatteryItem;
import com.hbm.api.energymk2.IEnergyHandlerMK2;
import com.hbm.api.energymk2.ItemEnergyTransfer;
import com.hbm.api.redstoneoverradio.IRORInteractive;
import com.hbm.api.redstoneoverradio.IRORValueProvider;
import com.hbm.backport.Nbt;
import com.hbm.backport.storage.ValueInput;
import com.hbm.backport.storage.ValueOutput;
import com.hbm.blockentity.BlockEntityMachineBase;
import com.hbm.blockentity.network.RTTYSystem;
import com.hbm.blocks.ModBlockEntities;
import com.hbm.blocks.multiblock.BlockMultiblockCore;
import com.hbm.inventory.IGUIProvider;
import com.hbm.inventory.container.MenuTrackingRadar;
import com.hbm.items.ModItems;
import com.hbm.packet.SyncField;
import com.hbm.packet.SyncUnitSchema;
import com.hbm.saveddata.SatelliteSavedData;
import com.hbm.saveddata.satellites.Satellite;
import com.hbm.saveddata.satellites.SatelliteDetector;
import com.hbm.saveddata.satellites.SatelliteRayEvents;
import com.hbm.saveddata.satellites.SatelliteType;
import com.hbm.sound.ModSounds;
import com.hbm.util.ChunkUtil;
import io.netty.buffer.ByteBuf;
import io.netty.handler.codec.DecoderException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

public class BlockEntityMachineTrackingRadar extends BlockEntityMachineBase
        implements IEnergyHandlerMK2,
                IControlReceiver,
                IGUIProvider,
                IRORValueProvider,
                IRORInteractive,
                SyncUnitSchema {

    public static final int SLOT_BATTERY = 0;
    public static final int SLOT_COUNT = 1;

    public float rot = INACTIVE_ROT;
    public float prevRot = INACTIVE_ROT;
    public float lift = INACTIVE_LIFT;
    public float prevLift = INACTIVE_LIFT;

    public static final float SPEED = 0.25F;
    public static final float ACTIVE_ROT = -15F;
    public static final float ACTIVE_LIFT = -45F;
    public static final float INACTIVE_ROT = 0F;
    public static final float INACTIVE_LIFT = -85F;

    /** Height of the structure above the core (1.7.10 getDimensions up = 9) */
    private static final int HEIGHT = 9;

    @SyncField(units = 1L << 1)
    public boolean wasActive;

    @SyncField(units = 1L)
    public long power;

    public static final long MAX_POWER = 100_000_000;

    @SyncField(units = 1L << 1)
    public double progress;

    public static final long CONSUMPTION = 1_000_000;

    @SyncField(units = 1L << 1)
    public int mode = -1;

    public int dataStream;

    @SyncField(units = 1L << 1)
    public int lastSecondaryTimer;

    @SyncField(units = 1L << 1)
    public int lastTertiaryTimer;

    public @Nullable BlockPos lastSecondary;
    public @Nullable BlockPos lastTertiary;

    /** Integer array of four, [SAT FREQ/TYPE] - X - Y - Z */
    public final List<int[]> knownSats = new ArrayList<>();

    /** Client only: satellite type of each knownSats entry, for the GUI icon (1.7.10 sends the sat ID) */
    public final List<SatelliteType> knownTypes = new ArrayList<>();

    public BlockEntityMachineTrackingRadar(BlockPos pos, BlockState state) {
        super(ModBlockEntities.TRACKING_RADAR.get(), pos, state, SLOT_COUNT);
    }

    @Override
    protected Component getDefaultName() {
        return Component.translatable("container.machineTrackingRadar");
    }

    @Override
    public Component getDisplayName() {
        return getName();
    }

    @Override
    public void tickServer() {
        ServerLevel server = (ServerLevel) level;
        int x = worldPosition.getX();
        int z = worldPosition.getZ();

        long priorPower = power;
        this.power += ItemEnergyTransfer.extract(this, SLOT_BATTERY, MAX_POWER - power, false);

        if (mode < 0) {
            this.wasActive = false;

        } else {

            if (this.power < CONSUMPTION || !clearColumn(server)) {
                this.wasActive = false;
            } else {
                this.wasActive = true;
                this.power -= CONSUMPTION;

                if (level.getGameTime() % 20 == 0) {
                    SatelliteRayEvents.report(
                            server, worldPosition, SatelliteRayEvents.RADIO_WAVES, 300);
                    SatelliteDetector.reportEvent(
                            server, 60, SatelliteDetector.BurstIntensity.MEDIUM, x, z);
                }
            }

            if (mode == 0) {

                double speed = this.getProcessingSpeed();
                if (speed > 0) {
                    this.progress += speed;

                    if (progress >= 1D) {
                        progress -= 1D;
                        this.discoverNewSat(server);
                        this.markChanged();
                    }
                }

            } else {

                if (level.getGameTime() % 20 == 0) {
                    this.dataStream = level.random.nextInt();
                }
            }
        }

        if (lastSecondaryTimer > 0) lastSecondaryTimer--;
        if (lastTertiaryTimer > 0) lastTertiaryTimer--;

        if (!this.isMuffled() && this.wasActive && (level.getGameTime() + x + z) % 60 == 0) {
            level.playSound(
                    null,
                    worldPosition,
                    ModSounds.SONAR_PING.get(),
                    SoundSource.BLOCKS,
                    2.0F,
                    1.25F);
        }

        if (power != priorPower || mode >= 0) this.markChanged();
        this.networkPackNT(100);
    }

    @Override
    public void tickClient() {
        this.prevRot = this.rot;
        this.prevLift = this.lift;

        float targetR = this.wasActive ? ACTIVE_ROT : INACTIVE_ROT;
        float targetL = this.wasActive ? ACTIVE_LIFT : INACTIVE_LIFT;

        if (Math.abs(rot - targetR) <= SPEED) rot = targetR;
        else if (rot < targetR) rot += SPEED;
        else if (rot > targetR) rot -= SPEED;

        if (Math.abs(lift - targetL) <= SPEED) lift = targetL;
        else if (lift < targetL) lift += SPEED;
        else if (lift > targetL) lift -= SPEED;
    }

    /**
     * 1.7.10 {@code worldObj.getHeightValue(x, z) > y} means "sky blocked". Ported like the ground
     * station (BlockEntityMachineSatLink.clearColumn): light-blocking blocks above the core count,
     * the radar's own cells don't (1.7.10 dummy blocks have light opacity 0).
     */
    private boolean clearColumn(ServerLevel level) {
        int top = Math.min(worldPosition.getY() + HEIGHT, (level.getMaxBuildHeight() - 1));
        BlockPos.MutableBlockPos cursor = worldPosition.mutable();
        for (int y = worldPosition.getY() + 1; y <= (level.getMaxBuildHeight() - 1); y++) {
            BlockState state = level.getBlockState(cursor.setY(y));
            if (state.getLightBlock(net.minecraft.world.level.EmptyBlockGetter.INSTANCE, net.minecraft.core.BlockPos.ZERO) == 0) continue;
            if (y <= top) {
                BlockMultiblockCore.FoldedOwner owner = BlockMultiblockCore.ownerOf(level, cursor);
                if (owner != null && owner.pos().equals(worldPosition)) continue;
            }
            return false;
        }
        return true;
    }

    public double getProcessingSpeed() {
        if (lastSecondaryTimer <= 0 || lastTertiaryTimer <= 0) return 0D;
        if (lastSecondary == null || lastTertiary == null) return 0D;

        int xCoord = worldPosition.getX();
        int zCoord = worldPosition.getZ();
        // int maths as upstream (overflows past ~46km, the NaN is then skipped by min)
        double p2s = Math.sqrt((xCoord - lastSecondary.getX()) * (xCoord - lastSecondary.getX()) + (zCoord - lastSecondary.getZ()) * (zCoord - lastSecondary.getZ()));
        double p2t = Math.sqrt((xCoord - lastTertiary.getX()) * (xCoord - lastTertiary.getX()) + (zCoord - lastTertiary.getZ()) * (zCoord - lastTertiary.getZ()));
        double s2t = Math.sqrt((lastSecondary.getX() - lastTertiary.getX()) * (lastSecondary.getX() - lastTertiary.getX()) + (lastSecondary.getZ() - lastTertiary.getZ()) * (lastSecondary.getZ() - lastTertiary.getZ()));

        double min = min(p2s, p2t, s2t);
        double maxSpeed = 1D / 300D;

        // max speed once we reach 1,000m
        return Math.min(min * maxSpeed / 1_000D, maxSpeed);
    }

    /** BobMathUtil.min(double...) */
    private static double min(double... nums) {
        double smallest = Double.MAX_VALUE;
        for (double num : nums) if (num < smallest) smallest = num;
        return smallest;
    }

    public void discoverNewSat(ServerLevel server) {

        SatelliteSavedData dat =
                SatelliteSavedData.at(server, worldPosition.getX(), worldPosition.getZ());
        List<Map.Entry<Integer, Satellite>> sats = new ArrayList<>(dat.sats.entrySet());

        if (sats.isEmpty()) return;

        Map.Entry<Integer, Satellite> randEntry = sats.get(level.random.nextInt(sats.size()));
        Satellite sat = randEntry.getValue();

        if (!sat.isTrackable()) return;

        for (int[] known : this.knownSats) {
            int id = known[0];
            if (id == randEntry.getKey()) return; // if we already have this satellite, skip
        }
        this.knownSats.add(new int[] {randEntry.getKey(), sat.posX, sat.posY, sat.posZ});
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return isBattery(stack);
    }

    public static boolean isBattery(ItemStack stack) {
        return IBatteryItem.isBattery(stack) || stack.is(ModItems.BATTERY_CREATIVE.get());
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.power = input.getLongOr("power", 0L);
        this.progress = input.getDoubleOr("progress", 0D);
        this.mode = input.getIntOr("mode", 0);
        this.dataStream = input.getIntOr("dataStream", 0);
        this.lastSecondaryTimer = input.getIntOr("lastSecondaryTimer", 0);
        this.lastTertiaryTimer = input.getIntOr("lastTertiaryTimer", 0);
        this.lastSecondary = fromArray(input.getIntArray("lastSecondary").orElse(null));
        this.lastTertiary = fromArray(input.getIntArray("lastTertiary").orElse(null));

        this.knownSats.clear();
        int satCount = input.getIntOr("satCount", 0);

        for (int i = 0; i < satCount; i++) {
            int[] sat = input.getIntArray("s" + i).orElse(null);
            if (sat != null && sat.length == 4) knownSats.add(sat);
        }
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putLong("power", power);
        output.putDouble("progress", progress);
        output.putInt("mode", mode);
        output.putInt("dataStream", dataStream);
        output.putInt("lastSecondaryTimer", lastSecondaryTimer);
        output.putInt("lastTertiaryTimer", lastTertiaryTimer);
        if (lastSecondary != null) output.putIntArray("lastSecondary", toArray(lastSecondary));
        if (lastTertiary != null) output.putIntArray("lastTertiary", toArray(lastTertiary));

        output.putInt("satCount", knownSats.size());
        for (int i = 0; i < knownSats.size(); i++) {
            output.putIntArray("s" + i, knownSats.get(i));
        }
    }

    private static @Nullable BlockPos fromArray(int[] coords) {
        if (coords == null || coords.length != 3) return null;
        return new BlockPos(coords[0], coords[1], coords[2]);
    }

    private static int[] toArray(BlockPos pos) {
        return new int[] {pos.getX(), pos.getY(), pos.getZ()};
    }

    @Override
    public long getPower() {
        return power;
    }

    @Override
    public void setPower(long power) {
        this.power = power;
    }

    @Override
    public long getMaxPower() {
        return MAX_POWER;
    }

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
        return new MenuTrackingRadar(containerId, inventory, this);
    }

    @Override
    public boolean hasPermission(Player player) {
        return stillValid(player);
    }

    @Override
    public void receiveControl(CompoundTag data) {

        if (data.contains("b")) {
            int mode = Mth.clamp(Nbt.getByteOr(data, "b", (byte) 0), 0, 2);
            if (this.mode == mode) {
                this.mode = -1;
            } else {
                this.mode = mode;
            }
            this.markChanged();
        }
    }

    @Override
    public String[] getFunctionInfo() {
        return new String[] {
            this.mode > 0 ? PREFIX_VALUE + "datastream" : PREFIX_VALUE + "detectioncount",
            PREFIX_FUNCTION + "sec" + NAME_SEPARATOR + "x" + PARAM_SEPARATOR + "y" + PARAM_SEPARATOR + "z" + PARAM_SEPARATOR + "data",
            PREFIX_FUNCTION + "tert" + NAME_SEPARATOR + "x" + PARAM_SEPARATOR + "y" + PARAM_SEPARATOR + "z" + PARAM_SEPARATOR + "data",
            PREFIX_FUNCTION + "getdata" + NAME_SEPARATOR + "index" + PARAM_SEPARATOR + "returnfreq",
            PREFIX_FUNCTION + "clear",
        };
    }

    @Override
    public @Nullable String provideRORValue(String name) {
        if (this.mode > 0) {
            if ((PREFIX_VALUE + "datastream").equals(name))
                return (mode == 1 ? "sec" : "tert") + NAME_SEPARATOR + worldPosition.getX() + PARAM_SEPARATOR + worldPosition.getY() + PARAM_SEPARATOR + worldPosition.getZ() + PARAM_SEPARATOR + this.dataStream;
        }
        if (mode == 0) {
            if ((PREFIX_VALUE + "detectioncount").equals(name)) return "" + this.knownSats.size();
        }
        return null;
    }

    @Override
    public @Nullable String runRORFunction(String name, String[] params) {

        if (name.equals(PREFIX_FUNCTION + "sec") && params.length == 4) {
            BlockPos pos = isDataValid(params, 1);
            if (pos != null) {
                this.lastSecondary = pos;
                this.lastSecondaryTimer = 20;
            }
        }

        if (name.equals(PREFIX_FUNCTION + "tert") && params.length == 4) {
            BlockPos pos = isDataValid(params, 2);
            if (pos != null) {
                this.lastTertiary = pos;
                this.lastTertiaryTimer = 20;
            }
        }

        if (name.equals(PREFIX_FUNCTION + "getdata") && params.length == 2) {
            int index = IRORInteractive.parseInt(params[0]) - 1;
            if (index < 0 || index >= this.knownSats.size()) return null;
            int[] sat = this.knownSats.get(index);
            RTTYSystem.broadcast(level, params[1], sat[1] + "-" + sat[2] + "-" + sat[3]);
        }

        if (name.equals(PREFIX_FUNCTION + "clear")) {
            this.knownSats.clear();
            this.markChanged();
        }

        return null;
    }

    protected @Nullable BlockPos isDataValid(String[] params, int requiredMode) {
        int x = IRORInteractive.parseInt(params[0]);
        int y = IRORInteractive.parseInt(params[1]);
        int z = IRORInteractive.parseInt(params[2]);
        int d = IRORInteractive.parseInt(params[3]);
        BlockPos pos = new BlockPos(x, y, z);
        BlockEntity tile = ChunkUtil.blockEntityIfLoaded(level, pos);
        if (tile instanceof BlockEntityMachineTrackingRadar radar) {
            if (radar.dataStream == d && radar.mode == requiredMode && radar.wasActive) {
                return pos;
            }
        }
        return null;
    }

    @Override
    public long syncUnitMask() {
        return super.syncUnitMask() | 0x7L;
    }

    @Override
    public void writeSyncUnit(int unit, ByteBuf output) {
        switch (unit) {
            case 0 -> output.writeLong(power);
            case 1 -> {
                output.writeByte((byte) mode);
                output.writeByte((byte) lastSecondaryTimer);
                output.writeByte((byte) lastTertiaryTimer);
                output.writeFloat((float) progress); // client doesn't need as much precision
                output.writeBoolean(wasActive);
            }
            case 2 -> {
                if (!(level instanceof ServerLevel server)) {
                    output.writeInt(0);
                    return;
                }
                SatelliteSavedData dat =
                        SatelliteSavedData.at(server, worldPosition.getX(), worldPosition.getZ());
                // backport: upstream writes knownSats.size() but skips sats that are gone, which
                // misaligns the packet; only the entries actually written are counted here
                List<Satellite> alive = new ArrayList<>(knownSats.size());
                List<int[]> values = new ArrayList<>(knownSats.size());
                for (int[] known : knownSats) {
                    Satellite sat = dat.sats.get(known[0]);
                    if (sat == null) continue;
                    alive.add(sat);
                    values.add(known);
                }
                output.writeInt(values.size());
                for (int i = 0; i < values.size(); i++) {
                    int[] known = values.get(i);
                    // convert frequency to type for the icon
                    SatelliteType.STREAM_CODEC.encode(output, alive.get(i).type());
                    output.writeInt(known[1]);
                    output.writeInt(known[2]);
                    output.writeInt(known[3]);
                }
            }
            default -> super.writeSyncUnit(unit, output);
        }
    }

    @Override
    public void readSyncUnit(int unit, ByteBuf input) {
        switch (unit) {
            case 0 -> power = input.readLong();
            case 1 -> {
                mode = input.readByte();
                lastSecondaryTimer = input.readByte();
                lastTertiaryTimer = input.readByte();
                progress = input.readFloat();
                wasActive = input.readBoolean();
            }
            case 2 -> {
                int count = input.readInt();
                if (count < 0) throw new DecoderException("Invalid tracked satellite count");
                knownSats.clear();
                knownTypes.clear();
                for (int i = 0; i < count; i++) {
                    knownTypes.add(SatelliteType.STREAM_CODEC.decode(input));
                    knownSats.add(new int[] {0, input.readInt(), input.readInt(), input.readInt()});
                }
            }
            default -> super.readSyncUnit(unit, input);
        }
    }
}
