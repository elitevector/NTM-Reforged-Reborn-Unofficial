// SPDX-FileCopyrightText: 2026 SecretAgent12
// SPDX-License-Identifier: LGPL-3.0-only
// Additional terms under GPL-3.0 section 7 apply: see NOTICE.md

package com.hbm.integration.ponder;

import com.hbm.blockentity.machine.BlockEntityCrucible;
import com.hbm.blockentity.machine.BlockEntityFireboxBase;
import com.hbm.blockentity.machine.BlockEntityFoundryBasin;
import com.hbm.blockentity.machine.BlockEntityFoundryChannel;
import com.hbm.blockentity.machine.BlockEntityFoundryMold;
import com.hbm.blockentity.machine.BlockEntityFoundryOutlet;
import com.hbm.blockentity.machine.BlockEntityFoundryTank;
import com.hbm.inventory.material.MaterialShapes;
import com.hbm.inventory.material.Mats;
import com.hbm.lib.Library;
import net.createmod.catnip.math.Pointing;
import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.registration.PonderSceneRegistrationHelper;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * backport: Ponder storyboards for the foundry (crucible, channels, basins) and the mustard willow. They
 * port Bob's World-In-A-Jar lessons cannery.crucible, cannery.foundryChannel and cannery.willow (texts
 * verbatim, Bob's order). The Ponder level runs no server ticks, so the molten metal, pour streams and
 * cast items are set on the block entities' public fields (type, amount, inventory, wasteStack, streams).
 */
public final class PonderFoundryScenes {
    private PonderFoundryScenes() {}

    /** Pour streams fade after 20 ticks (RenderCrucible / RenderFoundryOutlet), so they are renewed while pouring. */
    private static final float POUR_LEN = 1.0F;
    private static final int GOLD_11_INGOTS = 11 * 72; // MaterialShapes.INGOT.q(11)

    public static void register(PonderSceneRegistrationHelper<ResourceLocation> helper) {
        helper.forComponents(Library.id("machine_crucible"))
                .addStoryBoard("crucible", PonderFoundryScenes::crucible);
        helper.forComponents(Library.id("machine_crucible"), Library.id("foundry_mold"))
                .addStoryBoard("crucible_casting", PonderFoundryScenes::crucibleCasting);
        helper.forComponents(Library.id("foundry_channel"), Library.id("foundry_outlet"),
                        Library.id("foundry_mold"), Library.id("foundry_basin"), Library.id("foundry_tank"))
                .addStoryBoard("foundry_channel", PonderFoundryScenes::foundryChannel);
        helper.forComponents(Library.id("plant_item_mustardwillow"), Library.id("plant_flower_cd0"),
                        Library.id("plant_flower_cd1"), Library.id("plant_tall_cd2"),
                        Library.id("plant_tall_cd3"), Library.id("plant_tall_cd4"))
                .addStoryBoard("mustard_willow", PonderFoundryScenes::mustardWillow);
    }

    private static ItemStack item(String id) {
        return new ItemStack(BuiltInRegistries.ITEM.get(Library.id(id)));
    }

    private static BlockState block(String id) {
        Block b = BuiltInRegistries.BLOCK.get(Library.id(id));
        return b.defaultBlockState();
    }

    private static int gold() {
        return Mats.MAT_GOLD.moltenColor;
    }

    // ---------------------------------------------------------------- crucible

    /* Crucible core (2,2,2), facing east: 3x2x3 around the core (x 1..3, y 2..3, z 1..3). Recipe metal
     * pours from the east spout (facing), byproducts from the west spout (facing.getOpposite()), both
     * 1.875 blocks from the core centre (BlockEntityCrucible#pourOut). Firebox core (2,1,2): 3x1x3. */
    private static final Vec3 GREEN_SPOUT = new Vec3(0.75, 2.5, 2.5);
    private static final Vec3 RED_SPOUT = new Vec3(4.25, 2.5, 2.5);
    private static final AABB GREEN_BOX = new AABB(0.25, 1.9, 2.0, 1.0, 2.9, 3.0);
    private static final AABB RED_BOX = new AABB(4.0, 1.9, 2.0, 4.75, 2.9, 3.0);

