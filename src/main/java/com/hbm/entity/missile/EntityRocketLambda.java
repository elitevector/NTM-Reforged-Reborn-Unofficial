// SPDX-FileCopyrightText: HbmMods (The Bobcat)
// SPDX-FileCopyrightText: 2026 SecretAgent12
// SPDX-License-Identifier: LGPL-3.0-only

package com.hbm.entity.missile;

import com.hbm.client.ClientEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;

public class EntityRocketLambda extends EntityRocketBase {

    public EntityRocketLambda(EntityType<? extends EntityRocketLambda> type, Level level) {
        super(type, level, 1);
    }

    @Override
    public void tick() {
        super.tick();

        if (level().isClientSide()) {
            spawnExhaust(getX(), getY() + 1, getZ());
        }
    }

    private void spawnExhaust(double x, double y, double z) {
        ClientEffects.spawnRocketFlame(
                level(),
                x,
                y,
                z,
                1.5F,
                0.0D,
                -1D + random.nextDouble() * 0.25D,
                0.0D,
                300 + random.nextInt(50));

        if (this.tickCount % 10 == 0) {
            double angle = Math.toRadians(45 * this.random.nextInt(8));
            double vecX = Math.cos(angle);
            double vecZ = -Math.sin(angle);
            double j = 0.5;

            ClientEffects.spawnRocketFlame(
                    level(),
                    getX() - vecX * j,
                    getY(),
                    getZ() - vecZ * j,
                    1F,
                    vecX,
                    getDeltaMovement().y - 0.5,
                    vecZ,
                    60 + random.nextInt(20));
        }
    }
}
