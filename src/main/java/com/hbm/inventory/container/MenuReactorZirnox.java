// SPDX-FileCopyrightText: 2026 movblock <admin@movblock.mov>
// SPDX-License-Identifier: LGPL-3.0-only

package com.hbm.inventory.container;

import com.hbm.blockentity.machine.BlockEntityReactorZirnox;
import com.hbm.inventory.slot.SlotFiltered;
import com.hbm.items.ModItems;
import com.hbm.items.machine.ItemZirnoxRod;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

public class MenuReactorZirnox extends BlockEntityMenu<BlockEntityReactorZirnox> {

    private static final int SLOT_COUNT = 28;
    /** Machine slots shown in the menu: 24 rods + CO2 in/out (slots 26/27 are unused since PR #3535). */
    private static final int MENU_SLOTS = 26;
    private static final int[] ROD_X = {
        28, 64, 100, 10, 46, 82, 118, 28, 64, 100, 10, 46, 82, 118, 28, 64, 100, 10, 46, 82, 118,
        28, 64, 100
    };
    private static final int[] ROD_Y = {
        10, 10, 10, 28, 28, 28, 28, 46, 46, 46, 64, 64, 64, 64, 82, 82, 82, 100, 100, 100, 100, 118,
        118, 118
    };

    public MenuReactorZirnox(int containerId, Inventory playerInv, BlockEntityReactorZirnox be) {
        this(containerId, playerInv, be, be);
    }

    private MenuReactorZirnox(
            int containerId,
            Inventory playerInv,
            Container container,
            BlockEntityReactorZirnox be) {
        super(ModMenus.REACTOR_ZIRNOX.get(), containerId, be, container);
        checkContainerSize(container, SLOT_COUNT);

        for (int i = 0; i < 24; i++) {
            addSlot(
                    new SlotFiltered(
                            container,
                            i,
                            ROD_X[i],
                            ROD_Y[i],
                            s ->
                                    s.getItem() instanceof ItemZirnoxRod
                                            || s.is(ModItems.METEORITE_SWORD_BRED.get())));
        }
        addSlot(new Slot(container, 24, 154, 122));
        addSlot(new SlotFiltered(container, 25, 172, 122, SlotFiltered.NONE));

        addStandardInventorySlots(playerInv, 35, 169);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return quickMove(
                player,
                index,
                false,
                stack -> {
                    int invEnd = slots.size();

                    // upstream merges into 25..end (incl. the CO2 output slot); starting at the
                    // player inventory avoids merging a stack into itself
                    if (index < MENU_SLOTS) return moveItemStackTo(stack, MENU_SLOTS, invEnd, true);
                    if (stack.getItem() instanceof ItemZirnoxRod)
                        return moveItemStackTo(stack, 0, 24, true);
                    if (blockEntity().carbonDioxide.containerContent(stack) > 0) {
                        return moveItemStackTo(stack, 24, 25, false);
                    }
                    return false;
                });
    }
}
