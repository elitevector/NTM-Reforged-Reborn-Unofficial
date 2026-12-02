// SPDX-FileCopyrightText: HbmMods (The Bobcat)
// SPDX-FileCopyrightText: 2026 SecretAgent12
// SPDX-License-Identifier: LGPL-3.0-only

package com.hbm.blockentity.network;

import com.hbm.api.control.IControlReceiver;
import com.hbm.api.energymk2.CableData;
import com.hbm.api.energymk2.IEnergyHandlerMK2;
import com.hbm.api.energymk2.PowerGraph;
import com.hbm.api.energymk2.PowerNetwork;
import com.hbm.api.redstoneoverradio.IRORInteractive;
import com.hbm.api.redstoneoverradio.IRORValueProvider;
import com.hbm.blockentity.BlockEntityMachineBase;
import com.hbm.blocks.ModBlockEntities;
import com.hbm.blocks.multiblock.BlockMultiblockCore;
import com.hbm.packet.SyncField;
import com.hbm.packet.SyncUnitSchema;
import com.hbm.uninos.graph.LevelNodeGraph;
import com.hbm.uninos.graph.NodeNetwork;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import com.hbm.backport.storage.ValueInput;
import com.hbm.backport.storage.ValueOutput;
import com.hbm.backport.Nbt;

/**
 * 1.7.10 master BlockNetworkSeparator.TileEntityNetworkSeparator (replaces the deprecated cable
 * diode): POWER_IN on the {@link #intake()} end cell, POWER_OUT on the {@link #output()} end cell
 * (layout hbm:network_separator), so the two power networks stay apart. The buffer is one tick's
 * limit; the limit shrinks to what the outgoing network can take, and the separator logs what it
 * passed on itself, like a cable gauge.
 */
