// SPDX-FileCopyrightText: 2026 SecretAgent12
// SPDX-License-Identifier: LGPL-3.0-only
// Additional terms under GPL-3.0 section 7 apply: see NOTICE.md

package com.hbm.compat.opencomputers;

import li.cil.oc.api.Network;
import li.cil.oc.api.driver.DriverBlock;
import li.cil.oc.api.machine.Arguments;
import li.cil.oc.api.machine.Callback;
import li.cil.oc.api.machine.Context;
import li.cil.oc.api.network.ManagedEnvironment;
import li.cil.oc.api.network.Visibility;
import li.cil.oc.api.prefab.AbstractManagedEnvironment;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.capabilities.BlockCapabilityCache;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;

/**
 * Lets an OpenComputers Adapter read a neighboring block's standard NeoForge energy capability.
 *
 * This is intentionally read-only. Remote machine control will be added through dedicated, permission-aware
 * drivers rather than exposing arbitrary BlockEntity internals.
 */
final class NtmEnergyDriver implements DriverBlock {

    private static boolean isNtmBlock(Level level, BlockPos pos) {
        return "hbm".equals(BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos).getBlock()).getNamespace());
    }

    private static BlockCapabilityCache<IEnergyStorage, Direction> createCache(
            ServerLevel level, BlockPos pos, Direction side) {
        return BlockCapabilityCache.create(Capabilities.EnergyStorage.BLOCK, level, pos, side);
    }

    @Override
    public boolean worksWith(Level level, BlockPos pos, Direction side) {
        if (!(level instanceof ServerLevel serverLevel) || !isNtmBlock(level, pos)) return false;
        return createCache(serverLevel, pos, side).getCapability() != null;
    }

    @Override
    public ManagedEnvironment createEnvironment(Level level, BlockPos pos, Direction side) {
        if (!(level instanceof ServerLevel serverLevel) || !isNtmBlock(level, pos)) return null;
        BlockCapabilityCache<IEnergyStorage, Direction> cache = createCache(serverLevel, pos, side);
        if (cache.getCapability() == null) return null;
        return new NtmEnergyEnvironment(cache);
    }

    private static final class NtmEnergyEnvironment extends AbstractManagedEnvironment {
        private final BlockCapabilityCache<IEnergyStorage, Direction> storage;

        private NtmEnergyEnvironment(BlockCapabilityCache<IEnergyStorage, Direction> storage) {
            this.storage = storage;
            setNode(Network.newNode(this, Visibility.Network)
                    .withComponent("ntm_energy", Visibility.Network)
                    .create());
        }

        @Callback(doc = "():number -- Current stored energy in the connected block.")
        public Object[] getEnergyStored(Context context, Arguments args) {
            IEnergyStorage handler = storage.getCapability();
            return new Object[] {handler == null ? 0 : handler.getEnergyStored()};
        }

        @Callback(doc = "():number -- Maximum energy capacity of the connected block.")
        public Object[] getMaxEnergyStored(Context context, Arguments args) {
            IEnergyStorage handler = storage.getCapability();
            return new Object[] {handler == null ? 0 : handler.getMaxEnergyStored()};
        }

        @Callback(doc = "():number -- Stored energy as a percentage of capacity.")
        public Object[] getEnergyPercent(Context context, Arguments args) {
            IEnergyStorage handler = storage.getCapability();
            if (handler == null || handler.getMaxEnergyStored() <= 0) return new Object[] {0.0};
            return new Object[] {100.0 * handler.getEnergyStored() / handler.getMaxEnergyStored()};
        }

        @Callback(doc = "():boolean -- Whether the connected block accepts energy.")
        public Object[] canReceive(Context context, Arguments args) {
            IEnergyStorage handler = storage.getCapability();
            return new Object[] {handler != null && handler.canReceive()};
        }

        @Callback(doc = "():boolean -- Whether the connected block can provide energy.")
        public Object[] canExtract(Context context, Arguments args) {
            IEnergyStorage handler = storage.getCapability();
            return new Object[] {handler != null && handler.canExtract()};
        }
    }
}