    private static void lightFirebox(SceneBuilder scene, BlockPos firebox) {
        scene.world().modifyBlockEntity(firebox, BlockEntityFireboxBase.class, be -> be.wasOn = true);
    }

    private static void setWaste(SceneBuilder scene, BlockPos crucible, int amount, boolean pouring) {
        scene.world().modifyBlockEntity(crucible, BlockEntityCrucible.class, be -> {
            be.wasteStack.clear();
            if (amount > 0) be.wasteStack.add(new Mats.MaterialStack(Mats.MAT_GOLD, amount));
            be.streams.clear();
            if (pouring) be.streams.add(new BlockEntityCrucible.PourStream(gold(), true, POUR_LEN, be.getLevel().getGameTime()));
        });
    }

    public static void crucible(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title("crucible", "Melting Metal in the Crucible");
        scene.configureBasePlate(0, 0, 5);
        {
            scene.showBasePlate();
            scene.idle(10);
        }
        BlockPos firebox = util.grid().at(2, 1, 2);
        BlockPos crucible = util.grid().at(2, 2, 2);
        Vec3 top = util.vector().of(2.5, 3.6, 1.0);

        scene.world().showSection(util.select().position(crucible), Direction.DOWN);
        scene.idle(0x14);
        scene.overlay().showText(100)
                .text("The crucible is used to smelt ores, ingots or other metallic items for alloying and to cast them into different shapes.")
                .pointAt(top)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(110);

        scene.overlay().showText(110)
                .text("It requires an external heat source connected to the bottom, like a firebox.")
                .pointAt(util.vector().of(2.5, 2.0, 1.0))
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(20);
        scene.world().showSection(util.select().position(firebox), Direction.EAST);
        scene.idle(30);
        scene.overlay().showControls(util.vector().of(2.5, 1.5, 1.0), Pointing.DOWN, 40)
                .rightClick()
                .withItem(new ItemStack(Items.COAL));
        scene.idle(20);
        lightFirebox(scene, firebox);
        scene.idle(50);

        scene.overlay().showText(90)
                .text("Once heated up, the crucible can be used in two ways, with or without a recipe template.")
                .pointAt(top)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(103);
        scene.overlay().showText(70)
                .text("The crucible has two storage buffers for material:")
                .pointAt(top)
                .placeNearTarget();
        scene.idle(80);

        scene.overlay().chaseBoundingBoxOutline(PonderPalette.GREEN, GREEN_BOX, GREEN_BOX, 330);
        scene.overlay().showText(100)
                .text("The buffer to the left is for §abyproducts§r, all material smelted without a recipe template will land here.")
                .pointAt(GREEN_SPOUT)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(30);
        scene.overlay().showControls(util.vector().of(2.5, 4.0, 2.5), Pointing.DOWN, 40)
                .withItem(new ItemStack(Items.GOLD_INGOT, 11));
        scene.idle(30);
        setWaste(scene, crucible, GOLD_11_INGOTS, false);
        scene.idle(50);
        scene.overlay().showText(100)
                .text("If a recipe is installed, materials that do not match the recipe will also be stored here.")
                .pointAt(GREEN_SPOUT)
                .placeNearTarget();
        scene.idle(110);
        scene.overlay().showText(100)
                .text("Materials in this buffer will not react with each other, they can only be output from the green outlet for casting.")
                .pointAt(GREEN_SPOUT)
                .placeNearTarget();
        scene.idle(110);
        scene.markAsFinished();
    }

