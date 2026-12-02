// SPDX-FileCopyrightText: 2026 movblock <admin@movblock.mov>
// SPDX-License-Identifier: LGPL-3.0-only

package com.hbm.items.machine;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;

/**
 * @param bookmarks the multi identifier's favourite fluids (1.7.10 "bookmarks" tag, orig-update [022])
 */
public record FluidIdentifierData(Fluid primary, Fluid secondary, List<Fluid> bookmarks) {

    /** Same as 1.7.10 GUIScreenFluid: two rows of nine. */
    public static final int MAX_BOOKMARKS = 18;

    public static final FluidIdentifierData EMPTY =
            new FluidIdentifierData(Fluids.EMPTY, Fluids.EMPTY);

    public static final Codec<FluidIdentifierData> CODEC =
            RecordCodecBuilder.create(
                    inst ->
                            inst.group(
                                            BuiltInRegistries.FLUID
                                                    .byNameCodec()
                                                    .fieldOf("primary")
                                                    .forGetter(FluidIdentifierData::primary),
                                            BuiltInRegistries.FLUID
                                                    .byNameCodec()
                                                    .fieldOf("secondary")
                                                    .forGetter(FluidIdentifierData::secondary),
                                            BuiltInRegistries.FLUID
                                                    .byNameCodec()
                                                    .listOf()
                                                    .optionalFieldOf("bookmarks", List.of())
                                                    .forGetter(FluidIdentifierData::bookmarks))
                                    .apply(inst, FluidIdentifierData::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, FluidIdentifierData> STREAM_CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.registry(Registries.FLUID),
                    FluidIdentifierData::primary,
                    ByteBufCodecs.registry(Registries.FLUID),
                    FluidIdentifierData::secondary,
                    ByteBufCodecs.registry(Registries.FLUID).apply(ByteBufCodecs.list(MAX_BOOKMARKS)),
                    FluidIdentifierData::bookmarks,
                    FluidIdentifierData::new);

    public FluidIdentifierData {
        bookmarks = List.copyOf(bookmarks);
    }

    public FluidIdentifierData(Fluid primary, Fluid secondary) {
        this(primary, secondary, List.of());
    }

    public FluidIdentifierData withPrimary(Fluid p) {
        return new FluidIdentifierData(p, this.secondary, this.bookmarks);
    }

    public FluidIdentifierData withSecondary(Fluid s) {
        return new FluidIdentifierData(this.primary, s, this.bookmarks);
    }

    public FluidIdentifierData swap() {
        return new FluidIdentifierData(this.secondary, this.primary, this.bookmarks);
    }

    public FluidIdentifierData withBookmarks(List<Fluid> b) {
        return new FluidIdentifierData(
                this.primary, this.secondary, b.size() > MAX_BOOKMARKS ? b.subList(0, MAX_BOOKMARKS) : b);
    }
}
