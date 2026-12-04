// SPDX-FileCopyrightText: 2026 SecretAgent12
// SPDX-License-Identifier: LGPL-3.0-only
// Additional terms under GPL-3.0 section 7 apply: see NOTICE.md

package com.hbm.mixin.sable;

import com.hbm.client.particle.ParticleCoolingTower;
import dev.ryanhcode.sable.api.particle.ParticleSubLevelKickable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/**
 * backport-fix: BF-160 Sable compat (not in ntm-next), same as MixinSableGasFlameParticle: Sable
 * stops every particle that moves into a physics build's blocks. Cooling tower steam is born at the
 * top of the tower's model, so on a build every plume stuck at the stack: hundreds of growing quads
 * in one spot (a white glare, FPS drop) instead of steam rising. Through Sable's own opt-out the
 * steam ignores builds and does not ride along. Covers every user of the particle (towers, coker,
 * pyro oven, crucible...). Client only; applied only when Sable is present (SableMixinPlugin),
 * compiled against stubs (src/sableStubs).
 */
@Mixin(ParticleCoolingTower.class)
public abstract class MixinSableCoolingTowerParticle implements ParticleSubLevelKickable {

    @Unique
    private static boolean hbm$steamLeavesTheBuild() {
        return true;
    }

    @Override
    public boolean sable$shouldCareAboutIntersectingSubLevels() {
        return Boolean.FALSE;
    }

    @Override
    public boolean sable$shouldKickFromTracking() {
        return hbm$steamLeavesTheBuild();
    }

    @Override
    public boolean sable$shouldCollideWithTrackingSubLevel() {
        return false;
    }
}