    public static void crucibleCasting(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title("crucible_casting", "Crucible Recipes and Casting");
        scene.configureBasePlate(0, 0, 5);
        scene.showBasePlate();
        scene.idle(10);
        BlockPos firebox = util.grid().at(2, 1, 2);
        BlockPos crucible = util.grid().at(2, 2, 2);
        BlockPos mold = util.grid().at(0, 1, 2); // shallow foundry basin under the byproduct spout
        Vec3 moldTop = util.vector().of(0.5, 1.5, 2.5); // the shallow basin is half a block tall
        Vec3 top = util.vector().of(2.5, 3.6, 1.0);

        lightFirebox(scene, firebox);
        scene.world().showSection(util.select().fromTo(1, 1, 1, 3, 3, 3), Direction.DOWN);
        scene.idle(20);
        scene.rotateCameraY(90);
        scene.idle(20);

        scene.overlay().chaseBoundingBoxOutline(PonderPalette.RED, RED_BOX, RED_BOX, 200);
        scene.overlay().showText(100)
                .text("The buffer to the right is for §crecipes§r, if a recipe is installed and that particular material is relevant to that recipe, it will land here.")
                .pointAt(RED_SPOUT)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(110);
        scene.overlay().showText(90)
                .text("The materials will slowly combine into the output material which is automatically output from the red outlet.")
                .pointAt(RED_SPOUT)
                .placeNearTarget();
        scene.idle(100);
        scene.overlay().showText(110)
                .text("Note that only this buffer handles recipes. If a template is installed retroactively, materials in the byproduct buffer will not combine, nor transfer to the recipe buffer.")
                .colored(PonderPalette.BLUE)
                .pointAt(top)
                .placeNearTarget();
        scene.idle(120);
        scene.rotateCameraY(-90);
        scene.idle(20);

        scene.overlay().showText(90)
                .text("The outlet will output material automatically, if the target is valid, for example a foundry channel or a mold.")
                .pointAt(GREEN_SPOUT)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(30);
        scene.world().showSection(util.select().position(mold), Direction.DOWN);
        scene.idle(20);
        scene.overlay().showControls(moldTop, Pointing.DOWN, 40)
                .rightClick()
                .withItem(item("mold_ingot"));
        scene.idle(15);
        scene.world().modifyBlockEntity(mold, BlockEntityFoundryMold.class, be -> be.inventory.set(0, item("mold_ingot")));
        scene.idle(25);
        scene.overlay().showControls(util.vector().of(2.5, 4.0, 2.5), Pointing.DOWN, 30)
                .withItem(new ItemStack(Items.GOLD_INGOT, 11));
        scene.idle(20);
        setWaste(scene, crucible, GOLD_11_INGOTS, false);
        scene.idle(20);

        // ingot mold: capacity = mold cost INGOT.q(1) = 72 (ItemMold.MoldShape#getCost)
        int ingot = MaterialShapes.INGOT.q(1);
        for (int i = 1; i <= 24; i++) {
            int poured = ingot * i / 24;
            setWaste(scene, crucible, GOLD_11_INGOTS - poured, true);
            scene.world().modifyBlockEntity(mold, BlockEntityFoundryMold.class, be -> {
                be.type = Mats.MAT_GOLD;
                be.amount = poured;
            });
            scene.idle(3);
        }
        setWaste(scene, crucible, GOLD_11_INGOTS - ingot, false);
        scene.idle(40);
        scene.world().modifyBlockEntity(mold, BlockEntityFoundryMold.class, be -> {
            be.type = null;
            be.amount = 0;
            be.inventory.set(1, new ItemStack(Items.GOLD_INGOT));
        });
        scene.idle(30);
        scene.overlay().showControls(moldTop, Pointing.DOWN, 30).rightClick();
        scene.idle(15);
        scene.world().modifyBlockEntity(mold, BlockEntityFoundryMold.class, be -> be.inventory.set(1, ItemStack.EMPTY));
        scene.idle(20);

        scene.overlay().showText(90)
                .text("As with all foundry blocks, a shovel can be used to remove all material from the crucible.")
                .pointAt(top)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(20);
        scene.overlay().showControls(util.vector().of(2.5, 4.0, 2.5), Pointing.DOWN, 40)
                .rightClick()
                .withItem(new ItemStack(Items.IRON_SHOVEL));
        scene.idle(10);
        setWaste(scene, crucible, 0, false);
        scene.idle(70);
        scene.markAsFinished();
    }

