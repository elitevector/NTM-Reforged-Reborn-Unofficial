// SPDX-FileCopyrightText: 2026 movblock <admin@movblock.mov>
// SPDX-License-Identifier: LGPL-3.0-only

package com.hbm.saveddata.satellites;

import com.hbm.api.redstoneoverradio.IRORInteractive;
import com.hbm.blockentity.network.RTTYSystem;
import com.hbm.entity.ModEntities;
import com.hbm.entity.missile.EntitySatellitePod;
import com.hbm.lib.Library;
import com.hbm.registration.OverridePoint;
import com.hbm.saveddata.SatelliteSavedData;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Random;
import java.util.function.Supplier;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

public abstract class Satellite {

    public static Random rand = new Random();

    public static final String CHAN_SATLINK = "SAT_LINK";
    public static final String CMD_GETPOSITIONDATA = "getpositiondata";
    public static final int AUTOMATIC_Y = Integer.MIN_VALUE;

    public int targetX;
    public int targetZ;
    public String tx = "";
    /* Positional data for intercepts */
    public int posX;
    public int posY;
    public int posZ;
    public Optional<DriveType> driveInput = Optional.empty();
    public Optional<DriveType> driveOutput = Optional.empty();
    public List<ItemStack> requestableSlots = List.of();
    public DataComponentMap components = DataComponentMap.EMPTY;

    public static final OverridePoint<List<Supplier<? extends DataComponentType<?>>>> CARRIED =
            OverridePoint.of(Library.id("satellite_carried"), List.of());

    public static final OverridePoint<OrbitLevel> ORBIT_LEVEL =
            OverridePoint.of(Library.id("satellite_orbit_level"), (level, type) -> level);

    @FunctionalInterface
    public interface OrbitLevel {
        ServerLevel orbitLevel(ServerLevel level, SatelliteType type);
    }

    public static void orbit(
            ServerLevel level, SatelliteType type, int freq, double x, double y, double z) {
        orbit(level, new ItemStack(type.item()), freq, x, y, z);
    }

    public static boolean orbit(
            ServerLevel level, ItemStack part, int freq, double x, double y, double z) {
        int bx = Mth.floor(x), bz = Mth.floor(z);
        SatelliteSavedData data = SatelliteSavedData.at(level, bx, bz);
        Satellite existing = data.getSatFromFreq(freq);
        if (existing != null) {
            existing.onPartDelivered(level, part);
            data.setDirty();
            return true;
        }
        SatelliteType type = SatelliteType.fromStack(part);
        if (type == null) return false;
        ServerLevel orbit = ORBIT_LEVEL.get().orbitLevel(level, type);
        data = SatelliteSavedData.at(orbit, bx, bz);
        Satellite sat = type.create();
        sat.components = carried(part);
        data.put(freq, sat);
        sat.setTarget(bx, bz);
        sat.onOrbit(orbit, x, y, z);
        data.setDirty();
        return true;
    }

    private static DataComponentMap carried(ItemStack stack) {
        DataComponentMap.Builder builder = DataComponentMap.builder();
        for (Supplier<? extends DataComponentType<?>> type : CARRIED.get())
            carry(builder, stack, type.get());
        return builder.build();
    }

    private static <T> void carry(
            DataComponentMap.Builder builder, ItemStack stack, DataComponentType<T> type) {
        builder.set(type, stack.get(type));
    }

    public static boolean copyCarried(ItemStack from, ItemStack to) {
        boolean changed = false;
        for (Supplier<? extends DataComponentType<?>> type : CARRIED.get())
            changed |= copy(from, to, type.get());
        return changed;
    }

    private static <T> boolean copy(ItemStack from, ItemStack to, DataComponentType<T> type) {
        @Nullable T value = from.get(type);
        if (Objects.equals(value, to.get(type))) return false;
        to.set(type, value);
        return true;
    }

    public abstract SatelliteType type();

    /** If this satellite can be detected by tracking radar and targetable by ASAT weapons */
    public boolean isTrackable() {
        return true;
    }

    public void onOrbit(ServerLevel level, double x, double y, double z) {
        this.generateNewPositionInfo();

        RTTYSystem.broadcast(
                level,
                CHAN_SATLINK,
                "Established connection to "
                        + type().orbitName()
                        + " at "
                        + targetX
                        + " / "
                        + targetZ);
    }

    public void onPartDelivered(ServerLevel level, ItemStack part) {}

    public void setTarget(int x, int z) {
        targetX = x;
        targetZ = z;
    }

    protected void generateNewPositionInfo() {
        this.posX = rand.nextInt(100_000);
        this.posY = rand.nextInt(100_000);
        this.posZ = rand.nextInt(100_000);
    }

    public String getPositionData() {
        return this.posX + "-" + this.posY + "-" + this.posZ;
    }

    public List<Component> getInfo(ServerLevel level) {
        return List.of(Component.translatable(type().stationNameKey()));
    }

    public void onCommand(ServerLevel level, String... command) {
        onCommandTarget(command);
        onCommandImpl(level, command);
    }

