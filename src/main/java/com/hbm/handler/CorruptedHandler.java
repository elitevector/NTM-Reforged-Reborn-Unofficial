// SPDX-FileCopyrightText: HbmMods (The Bobcat)
// SPDX-FileCopyrightText: 2026 SecretAgent12
// SPDX-License-Identifier: LGPL-3.0-only

package com.hbm.handler;

import com.hbm.extprop.HbmPlayerProps;
import com.hbm.items.EnumSecretType;
import com.hbm.items.IStatTrack;
import com.hbm.items.ModItems;
import com.hbm.items.weapon.sedna.ItemGunBaseNT;
import com.hbm.items.weapon.sedna.ItemGunBaseNT.WeaponQuality;
import com.hbm.items.weapon.sedna.factory.GunFactory;
import com.hbm.sound.ModSounds;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;

/** The corrupted gun chain from 1.7.10 ModEventHandler: globs, legendary guns, stat tracking. */
public class CorruptedHandler {

    public static void register() {
        NeoForge.EVENT_BUS.addListener(CorruptedHandler::onItemEntityPickedUp);
        NeoForge.EVENT_BUS.addListener(CorruptedHandler::onExplosion);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, CorruptedHandler::onEntityDeath);
    }

    /** 1.7.10 onItemEntityPickedUp: globs are eaten, the 10th grants a corrupted gun. */
    public static void onItemEntityPickedUp(ItemEntityPickupEvent.Pre event) {

        ItemEntity item = event.getItemEntity();
        ItemStack stack = item.getItem();
        Player player = event.getPlayer();

        // the 1.7.10 pickup event only fires once the pickup delay is over (NeoForge fires it earlier)
        if (item.hasPickUpDelay()) return;

        if (!player.level().isClientSide() && !stack.isEmpty()) {

            if (ModItems.ITEM_SECRET.is(stack, EnumSecretType.GLOB)) {

                HbmPlayerProps data = HbmPlayerProps.getData(player);
                int before = data.globsCollected;
                data.globsCollected += Math.max(0, stack.getCount());

                if (before < 10 && data.globsCollected >= 10) {
                    GunFactory.grantCorruptedItem(player);
                }

                event.setCanPickup(TriState.FALSE);
                item.discard();
                player.level()
                        .playSound(
                                null,
                                item.getX(),
                                item.getY(),
                                item.getZ(),
                                ModSounds.PIN_UNLOCK.get(),
                                SoundSource.PLAYERS,
                                1F,
                                1F);
            }
        }
    }

    /** 1.7.10 onExplosion: a legendary gun caught in an explosion turns into a glob. */
    public static void onExplosion(ExplosionEvent.Detonate event) {

        Level level = event.getLevel();
        if (level.isClientSide()) return;

        for (Entity e : event.getAffectedEntities()) {
            if (!(e instanceof ItemEntity entity)) continue;
            ItemStack stack = entity.getItem();

            if (!stack.isEmpty() && stack.getItem() instanceof ItemGunBaseNT gun) {

                if (gun.quality == WeaponQuality.LEGENDARY) {
                    entity.discard();
                    ItemEntity glob =
                            new ItemEntity(
                                    level,
                                    entity.getX(),
                                    entity.getY(),
                                    entity.getZ(),
                                    ModItems.ITEM_SECRET.stack(EnumSecretType.GLOB));
                    glob.setDeltaMovement(Vec3.ZERO);
                    level.addFreshEntity(glob);
                }
            }
        }
    }

    /** 1.7.10 onEntityDeathLast: IStatTrack weapons count kills. */
    public static void onEntityDeath(LivingDeathEvent event) {
        if (event.getSource().getEntity() instanceof LivingEntity source) {
            ItemStack held = source.getMainHandItem();
            if (!held.isEmpty() && held.getItem() instanceof IStatTrack weapon) {
                weapon.tickUp(held, event.getEntity());
            }
        }
    }
}
