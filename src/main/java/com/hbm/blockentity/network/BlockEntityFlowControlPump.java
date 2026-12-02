// SPDX-FileCopyrightText: HbmMods (The Bobcat)
// SPDX-FileCopyrightText: 2026 SecretAgent12
// SPDX-License-Identifier: LGPL-3.0-only

package com.hbm.blockentity.network;

import com.hbm.api.control.IControlReceiver;
import com.hbm.api.energymk2.IEnergyHandlerMK2.ConnectionPriority;
import com.hbm.api.fluidmk2.FluidFlushOutputs;
import com.hbm.api.fluidmk2.FluidTankEndpoint;
import com.hbm.api.fluidmk2.FlushFaces;
import com.hbm.api.fluidmk2.FlushLanes;
import com.hbm.blockentity.BlockEntityMachineBase;
import com.hbm.blocks.ModBlockEntities;
import com.hbm.blocks.multiblock.BlockMultiblockCore;
import com.hbm.inventory.fluid.tank.FluidTankNTM;
import com.hbm.packet.SyncField;
import com.hbm.packet.SyncUnitSchema;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import com.hbm.backport.storage.ValueInput;
import com.hbm.backport.storage.ValueOutput;
import com.hbm.backport.Nbt;

/**
 * 1.7.10 master FlowControlPump.TileEntityFlowControlPump: a 1x3 pump whose two end cells are
 * separate ports, FLUID_IN on the {@link #intake()} end and FLUID_OUT on the {@link #output()} end
 * (layout hbm:flow_control_pump), so the networks on either side stay apart. One tank is both the
 * receiving and the sending tank; its size is the per-tick buffer.
 */
