// SPDX-FileCopyrightText: HbmMods (The Bobcat)
// SPDX-FileCopyrightText: 2026 SecretAgent12
// SPDX-License-Identifier: LGPL-3.0-only

package com.hbm.inventory.container;

import com.hbm.blockentity.machine.BlockEntityMachineTrackingRadar;
import com.hbm.inventory.slot.SlotFiltered;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

public class MenuTrackingRadar extends BlockEntityMenu<BlockEntityMachineTrackingRadar> {

    public MenuTrackingRadar(
            int containerId, Inventory playerInv, BlockEntityMachineTrackingRadar be) {
        super(ModMenus.TRACKING_RADAR.get(), containerId, be);
        checkContainerSize(be, BlockEntityMachineTrackingRadar.SLOT_COUNT);

        // Battery
        addSlot(
                new SlotFiltered(
                        be,
                        BlockEntityMachineTrackingRadar.SLOT_BATTERY,
                        232,
                        108,
                        BlockEntityMachineTrackingRadar::isBattery));

        addStandardInventorySlots(playerInv, 48, 158);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return quickMoveUnsorted(player, index, BlockEntityMachineTrackingRadar.SLOT_COUNT);
    }
}
