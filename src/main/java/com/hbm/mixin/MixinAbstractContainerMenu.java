// SPDX-FileCopyrightText: 2026 movblock <admin@movblock.mov>
// SPDX-License-Identifier: LGPL-3.0-only

package com.hbm.mixin;

import com.hbm.interfaces.injected.FuseContainerOwner;
import com.hbm.inventory.InventoryChanges;
import com.hbm.inventory.InventorySlotBinding;
import com.hbm.items.weapon.sedna.AkimboGhost;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AbstractContainerMenu.class)
public class MixinAbstractContainerMenu implements FuseContainerOwner {
    @Shadow private ItemStack carried;
    @Unique private @Nullable Object hbm$fuseOwner;

    @Override
    public @Nullable Object hbm$fuseOwner() {
        return hbm$fuseOwner;
    }

    @Override
    public void hbm$fuseOwner(@Nullable Object owner) {
        hbm$fuseOwner = owner;
    }

    @WrapOperation(
            method = "setCarried",
            at =
                    @At(
                            value = "FIELD",
                            target =
                                    "Lnet/minecraft/world/inventory/AbstractContainerMenu;carried:Lnet/minecraft/world/item/ItemStack;",
                            opcode = Opcodes.PUTFIELD))
    private void hbm$cursorChanged(
            AbstractContainerMenu self, ItemStack stack, Operation<Void> original) {
        // backport-fix: BF-155 the field, not getCarried(): Bukkit hybrids (Youer, Mohist...) patch
        // getCarried() to call setCarried(EMPTY) while the cursor is empty, and reading it here, before
        // the field was set, called back into this wrapper forever (StackOverflowError on the server)
        ItemStack previous = carried;
        if (previous != stack) InventorySlotBinding.unbind(previous, self);
        original.call(self, stack);
        // an empty cursor set empty again changes nothing for the fuses (and loops the same way)
        if (hbm$fuseOwner != null && !(previous.isEmpty() && stack.isEmpty()))
            InventoryChanges.publishedStack(self, -1, stack);
    }

    @Inject(method = "clicked", at = @At("HEAD"), cancellable = true)
    private void hbm$refuseAkimboGhostSwap(
            int slotIndex,
            int buttonNum,
            ClickType containerInput,
            Player player,
            CallbackInfo ci) {
        if (containerInput == ClickType.SWAP
                && buttonNum == Inventory.SLOT_OFFHAND
                && AkimboGhost.isGhost(player.getInventory().getItem(Inventory.SLOT_OFFHAND))) {
            ci.cancel();
        }
    }
}
