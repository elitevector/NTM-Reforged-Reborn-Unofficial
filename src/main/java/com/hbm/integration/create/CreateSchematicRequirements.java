// SPDX-FileCopyrightText: 2026 SecretAgent12
// SPDX-License-Identifier: LGPL-3.0-only
// Additional terms under GPL-3.0 section 7 apply: see NOTICE.md

package com.hbm.integration.create;

import com.hbm.blocks.ModBlocks;
import com.hbm.items.ModItems;
import com.hbm.items.tool.ItemConveyorWand.ConveyorType;
import com.simibubi.create.api.schematic.requirement.SchematicRequirementRegistries;
import com.simibubi.create.content.schematics.requirement.ItemRequirement;
import com.simibubi.create.content.schematics.requirement.ItemRequirement.ItemUseType;
import java.util.function.Supplier;
import net.minecraft.world.level.block.Block;

/**
 * backport-fix: BF-143 — what Create's schematicannon takes from its chest for NTM conveyors.
 *
 * <p>By default the cannon asks for the block's own item. Conveyor blocks have one (hbm:conveyor
 * and the like), but nobody owns it: conveyors are crafted, laid and dropped as conveyor wands
 * (the loot tables drop the wand). The cannon waited for an item that never comes, and with
 * "skip missing" it just finished without them. Each conveyor block now costs the wand it drops:
 * belts their own kind, the chain lift and the chute a regular one. Only called with Create.
 */
public final class CreateSchematicRequirements {

    private CreateSchematicRequirements() {}

    public static void register() {
        costs(ModBlocks.CONVEYOR, ConveyorType.REGULAR);
        costs(ModBlocks.CONVEYOR_EXPRESS, ConveyorType.EXPRESS);
        costs(ModBlocks.CONVEYOR_DOUBLE, ConveyorType.DOUBLE);
        costs(ModBlocks.CONVEYOR_TRIPLE, ConveyorType.TRIPLE);
        costs(ModBlocks.CONVEYOR_LIFT, ConveyorType.REGULAR);
        costs(ModBlocks.CONVEYOR_CHUTE, ConveyorType.REGULAR);
    }

    private static void costs(Supplier<? extends Block> conveyor, ConveyorType wand) {
        SchematicRequirementRegistries.BLOCKS.register(
                conveyor.get(),
                (state, be) -> new ItemRequirement(ItemUseType.CONSUME, ModItems.CONVEYOR_WAND.stack(wand, 0b1)));
    }
}