    // ---------------------------------------------------------- foundry channel

    private static void pour(SceneBuilder scene, BlockPos outlet) {
        scene.world().modifyBlockEntity(outlet, BlockEntityFoundryOutlet.class, be -> {
            be.streams.clear();
            be.streams.add(new BlockEntityCrucible.PourStream(gold(), false, POUR_LEN, be.getLevel().getGameTime()));
        });
    }

    private static void stopPour(SceneBuilder scene, BlockPos outlet) {
        scene.world().modifyBlockEntity(outlet, BlockEntityFoundryOutlet.class, be -> be.streams.clear());
    }

    private static void channel(SceneBuilder scene, BlockPos pos, int amount) {
        scene.world().modifyBlockEntity(pos, BlockEntityFoundryChannel.class, be -> {
            be.type = amount > 0 ? Mats.MAT_GOLD : null;
            be.amount = amount;
        });
    }

    private static void tank(SceneBuilder scene, BlockPos pos, int amount) {
        scene.world().modifyBlockEntity(pos, BlockEntityFoundryTank.class, be -> {
            be.type = amount > 0 ? Mats.MAT_GOLD : null;
            be.amount = amount;
        });
    }

    private static void mold(SceneBuilder scene, BlockPos pos, int amount) {
        scene.world().modifyBlockEntity(pos, BlockEntityFoundryMold.class, be -> {
            be.type = amount > 0 ? Mats.MAT_GOLD : null;
            be.amount = amount;
        });
    }

