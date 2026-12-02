// SPDX-FileCopyrightText: HbmMods (The Bobcat)
// SPDX-FileCopyrightText: 2026 SecretAgent12
// SPDX-License-Identifier: LGPL-3.0-only

package com.hbm.render.world.skyfx;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.level.Level;

public abstract class SkyEffect {

    public final Level world;

    // not actually the in-world coordinates, these are just relative to the camera
    public double posX;
    public double posY;
    public double posZ;
    public double prevPosX;
    public double prevPosY;
    public double prevPosZ;
    protected double motionX;
    protected double motionY;
    protected double motionZ;
    protected float yaw;
    protected float pitch;
    protected float prevYaw;
    protected float prevPitch;

    protected int ticksExisted = 0;
    protected boolean isExpired = false;

    public SkyEffect(Level world) {
        this.world = world;
    }

    public SkyEffect withPos(double x, double y, double z) {
        this.prevPosX = this.posX = x;
        this.prevPosY = this.posY = y;
        this.prevPosZ = this.posZ = z;
        return this;
    }

    public SkyEffect withMotion(double x, double y, double z) {
        this.motionX = x;
        this.motionY = y;
        this.motionZ = z;
        return this;
    }

    public SkyEffect withAngleMotion(float yaw, float pitch, double speed) {
        this.prevYaw = this.yaw = yaw;
        this.prevPitch = this.pitch = pitch;

        // new Vec3NT(0, -speed, 0).rotateAroundZDeg(pitch).rotateAroundYDeg(yaw)
        double x = 0D;
        double y = -speed;
        double z = 0D;
        double zRad = pitch / 180D * Math.PI;
        double cos = Math.cos(zRad);
        double sin = Math.sin(zRad);
        double nx = x * cos + y * sin;
        double ny = y * cos - x * sin;
        x = nx;
        y = ny;
        double yRad = yaw / 180D * Math.PI;
        cos = Math.cos(yRad);
        sin = Math.sin(yRad);
        nx = x * cos + z * sin;
        double nz = z * cos - x * sin;
        return this.withMotion(nx, y, nz);
    }

    public void updateTick() {
        this.ticksExisted++;

        this.prevPosX = this.posX;
        this.prevPosY = this.posY;
        this.prevPosZ = this.posZ;

        this.posX += this.motionX;
        this.posY += this.motionY;
        this.posZ += this.motionZ;
    }

    public abstract void renderTick(PoseStack pose, MultiBufferSource buffers, float interp);

    public boolean getExpired() {
        return this.isExpired;
    }

    public void expire() {
        this.isExpired = true;
    }
}