    private void onCommandTarget(String... command) {
        if (command.length == 0) return;
        switch (command[0]) {
            case "settarget" -> {
                if (command.length == 3 || command.length == 4) {
                    targetX =
                            IRORInteractive.parseInt(
                                    command[1], Integer.MIN_VALUE, Integer.MAX_VALUE);
                    targetZ =
                            IRORInteractive.parseInt(
                                    command[command.length - 1],
                                    Integer.MIN_VALUE,
                                    Integer.MAX_VALUE);
                }
            }
            case "gettarget" -> tx = targetX + ";" + targetZ;
            case "gettargetx" -> tx = Integer.toString(targetX);
            case "gettargetz" -> tx = Integer.toString(targetZ);
            case CMD_GETPOSITIONDATA -> tx = getPositionData();
            default -> {}
        }
    }

    protected void onCommandImpl(ServerLevel level, String... command) {}

    public boolean hasData(ServerLevel level) {
        return driveInput.isPresent() && driveOutput.isPresent();
    }

    public void onUpdateTick(ServerLevel level) {}

    public Optional<DriveType> getOutputData(DriveType input) {
        return driveInput.filter(input::equals).flatMap(ignored -> driveOutput);
    }

    public void produceData(DriveType input, DriveType output) {
        driveInput = Optional.of(input);
        driveOutput = Optional.of(output);
    }

    public void consumeData() {
        driveInput = Optional.empty();
        driveOutput = Optional.empty();
    }

    public boolean tryRequestItems(ServerLevel level, int x, int y, int z) {
        if (requestableSlots.isEmpty()) return false;
        EntitySatellitePod pod =
                new EntitySatellitePod(ModEntities.SATELLITE_POD.get(), level)
                        .setup(y, requestableSlots);
        pod.setPos(x + 0.5D, 300D, z + 0.5D);
        level.addFreshEntity(pod);
        requestableSlots = List.of();
        SatelliteSavedData.at(level, x, z).setDirty();
        return true;
    }

    public State state() {
        return new State(
                targetX,
                targetZ,
                tx,
                driveInput,
                driveOutput,
                List.copyOf(requestableSlots),
                components,
                Optional.of(posX),
                Optional.of(posY),
                Optional.of(posZ));
    }

    public static Satellite restore(Satellite sat, State state) {
        sat.targetX = state.targetX();
        sat.targetZ = state.targetZ();
        sat.tx = state.tx();
        sat.driveInput = state.driveInput();
        sat.driveOutput = state.driveOutput();
        sat.requestableSlots = state.requestableSlots();
        sat.components = state.components();
        if (state.posX().isPresent() && state.posY().isPresent() && state.posZ().isPresent()) {
            sat.posX = state.posX().get();
            sat.posY = state.posY().get();
            sat.posZ = state.posZ().get();
        } else {
            sat.generateNewPositionInfo();
        }
        return sat;
    }

    public void onCoordAction(ServerLevel level, Player player, int x, int y, int z) {}

    public enum DriveType implements StringRepresentable {
        FLASH_EMPTY,
        DISK_EMPTY,
        FLASH_BROKEN,
        DISK_BROKEN,
        FLASH_FLIGHTSIM,
        FLASH_PARTICLESIM,
        DISK_FLIGHTDATA,
        DISK_FLIGHTDATA_PROCESSED,
        DISK_ORBITDATA,
        DISK_ORBITDATA_PROCESSED,
        KLAUS;

        public static final Codec<DriveType> CODEC =
                StringRepresentable.fromEnum(DriveType::values);

        @Override
        public String getSerializedName() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    public record State(
            int targetX,
            int targetZ,
            String tx,
            Optional<DriveType> driveInput,
            Optional<DriveType> driveOutput,
            List<ItemStack> requestableSlots,
            DataComponentMap components,
            Optional<Integer> posX,
            Optional<Integer> posY,
            Optional<Integer> posZ) {
        public static final Codec<State> CODEC =
                RecordCodecBuilder.create(
                        i ->
                                i.group(
                                                Codec.INT
                                                        .optionalFieldOf("targetX", 0)
                                                        .forGetter(State::targetX),
                                                Codec.INT
                                                        .optionalFieldOf("targetZ", 0)
                                                        .forGetter(State::targetZ),
                                                Codec.STRING
                                                        .optionalFieldOf("tx", "")
                                                        .forGetter(State::tx),
                                                DriveType.CODEC
                                                        .optionalFieldOf("driveInput")
                                                        .forGetter(State::driveInput),
                                                DriveType.CODEC
                                                        .optionalFieldOf("driveOutput")
                                                        .forGetter(State::driveOutput),
                                                ItemStack.OPTIONAL_CODEC
                                                        .listOf()
                                                        .optionalFieldOf(
                                                                "requestableSlots", List.of())
                                                        .forGetter(State::requestableSlots),
                                                DataComponentMap.CODEC
                                                        .optionalFieldOf(
                                                                "components",
                                                                DataComponentMap.EMPTY)
                                                        .forGetter(State::components),
                                                Codec.INT
                                                        .optionalFieldOf("posX")
                                                        .forGetter(State::posX),
                                                Codec.INT
                                                        .optionalFieldOf("posY")
                                                        .forGetter(State::posY),
                                                Codec.INT
                                                        .optionalFieldOf("posZ")
                                                        .forGetter(State::posZ))
                                        .apply(i, State::new));
    }
}