    public static void foundryChannel(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title("foundry_channel", "Moving Molten Metal with Foundry Channels");
        scene.configureBasePlate(0, 0, 5);
        scene.showBasePlate();
        scene.idle(10);
        BlockPos basin = util.grid().at(3, 1, 1);
        BlockPos lowMold = util.grid().at(2, 1, 1);
        BlockPos sideMold = util.grid().at(1, 2, 2);
        BlockPos channelA = util.grid().at(3, 2, 2); // fed from the tank
        BlockPos channelB = util.grid().at(2, 2, 2);
        BlockPos outletA = util.grid().at(3, 2, 1); // over the basin
        BlockPos outletB = util.grid().at(2, 2, 1); // over the low mold
        BlockPos tankOutlet = util.grid().at(3, 3, 2);
        BlockPos tank = util.grid().at(3, 3, 3);
        int ingot = MaterialShapes.INGOT.q(1);
        int block = MaterialShapes.BLOCK.q(1);
        int stock = block + 4 * ingot; // basin + two molds + what the two channels hold

        scene.world().modifyBlockEntity(basin, BlockEntityFoundryBasin.class, be -> be.inventory.set(0, item("mold_block")));
        scene.world().modifyBlockEntity(lowMold, BlockEntityFoundryMold.class, be -> be.inventory.set(0, item("mold_ingot")));
        scene.world().modifyBlockEntity(sideMold, BlockEntityFoundryMold.class, be -> be.inventory.set(0, item("mold_ingot")));
        tank(scene, tank, stock);

        scene.world().showSection(util.select().layer(1), Direction.DOWN);
        scene.idle(10);
        scene.world().showSection(util.select().layer(2), Direction.DOWN);
        scene.idle(10);
        scene.world().showSection(util.select().layer(3), Direction.DOWN);
        scene.idle(20);

        scene.overlay().showText(90)
                .text("Foundry channels are used to transport molten material from a crucible or storage tank into molds.")
                .pointAt(util.vector().centerOf(channelB))
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(100);
        scene.overlay().showText(110)
                .text("Channels can receive material either by pouring from the top - via an outlet or directly from a crucible - or from the side from other channels.")
                .pointAt(util.vector().centerOf(tankOutlet))
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(60);
        pour(scene, tankOutlet);
        channel(scene, channelA, ingot);
        tank(scene, tank, stock - ingot);
        scene.idle(10);
        stopPour(scene, tankOutlet);
        scene.idle(50);

        scene.overlay().showText(90)
                .text("When transporting materials, channels will prioritize blocks like outlets and shallow molds.")
                .pointAt(util.vector().centerOf(outletA))
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(30);
        for (int i = 1; i <= 20; i++) {
            int filled = block * i / 20;
            pour(scene, outletA);
            if (i % 2 == 1) pour(scene, tankOutlet);
            scene.world().modifyBlockEntity(basin, BlockEntityFoundryBasin.class, be -> {
                be.type = Mats.MAT_GOLD;
                be.amount = filled;
            });
            tank(scene, tank, stock - ingot - filled);
            scene.idle(3);
        }
        stopPour(scene, outletA);
        stopPour(scene, tankOutlet);
        scene.idle(10);

        scene.overlay().showText(90)
                .text("When it cannot supply an outlet or a mold, the material will then flow into a neighboring channel.")
                .pointAt(util.vector().centerOf(channelB))
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(20);
        pour(scene, tankOutlet);
        channel(scene, channelB, ingot);
        tank(scene, tank, 2 * ingot);
        scene.idle(10);
        for (int i = 1; i <= 20; i++) {
            int filled = ingot * i / 20;
            pour(scene, outletB);
            if (i % 2 == 1) pour(scene, tankOutlet);
            mold(scene, lowMold, filled);
            mold(scene, sideMold, filled);
            tank(scene, tank, 2 * ingot - 2 * filled);
            scene.idle(3);
        }
        stopPour(scene, outletB);
        stopPour(scene, tankOutlet);
        scene.idle(40);

        scene.overlay().showText(80)
                .text("Leftover material can be removed by using a shovel.")
                .pointAt(util.vector().centerOf(channelB))
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(20);
        scene.overlay().showControls(util.vector().centerOf(channelB), Pointing.DOWN, 40)
                .rightClick()
                .withItem(new ItemStack(Items.IRON_SHOVEL));
        scene.idle(10);
        channel(scene, channelA, 0);
        channel(scene, channelB, 0);
        scene.idle(60);

        scene.world().modifyBlockEntity(lowMold, BlockEntityFoundryMold.class, be -> {
            be.type = null;
            be.amount = 0;
            be.inventory.set(1, new ItemStack(Items.GOLD_INGOT));
        });
        scene.world().modifyBlockEntity(sideMold, BlockEntityFoundryMold.class, be -> {
            be.type = null;
            be.amount = 0;
            be.inventory.set(1, new ItemStack(Items.GOLD_INGOT));
        });
        scene.world().modifyBlockEntity(basin, BlockEntityFoundryBasin.class, be -> {
            be.type = null;
            be.amount = 0;
            be.inventory.set(1, new ItemStack(Items.GOLD_BLOCK));
        });
        scene.idle(40);
        scene.markAsFinished();
    }

    // ----------------------------------------------------------- mustard willow

