// SPDX-FileCopyrightText: HbmMods (The Bobcat)
// SPDX-FileCopyrightText: 2026 SecretAgent12
// SPDX-License-Identifier: LGPL-3.0-only

package com.hbm.entity.missile;

import com.hbm.backport.compat.EntityCompat;
import com.hbm.backport.storage.ValueInput;
import com.hbm.backport.storage.ValueOutput;
import com.hbm.handler.UnstableFuses;
import com.hbm.interfaces.StoredItems;
import com.hbm.items.ISatChip;
import com.hbm.saveddata.satellites.Satellite;
import java.util.Arrays;
import java.util.List;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Shared base of the orbital rockets (Soyuz, Lambda-98): lift-off, payload, deployment at 600. */
public abstract class EntityRocketBase extends EntityCompat implements StoredItems {

    protected final ItemStack[] payload;
    protected double acceleration = 0.00D;

    protected EntityRocketBase(EntityType<?> type, Level level, int payloadCapacity) {
        super(type, level);
        this.payload = new ItemStack[payloadCapacity];
        Arrays.fill(this.payload, ItemStack.EMPTY);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {}

    @Override
    public void visitStoredItems(Visitor visitor) {
        for (int i = 0; i < payload.length; i++) {
            if (visitor.visit(payload[i]) && payload[i].isEmpty()) payload[i] = ItemStack.EMPTY;
        }
    }

    @Override
    public void tick() {
        Vec3 motion = getDeltaMovement();
        if (motion.y < 2.0D) {
            acceleration += 0.00025D;
            motion = new Vec3(motion.x, motion.y + acceleration, motion.z);
            setDeltaMovement(motion);
        }

        this.xo = this.xOld = getX();
        this.yo = this.yOld = getY();
        this.zo = this.zOld = getZ();
        setPos(getX() + motion.x, getY() + motion.y, getZ() + motion.z);

        if (getY() > 600 && !level().isClientSide()) {
            deployPayload();
            this.discard();
        }
    }

    public void setSat(ItemStack stack) {
        this.payload[0] = stack == null ? ItemStack.EMPTY : stack;
        UnstableFuses.changed(this);
    }

    public void setPayload(List<ItemStack> payload) {
        for (int i = 0; i < payload.size() && i < this.payload.length; i++) {
            ItemStack stack = payload.get(i);
            this.payload[i] = stack == null ? ItemStack.EMPTY : stack;
        }
        UnstableFuses.changed(this);
    }

    protected void deployPayload() {
        ItemStack load = this.payload[0];
        if (!load.isEmpty()
                && load.getItem() instanceof ISatChip
                && level() instanceof ServerLevel orbitLevel) {
            Satellite.orbit(orbitLevel, load, ISatChip.getFreqS(load), getX(), getY(), getZ());
        }
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        return false;
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 500000;
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        List<ItemStack> list =
                input.read("items", ItemStack.OPTIONAL_CODEC.listOf()).orElse(List.of());
        for (int i = 0; i < list.size() && i < payload.length; i++) {
            payload[i] = list.get(i);
        }
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        output.store("items", ItemStack.OPTIONAL_CODEC.listOf(), List.of(payload));
    }
}
