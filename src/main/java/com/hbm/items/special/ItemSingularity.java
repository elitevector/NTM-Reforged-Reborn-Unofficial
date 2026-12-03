// SPDX-FileCopyrightText: 2026 movblock <admin@movblock.mov>
// SPDX-License-Identifier: LGPL-3.0-only

package com.hbm.items.special;

import com.hbm.data.ItemData;
import com.hbm.explosion.vanillant.ExplosionVNT;
import com.hbm.explosion.vanillant.standard.EntityProcessorCrossSmooth;
import com.hbm.explosion.vanillant.standard.ExplosionEffectWeapon;
import com.hbm.explosion.vanillant.standard.PlayerProcessorStandard;
import com.hbm.interfaces.IItemEntityUpdate;
import java.util.function.BiFunction;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import com.hbm.backport.TooltipDisplay;
import com.hbm.backport.compat.ItemCompat;
import net.minecraft.world.level.Level;

// 1.7.10 ItemSingularity (PROTO/STANDARD/BHOLE/SPARK metas) as flat items
public class ItemSingularity extends ItemCompat implements IItemEntityUpdate {

    private final Consumer<ItemEntity> effect;

    public ItemSingularity(
            BiFunction<Level, Float, Entity> factory, float size, Properties properties) {
        this(
                entity -> {
                    Entity well = factory.apply(entity.level(), size);
                    well.setPos(entity.getX(), entity.getY(), entity.getZ());
                    entity.level().addFreshEntity(well);
                },
                properties);
    }

    public ItemSingularity(Consumer<ItemEntity> effect, Properties properties) {
        super(properties);
        this.effect = effect;
    }

    // PROTO: a small piercing blast instead of a gravity well
    public static void protoBlast(ItemEntity entity) {
        ExplosionVNT vnt =
                new ExplosionVNT(entity.level(), entity.getX(), entity.getY(), entity.getZ(), 5F);
        vnt.setEntityProcessor(new EntityProcessorCrossSmooth(0.5, 250).setupPiercing(15F, 0.5F));
        vnt.setPlayerProcessor(new PlayerProcessorStandard());
        vnt.setSFX(new ExplosionEffectWeapon(5, 1F, 0.5F));
        vnt.explode();
    }

    @Override
    public boolean updateDroppedItem(ItemEntity entity) {
        // with the drop config off the item now just lies there
        if (!entity.onGround() || !ItemData.DROP_SINGULARITY.get()) return false;

        effect.accept(entity);
        entity.discard();
        return true;
    }

    @Override
    public void appendHoverText(
            ItemStack stack,
            TooltipContext context,
            TooltipDisplay display,
            Consumer<Component> adder,
            TooltipFlag flag) {
        adder.accept(
                Component.literal("[")
                        .append(Component.translatable("trait.drop"))
                        .append("]")
                        .withStyle(ChatFormatting.RED));
    }
}