public class BlockEntityNetworkSeparator extends BlockEntityMachineBase
        implements IEnergyHandlerMK2,
                IControlReceiver,
                IRORValueProvider,
                IRORInteractive,
                SyncUnitSchema {

    public static final long MAX_LIMIT = 10_000_000_000L;

    /** Inter-tick tracker for transferred power */
    protected long deltaTracker = 0;

    /** Final power per tick over the past second */
    @SyncField(units = 1L << 3)
    protected long[] deltaTick = new long[20];

    /** Average of the entire previous log */
    @SyncField(units = 1L << 4)
    protected long deltaSecond = 0;

    private long power;

    @SyncField(units = 1L)
    public ConnectionPriority priority = ConnectionPriority.NORMAL;

    @SyncField(units = 1L << 1)
    public boolean redstone = false;

    @SyncField(units = 1L << 2)
    public long configuredLimit = 1_000;

    public long actualLimit = configuredLimit;

    public BlockEntityNetworkSeparator(BlockPos pos, BlockState state) {
        super(ModBlockEntities.NETWORK_SEPARATOR.get(), pos, state, 0);
    }

    /** getDir(true) in 1.7.10: dir.getRotation(DOWN).getOpposite(). */
    public Direction intake() {
        return output().getOpposite();
    }

    /** getDir(false) in 1.7.10: dir.getRotation(DOWN). */
    public Direction output() {
        return getBlockState().getValue(BlockMultiblockCore.FACING).getCounterClockWise();
    }

    public long deltaTick() {
        return deltaTick[19];
    }

    public long deltaSecond() {
        return deltaSecond;
    }

    @Override
    public void tickServer() {
        this.actualLimit = this.configuredLimit;

        NodeNetwork<CableData> outgoing = outgoingNetwork();
        if (outgoing != null) this.surveyOutgoingNetwork(outgoing);

        this.actualLimit = Math.max(this.actualLimit, this.power);

        long total = this.deltaTick[0];

        for (int i = 1; i < this.deltaTick.length; i++) {
            total += this.deltaTick[i];
            this.deltaTick[i - 1] = this.deltaTick[i];
        }

        this.deltaTick[19] = deltaTracker;
        this.deltaTracker = 0;
        this.deltaSecond = total;

        Direction dir = this.output();
        this.redstone =
                level.hasNeighborSignal(worldPosition)
                        || level.hasNeighborSignal(worldPosition.relative(dir))
                        || level.hasNeighborSignal(worldPosition.relative(dir.getOpposite()));

        this.networkPackNT(15);
    }

    /** The network the out port joins: the cable touching the output end cell's open face. */
    private NodeNetwork<CableData> outgoingNetwork() {
        Direction out = output();
        long key = worldPosition.relative(out, 2).asLong();
        LevelNodeGraph<CableData> graph = PowerGraph.get((ServerLevel) level);
        if (!graph.containsCell(key) || !graph.isOpenAt(key, out.getOpposite())) return null;
        return graph.networkAt(key);
    }

    @Override
    public void usePower(long power) {
        this.setPower(this.getPower() - power);
        deltaTracker += power;
        if (power != 0) energyChanged();
    }

    protected void surveyOutgoingNetwork(NodeNetwork<CableData> net) {
        long[] demand = {0};
        PowerNetwork.forEachReceiver(
                PowerGraph.get((ServerLevel) level),
                net,
                rec -> {
                    if (rec instanceof BlockEntityNetworkSeparator separator) {
                        demand[0] += separator.actualLimit;
                    } else {
                        demand[0] += Math.min(rec.getMaxPower() - rec.getPower(), rec.getReceiverSpeed());
                    }
                });

        // demand *= 1.25; // a small margin of error

        if (demand[0] < this.actualLimit) this.actualLimit = demand[0];
    }

    @Override
    public long getReceiverSpeed() {
        return redstone || bufferMismatch() ? 0 : this.getMaxPower();
    }

    @Override
    public long getProviderSpeed() {
        return redstone ? 0 : this.getMaxPower();
    }

    @Override
    public long getMaxPower() {
        return actualLimit;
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
    public ConnectionPriority getPriority() {
        return this.priority;
    }

    public boolean bufferMismatch() {
        return this.configuredLimit < this.getMaxPower();
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.power = input.getLongOr("power", 0L);
        this.configuredLimit = Math.clamp(input.getLongOr("configuredLimit", 1_000L), 0L, MAX_LIMIT);
        this.actualLimit = input.getLongOr("actualLimit", configuredLimit);
        this.priority = priorityOf(input.getByteOr("p", (byte) ConnectionPriority.NORMAL.ordinal()));
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putLong("power", power);
        output.putLong("configuredLimit", configuredLimit);
        output.putLong("actualLimit", actualLimit);
        output.putByte("p", (byte) this.priority.ordinal());
    }

    private static ConnectionPriority priorityOf(int ordinal) {
        return ConnectionPriority.VALUES[
                Math.clamp(ordinal, 0, ConnectionPriority.VALUES.length - 1)];
    }

    @Override
    public long syncUnitMask() {
        return 0b1_1111;
    }

    @Override
    public void writeSyncUnit(int unit, ByteBuf output) {
        switch (unit) {
            case 0 -> output.writeByte(priority.ordinal());
            case 1 -> output.writeBoolean(redstone);
            case 2 -> output.writeLong(configuredLimit);
            case 3 -> output.writeLong(deltaTick[19]);
            case 4 -> output.writeLong(deltaSecond);
            default -> throw new IllegalArgumentException("Invalid machine sync unit");
        }
    }

    @Override
    public void readSyncUnit(int unit, ByteBuf input) {
        switch (unit) {
            case 0 -> priority = priorityOf(input.readByte());
            case 1 -> redstone = input.readBoolean();
            case 2 -> configuredLimit = input.readLong();
            case 3 -> deltaTick[19] = input.readLong();
            case 4 -> deltaSecond = input.readLong();
            default -> throw new IllegalArgumentException("Invalid machine sync unit");
        }
    }

    @Override
    public boolean hasPermission(Player player) {
        return player.distanceToSqr(
                        worldPosition.getX() + 0.5D,
                        worldPosition.getY() + 0.5D,
                        worldPosition.getZ() + 0.5D)
                <= 128;
    }

    @Override
    public void receiveControl(CompoundTag data) {
        if (data.contains("limit")) this.configuredLimit = Nbt.getLongOr(data, "limit", configuredLimit);
        if (data.contains("priority"))
            this.priority = priorityOf(Nbt.getByteOr(data, "priority", (byte) priority.ordinal()));
        if (configuredLimit < 0) configuredLimit = 0;
        if (configuredLimit > MAX_LIMIT) configuredLimit = MAX_LIMIT;
        this.setChanged();
    }

    @Override
    public String[] getFunctionInfo() {
        return new String[] {
            PREFIX_VALUE + "deltatick",
            PREFIX_VALUE + "deltasecond",
            PREFIX_FUNCTION + "setpriority" + NAME_SEPARATOR + "priority (0-2)",
            PREFIX_FUNCTION + "setlimit" + NAME_SEPARATOR + "limit",
        };
    }

    @Override
    public String provideRORValue(String name) {
        if ((PREFIX_VALUE + "deltatick").equals(name)) return "" + deltaTick[19];
        if ((PREFIX_VALUE + "deltasecond").equals(name)) return "" + deltaSecond;
        return null;
    }

    @Override
    public String runRORFunction(String name, String[] params) {

        if ((PREFIX_FUNCTION + "setpriority").equals(name) && params.length > 0) {
            int priority = IRORInteractive.parseInt(params[0], 0, 2) + 1;
            this.priority = priorityOf(priority);
            this.setChanged();
            return null;
        }

        if ((PREFIX_FUNCTION + "setlimit").equals(name) && params.length > 0) {
            this.configuredLimit = IRORInteractive.parseLong(params[0], 0, MAX_LIMIT);
            this.setChanged();
            return null;
        }

        return null;
    }
}
