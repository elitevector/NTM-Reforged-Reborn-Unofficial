// SPDX-FileCopyrightText: HbmMods (The Bobcat)
// SPDX-FileCopyrightText: 2026 SecretAgent12
// SPDX-License-Identifier: LGPL-3.0-only

package com.hbm.blockentity.turret;

import com.hbm.api.block.IRadarCommandReceiver;
import net.minecraft.core.BlockPos;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public abstract class BlockEntityTurretRadarCommandBase extends BlockEntityTurretBaseNT
        implements IRadarCommandReceiver {

    // if target was designated by radar
    public boolean radarDesignatedTarget = false;

    protected BlockEntityTurretRadarCommandBase(
            BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public boolean sendCommandEntity(Entity target) {
        if (this.target != null || !isOn) return false;
        if (target == null || !target.isAlive()) return false;

        this.radarDesignatedTarget = true;
        if (!entityAcceptableTarget(target) || !entityInLOS(target)) return false;

        Vec3 pos = this.getTurretPos();
        Vec3 ent = this.getEntityPos(target);
        double dist = pos.distanceTo(ent);

        if (dist > this.getDetectorRange() * 4) {
            turnTowards(ent);
            return true;
        }

        this.target = target;
        return true;
    }

    @Override
    public boolean sendCommandPosition(int x, int y, int z) {
        if (!isOn) return false;
        // backport: BF-053 the turret aims in its own (plot) frame
        turnTowards(toPlot(new Vec3(x, y, z)));
        return true;
    }

    @Override
    protected void onTargetCleared() {
        this.radarDesignatedTarget = false;
    }

    /**
     * Checks line of sight to the passed entity along with whether the angle falls within swivel
     * range
     *
     * @return true if entity is in line of sight otherwise false
     */
    @Override
    public boolean entityInLOS(Entity e) {
        if (!e.isAlive()) return false;
        if (!hasThermalVision()
                && e instanceof LivingEntity living
                && living.hasEffect(MobEffects.INVISIBILITY)) return false;

        Vec3 pos = getTurretPos();
        Vec3 ent = getEntityPos(e);
        Vec3 delta = ent.subtract(pos);
        double length = delta.length();

        // the latter statement is only relevant for entities that have already been detected
        if (length < getDetectorGrace()
                || (!this.radarDesignatedTarget && length > getDetectorRange() * 1.1))
            return false;

        Vec3 unit = delta.normalize();
        double pitchDeg = Math.toDegrees(Math.asin(unit.y / unit.length()));
        if (pitchDeg < -getTurretDepression() || pitchDeg > getTurretElevation()) return false;

        return !isObstructedOpaque(ent, pos);
    }
}