    private static void tall(SceneBuilder scene, BlockPos lower, String id) {
        BlockState state = block(id);
        scene.world().setBlock(lower, state.setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.LOWER), false);
        scene.world().setBlock(lower.above(), state.setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.UPPER), false);
    }

    public static void mustardWillow(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title("mustard_willow", "Growing Mustard Willow");
        scene.configureBasePlate(0, 0, 5);
        scene.showBasePlate();
        scene.idle(10);
        BlockPos plant = util.grid().at(2, 2, 2);
        BlockPos soil = util.grid().at(2, 1, 2);
        BlockPos water = util.grid().at(2, 1, 1);

        scene.world().showSection(util.select().layer(1), Direction.DOWN);
        scene.idle(15);
        scene.world().showSection(util.select().position(plant), Direction.DOWN);
        scene.idle(15);

        scene.overlay().showText(80)
                .text("The mustard willow is a plant that allows cadmium metal to be harvested.")
                .pointAt(util.vector().centerOf(plant))
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(90);
        scene.overlay().showText(100)
                .text("Willows can be placed on dirt, grass or even dead/oily dirt, but they require water to grow.")
                .pointAt(util.vector().topOf(soil))
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(50);
        scene.world().setBlock(water, Blocks.AIR.defaultBlockState(), true);
        scene.idle(10);
        scene.world().setBlock(water, Blocks.WATER.defaultBlockState(), false);
        scene.idle(50);

        scene.overlay().showText(90)
                .text("Willows can be fertilized with bone meal or industrial fertilizer. They do not need light to grow.")
                .pointAt(util.vector().centerOf(plant))
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(30);
        scene.overlay().showControls(util.vector().centerOf(plant), Pointing.DOWN, 30)
                .rightClick()
                .withItem(new ItemStack(Items.BONE_MEAL));
        scene.idle(20);
        scene.world().setBlock(plant, block("plant_flower_cd1"), false);
        scene.idle(50);

        scene.overlay().chaseBoundingBoxOutline(PonderPalette.WHITE, plant, new AABB(plant.above()), 90);
        scene.overlay().showText(90)
                .text("After the second stage of growth, they will need an extra block of space above them to grow further.")
                .pointAt(util.vector().centerOf(plant.above()))
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(100);
        tall(scene, plant, "plant_tall_cd2");
        scene.idle(20);
        tall(scene, plant, "plant_tall_cd3");
        scene.idle(20);

        scene.overlay().showText(90)
                .text("After the fourth stage of growth, they require dead or oily dirt below them.")
                .pointAt(util.vector().topOf(soil))
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(100);
        scene.overlay().showText(110)
                .text("This can be done either by manually planting willows on dead/oily dirt, or by having a hydraulic fracking tower nearby which continuously contaminates the ground.")
                .pointAt(util.vector().topOf(soil))
                .placeNearTarget();
        scene.idle(120);
        scene.world().setBlock(soil, block("dirt_oily"), true);
        scene.idle(30);
        tall(scene, plant, "plant_tall_cd4");
        scene.world().setBlock(soil, Blocks.DIRT.defaultBlockState(), true);
        scene.idle(20);

        scene.overlay().showText(100)
                .text("After reaching the final stage, the willow will remove contamination from the ground, reverting the dead/oily dirt back into regular dirt.")
                .pointAt(util.vector().topOf(soil))
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(110);

        scene.overlay().showText(110)
                .text("Now the willow's leaves can be harvested. Breaking the top block will drop a small willow plant, 3-6 leaves and keep the bottom part of the plant intact.")
                .pointAt(util.vector().centerOf(plant.above()))
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(40);
        scene.overlay().showControls(util.vector().centerOf(plant.above()), Pointing.DOWN, 30).leftClick();
        scene.idle(20);
        scene.world().setBlock(plant.above(), Blocks.AIR.defaultBlockState(), true);
        scene.world().setBlock(plant, block("plant_flower_cd0"), false);
        Vec3 drop = util.vector().centerOf(plant.above());
        scene.world().createItemEntity(drop, new Vec3(0.05, 0.2, -0.05), item("plant_flower_cd0"));
        ItemStack leaves = item("plant_item_mustardwillow");
        leaves.setCount(4);
        scene.world().createItemEntity(drop, new Vec3(-0.05, 0.25, 0.05), leaves);
        scene.idle(70);

        scene.overlay().showText(110)
                .text("Soon the plant will start growing again, yielding more leaves if the dirt is replaced with oily dirt. The leaves can be processed into cadmium powder using an ore acidizer.")
                .pointAt(util.vector().topOf(soil))
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(50);
        scene.world().setBlock(soil, block("dirt_oily"), true);
        scene.idle(70);
        scene.overlay().showText(100)
                .text("Harvesting willow leaves can be automated using the automatic buzzsaw, it will only break plants that are ready for harvest.")
                .colored(PonderPalette.BLUE)
                .pointAt(util.vector().centerOf(plant))
                .placeNearTarget();
        scene.idle(110);
        scene.markAsFinished();
    }
}
