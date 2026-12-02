// SPDX-FileCopyrightText: HbmMods (The Bobcat)
// SPDX-FileCopyrightText: 2026 SecretAgent12
// SPDX-License-Identifier: LGPL-3.0-only

package com.hbm.items;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

public interface IProtectiveItem {

    float[] getCurrentDTDR(
            ItemStack stack,
            LivingEntity entity,
            DamageSource damage,
            float amount,
            float pierceDT,
            float pierce);
}