public class BlockEntityFlowControlPump extends BlockEntityMachineBase
        implements FluidTankEndpoint, IControlReceiver, SyncUnitSchema {

    public static final int MAX_BUFFER = 10_000;
    public static final float ROTOR_ACCELERATION = 1F;

    @SyncField(units = 1L)
    public int bufferSize = 100;

    @SyncField(units = 1L << 1)
    public final FluidTankNTM tank;

    private final FluidTankNTM[] tanks;

    @SyncField(units = 1L << 2)
    public ConnectionPriority priority = ConnectionPriority.NORMAL;

    @SyncField(units = 1L << 3)
    public boolean redstone = false;

    @SyncField(units = 1L << 4)
    public boolean isWorking = false;

    public boolean topRail = false;
    public boolean bottomRail = true;
    public float rotor;
    public float prevRotor;
    public float rotorSpeed;

    private final FluidFlushOutputs flush = new FluidFlushOutputs();

    public BlockEntityFlowControlPump(BlockPos pos, BlockState state) {
        super(ModBlockEntities.FLOW_CONTROL_PUMP.get(), pos, state, 0);
        this.tank = new FluidTankNTM(null, bufferSize);
        this.tanks = new FluidTankNTM[] {tank};
    }

    /** dir.getRotation(UP) in 1.7.10: the end cell that takes fluid in. */
    public Direction intake() {
        return getBlockState().getValue(BlockMultiblockCore.FACING).getClockWise();
    }

    /** dir.getRotation(DOWN) in 1.7.10: the end cell that sends fluid on. */
    public Direction output() {
        return getBlockState().getValue(BlockMultiblockCore.FACING).getCounterClockWise();
    }

    @Override
    public void tickServer() {
        ServerLevel server = (ServerLevel) level;
        flush.provide(server, this);

        // if the capacity were changed directly, any excess buffered fluid would be destroyed
        // when running a closed loop or handling hard to get fluids, that's quite bad
        if (bufferMismatch()) {
            int nextBuffer = Math.max(tank.getFill(), bufferSize);
            tank.changeTankSize(nextBuffer);
        }

        Direction dir = output();
        this.redstone =
                level.hasNeighborSignal(worldPosition)
                        || level.hasNeighborSignal(worldPosition.relative(dir))
                        || level.hasNeighborSignal(worldPosition.relative(dir.getOpposite()));

        networkPackNT(50);
        this.isWorking = false;
    }

    @Override
    public void tickClient() {
        if (level.getGameTime() % 20 == 0) {
            topRail = !level.getBlockState(worldPosition.above()).isAir();
            bottomRail = !level.getBlockState(worldPosition.below()).isAir();
        }

        if (isWorking) this.rotorSpeed += ROTOR_ACCELERATION;
        else this.rotorSpeed -= ROTOR_ACCELERATION;

        this.rotorSpeed = Mth.clamp(this.rotorSpeed, 0F, 30);

        this.prevRotor = this.rotor;
        this.rotor += this.rotorSpeed;

        if (this.rotor >= 360F) {
            this.rotor -= 360F;
            this.prevRotor -= 360F;
        }
    }

    public boolean bufferMismatch() {
        return this.bufferSize != tank.getMaxFill();
    }

    @Override
    public void useUpFluid(Fluid type, int pressure, long amount) {
        if (amount > 0 && tank.provides(type) && tank.getPressure() == pressure) {
            this.isWorking = true;
        }
        FluidTankEndpoint.super.useUpFluid(type, pressure, amount);
    }

    @Override
    public ConnectionPriority getFluidPriority() {
        return priority;
    }

    @Override
    public FluidTankNTM[] getSendingTanks() {
        return tanks;
    }

    @Override
    public FluidTankNTM[] getReceivingTanks() {
        return tanks;
    }

    @Override
    public void declareFlush(FlushLanes out) {
        out.add(tank, FlushFaces.own());
    }

    @Override
    public long getReceiverSpeed(Fluid type, int pressure) {
        return redstone || bufferMismatch() ? 0 : 1_000_000_000;
    }

    @Override
    public long getProviderSpeed(Fluid type, int pressure) {
        return redstone ? 0 : 1_000_000_000;
    }

    /** The fluid identifier on any cell of the pump; the client is told by the block. */
    public void setType(Fluid type) {
        tank.setTankTypeByIdentifier(type);
        setChanged();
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
        if (data.contains("capacity"))
            this.bufferSize = Mth.clamp(Nbt.getIntOr(data, "capacity", bufferSize), 0, MAX_BUFFER);
        if (data.contains("pressure"))
            tank.withPressure(
                    Mth.clamp(Nbt.getByteOr(data, "pressure", (byte) tank.getPressure()), 0, 5));
        if (data.contains("priority"))
            priority = priorityOf(Nbt.getByteOr(data, "priority", (byte) priority.ordinal()));
        setChanged();
    }

    private static ConnectionPriority priorityOf(int ordinal) {
        return ConnectionPriority.VALUES[
                Math.clamp(ordinal, 0, ConnectionPriority.VALUES.length - 1)];
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        input.child("t").ifPresent(tank::deserialize);
        priority = priorityOf(input.getByteOr("p", (byte) ConnectionPriority.NORMAL.ordinal()));
        bufferSize = Mth.clamp(input.getIntOr("buffer", bufferSize), 0, MAX_BUFFER);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        tank.serialize(output.child("t"));
        output.putByte("p", (byte) priority.ordinal());
        output.putInt("buffer", bufferSize);
    }

    @Override
    public long syncUnitMask() {
        return 0b1_1111;
    }

    @Override
    public void writeSyncUnit(int unit, ByteBuf output) {
        switch (unit) {
            case 0 -> output.writeInt(bufferSize);
            case 1 -> tank.packetSerialize(output);
            case 2 -> output.writeByte(priority.ordinal());
            case 3 -> output.writeBoolean(redstone);
            case 4 -> output.writeBoolean(isWorking);
            default -> throw new IllegalArgumentException("Invalid machine sync unit");
        }
    }

    @Override
    public void readSyncUnit(int unit, ByteBuf input) {
        switch (unit) {
            case 0 -> bufferSize = Mth.clamp(input.readInt(), 0, MAX_BUFFER);
            case 1 -> tank.packetDeserialize(input);
            case 2 -> priority = priorityOf(input.readByte());
            case 3 -> redstone = input.readBoolean();
            case 4 -> isWorking = input.readBoolean();
            default -> throw new IllegalArgumentException("Invalid machine sync unit");
        }
    }
}
