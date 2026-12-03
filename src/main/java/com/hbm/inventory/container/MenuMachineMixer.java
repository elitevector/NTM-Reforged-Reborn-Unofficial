// SPDX-FileCopyrightText: 2026 movblock <admin@movblock.mov>
// SPDX-License-Identifier: LGPL-3.0-only

package com.hbm.inventory.container;

import com.hbm.api.energymk2.IBatteryItem;
import com.hbm.blockentity.machine.BlockEntityMachineMixer;
import com.hbm.inventory.slot.SlotFiltered;
import com.hbm.inventory.slot.SlotUpgrade;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

public class MenuMachineMixer extends BlockEntityMenu<BlockEntityMachineMixer> {

    private final SyncedData data;

    public MenuMachineMixer(int containerId, Inventory playerInv, BlockEntityMachineMixer be) {
        this(
                containerId,
                playerInv,
                be,
                playerInv.player.level().isClientSide()
                        ? SyncedData.client(BlockEntityMachineMixer.class)
                        : SyncedData.of(be),
                be);
    }

    private MenuMachineMixer(
            int containerId,
            Inventory playerInv,
            Container container,
            SyncedData data,
            BlockEntityMachineMixer be) {
        super(ModMenus.MACHINE_MIXER.get(), containerId, be, container);
        checkContainerSize(container, BlockEntityMachineMixer.SLOT_COUNT);
        this.data = data;

        addSlot(
                new SlotFiltered(
                        container,
                        BlockEntityMachineMixer.SLOT_BATTERY,
                        12,
                        72,
                        IBatteryItem::isBattery));
        // Upstream b1a62eb2d: slots respect the machine's canPlaceItem (SlotNonRetarded)
        addSlot(SlotFiltered.gated(container, BlockEntityMachineMixer.SLOT_ITEM_INPUT, 52, 72));
        addSlot(SlotFiltered.gated(container, BlockEntityMachineMixer.SLOT_FLUID_ID, 126, 72));
        addSlot(new SlotUpgrade(container, BlockEntityMachineMixer.SLOT_UPGRADE_START, 148, 18));
        addSlot(
                new SlotUpgrade(
                        container, BlockEntityMachineMixer.SLOT_UPGRADE_START + 1, 148, 36));

        addStandardInventorySlots(playerInv, 8, 122);
        addDataSlots(data);
    }

    public long getPower() {
        return data.get("power");
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        // Upstream b1a62eb2d: ContainerBase behaviour, merge into the first slot that accepts it
        return quickMoveFilteredUnsorted(player, index, BlockEntityMachineMixer.SLOT_COUNT);
    }
}
