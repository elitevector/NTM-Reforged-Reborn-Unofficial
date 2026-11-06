// SPDX-FileCopyrightText: 2026 SecretAgent12
// SPDX-License-Identifier: LGPL-3.0-only
// Additional terms under GPL-3.0 section 7 apply: see NOTICE.md

package com.hbm.integration.ponder;

import com.hbm.blockentity.machine.BlockEntityMachineExcavator;
import com.hbm.blockentity.machine.BlockEntityMachineMiningLaser;
import com.hbm.blockentity.machine.storage.BlockEntityMachineFluidTank;
import com.hbm.blocks.machine.storage.MachineFluidTank;
import com.hbm.inventory.fluid.NTMFluids;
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
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * backport: Ponder storyboards for storage and logistics: the fluid tank, conveyor belts with the
 * conveyor ejector and inserter, the automatic crafting table and the large mining drill. No
 * World-in-a-Jar lesson exists for these blocks; every claim follows DE's code (block entities,
 * blocks, GUIs). The mining laser replaces the Automatic Mining Drill, which DE no longer has. Server logic does not run in Ponder, so belts carry nothing on screen and the
 * texts describe the item flow; visible states (tank fluid type and damage, drill and crusher
 * spin, chute) are set through verified block entity fields. Multiblocks are placed as their core
 * only. The English texts are only Ponder's defaults; the game shows hbm.ponder.&lt;scene&gt;.*.
 */
public final class PonderLogisticsScenes {
    private PonderLogisticsScenes() {}

    public static void register(PonderSceneRegistrationHelper<ResourceLocation> helper) {
        helper.forComponents(Library.id("machine_fluidtank"))
                .addStoryBoard("fluid_tank", PonderLogisticsScenes::fluidTank);
        // belts are laid with the conveyor wand items, so the scene opens from them too
        helper.forComponents(Library.id("conveyor"), Library.id("conveyor_express"), Library.id("conveyor_double"),
                        Library.id("conveyor_wand_regular"), Library.id("conveyor_wand_express"),
                        Library.id("conveyor_wand_double"), Library.id("crane_extractor"), Library.id("crane_inserter"))
                .addStoryBoard("conveyors", PonderLogisticsScenes::conveyors);
        helper.forComponents(Library.id("machine_autocrafter"))
                .addStoryBoard("autocrafter", PonderLogisticsScenes::autocrafter);
        helper.forComponents(Library.id("machine_excavator"))
                .addStoryBoard("excavator", PonderLogisticsScenes::excavator);
        helper.forComponents(Library.id("machine_mining_laser"))
                .addStoryBoard("mining_laser", PonderLogisticsScenes::miningLaser);
    }

    // ---- helpers -------------------------------------------------------------------------------

    private static BlockState block(String id) {
        return BuiltInRegistries.BLOCK.get(Library.id(id)).defaultBlockState();
    }

    private static ItemStack item(String id) {
        return new ItemStack(BuiltInRegistries.ITEM.get(Library.id(id)));
    }

    /**
     * Ponder places the schematic with StructureTemplate#placeInWorld, which reshapes every block;
     * on a client level CableBlock / FluidPipeBlock#updateShape (PhysicalGraph#predictArm) drop arms
     * into air (multiblock cells are air here). This sets the intended state again (SchematicLevel
     * runs no shape updates): only the listed arms. Call before the block is shown.
     */
    private static void rewire(SceneBuilder scene, BlockPos pos, String id, Direction... arms) {
        BlockState state = block(id);
        for (Direction dir : Direction.values())
            state = state.setValue(PipeBlock.PROPERTY_BY_DIRECTION.get(dir), false);
        for (Direction dir : arms)
            state = state.setValue(PipeBlock.PROPERTY_BY_DIRECTION.get(dir), true);
        scene.world().setBlock(pos, state, false);
    }

    /** Conveyor belt (ConveyorBendableBlock): straight, FACING = the way items travel. */
    private static BlockState belt(String id, Direction facing) {
        return block(id).setValue(BlockStateProperties.HORIZONTAL_FACING, facing);
    }

    /** The tank's fluid type as the identifier sets it (MachineFluidTank#useItemOnAtCore). */
    private static void tankType(SceneBuilder scene, BlockPos core, Fluid fluid) {
        scene.world().modifyBlockEntity(core, BlockEntityMachineFluidTank.class,
                be -> be.tank.setTankTypeByIdentifier(fluid));
    }

    private static void tankDamaged(SceneBuilder scene, BlockPos core, boolean damaged) {
        scene.world().modifyBlock(core, s -> s.setValue(MachineFluidTank.DAMAGED, damaged), false);
    }

    // ---- fluid tank ----------------------------------------------------------------------------

    public static void fluidTank(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title("fluid_tank", "Storing Fluids in the Tank");
        scene.configureBasePlate(0, 0, 7);
        scene.scaleSceneView(0.9f);
        { scene.showBasePlate(); scene.idle(10); }
        BlockPos core = util.grid().at(3, 1, 3);
        BlockPos barrel = util.grid().at(2, 1, 0);
        BlockPos duct = util.grid().at(2, 1, 1);
        BlockPos comparator = util.grid().at(4, 1, 1);
        BlockPos lamp = util.grid().at(4, 1, 0);
        // footprint x 1..5, y 1..3, z 2..4: the north face lies at z = 2
        Vec3 front = util.vector().of(3.5, 2.5, 2.0);
        Vec3 top = util.vector().of(3.5, 4.0, 3.0);
        BlockPos[] ports = {
                util.grid().at(2, 1, 2), util.grid().at(4, 1, 2),
                util.grid().at(2, 1, 4), util.grid().at(4, 1, 4)
        };
        rewire(scene, duct, "fluid_pipe", Direction.NORTH, Direction.SOUTH);

        scene.world().showSection(util.select().position(core), Direction.DOWN);
        scene.idle(20);
        scene.overlay().showText(90)
                .text("The Tank stores up to 256,000 mB of a single fluid.")
                .pointAt(front)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(100);

        scene.overlay().showControls(top, Pointing.DOWN, 60).rightClick().withItem(item("fluid_identifier_multi"));
        scene.idle(15);
        tankType(scene, core, NTMFluids.OIL);
        scene.overlay().showText(110)
                .text("Pick a fluid in a Multi Fluid Identifier (sneak-right-click it in the air), then right-click the tank with it. Changing the type empties the tank.")
                .pointAt(front)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(120);

        scene.world().showSection(util.select().position(barrel), Direction.DOWN);
        scene.idle(5);
        scene.world().showSection(util.select().position(duct), Direction.DOWN);
        scene.idle(10);
        for (BlockPos port : ports)
            scene.overlay().chaseBoundingBoxOutline(PonderPalette.GREEN, port, new AABB(port), 190);
        scene.overlay().showText(100)
                .text("Ducts connect only to its four ports: on both long sides of the bottom layer, one block in from each end.")
                .pointAt(util.vector().blockSurface(ports[0], Direction.NORTH))
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(80);
        // the other two ports are on the south side: look from the south-west, then back
        scene.rotateCameraY(-90);
        scene.idle(60);
        scene.rotateCameraY(90);
        scene.idle(40);

        scene.overlay().showControls(top, Pointing.DOWN, 60).rightClick();
        scene.idle(10);
        scene.overlay().showText(110)
                .colored(PonderPalette.BLUE)
                .text("Right-click the tank to open its GUI. The button on the right switches its mode: Input only, Buffer (in+out), Output only or Disabled.")
                .pointAt(front)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(120);
        scene.overlay().showText(100)
                .text("Input only takes fluid from the network and Output only sends it out. Buffer does both, Disabled does neither.")
                .pointAt(util.vector().centerOf(duct))
                .placeNearTarget();
        scene.idle(110);

        scene.world().showSection(util.select().fromTo(4, 1, 0, 4, 1, 1), Direction.DOWN);
        scene.idle(15);
        scene.world().modifyBlock(comparator, s -> s.setValue(BlockStateProperties.POWERED, true), false);
        scene.world().modifyBlock(lamp, s -> s.setValue(BlockStateProperties.LIT, true), false);
        scene.overlay().showText(90)
                .text("A comparator facing away from one of the port blocks reads how full the tank is.")
                .pointAt(util.vector().centerOf(comparator))
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(100);

        // a highly corrosive fluid (FT_Corrosive rating > 50) breaks it on the next server tick
        scene.overlay().showControls(top, Pointing.DOWN, 40).rightClick().withItem(item("fluid_identifier_multi"));
        scene.idle(15);
        tankType(scene, core, NTMFluids.NITRIC_ACID);
        scene.idle(15);
        tankDamaged(scene, core, true);
        tankType(scene, core, NTMFluids.NITRIC_ACID); // in case the state change replaced the block entity
        scene.overlay().showText(110)
                .colored(PonderPalette.RED)
                .text("Highly corrosive fluids such as Nitric Acid eat through the tank, and antimatter blows it up. A broken tank leaks its contents and cannot be used.")
                .pointAt(front)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(120);

        scene.overlay().showControls(top, Pointing.DOWN, 50).rightClick().withItem(item("blowtorch"));
        scene.idle(15);
        tankDamaged(scene, core, false);
        tankType(scene, core, NTMFluids.OIL);
        scene.overlay().showText(110)
                .colored(PonderPalette.GREEN)
                .text("Repair it with a Blowtorch and 6 Steel Plates, but only once the corrosive fluid is gone, or it breaks again.")
                .pointAt(front)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(120);
        scene.overlay().showText(80)
                .colored(PonderPalette.BLUE)
                .text("Need more room? The Big-Ass Tank holds 16,000,000 mB.")
                .pointAt(top)
                .placeNearTarget();
        scene.idle(90);
        scene.markAsFinished();
    }

    // ---- conveyor belts, ejector and inserter -------------------------------------------------

    public static void conveyors(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title("conveyors", "Moving Items on Conveyor Belts");
        scene.configureBasePlate(0, 0, 7);
        scene.showBasePlate();
        scene.idle(0xa);
        BlockPos source = util.grid().at(0, 1, 3);
        BlockPos ejector = util.grid().at(1, 1, 3);
        BlockPos middle = util.grid().at(3, 1, 3);
        BlockPos inserter = util.grid().at(5, 1, 3);
        BlockPos target = util.grid().at(6, 1, 3);
        BlockPos lever = util.grid().at(1, 2, 3);

        scene.world().showSection(util.select().fromTo(2, 1, 3, 4, 1, 3), Direction.DOWN);
        scene.idle(20);
        scene.overlay().showText(90)
                .text("Conveyor Belts carry items in the direction they point. Items dropped onto a belt start riding it.")
                .pointAt(util.vector().topOf(middle))
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(100);

        scene.overlay().showControls(util.vector().topOf(middle), Pointing.DOWN, 60).rightClick()
                .withItem(item("conveyor_wand_regular"));
        scene.idle(10);
        scene.overlay().showText(110)
                .text("Lay belts with the Conveyor Belt item: click two points to build a whole run, or sneak-click to place a single belt facing the way you look.")
                .pointAt(util.vector().topOf(middle))
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(120);

        // ConveyorBlockBase#onScrew: a plain click turns FACING clockwise, four clicks bring it back
        scene.overlay().showControls(util.vector().topOf(middle), Pointing.DOWN, 40).rightClick()
                .withItem(item("screwdriver"));
        scene.idle(10);
        scene.world().setBlock(middle, belt("conveyor", Direction.SOUTH), false);
        scene.overlay().showText(110)
                .text("Right-click a belt with a Screwdriver to turn it clockwise. Sneak-right-click bends it into a left or right curve.")
                .pointAt(util.vector().topOf(middle))
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(60);
        for (Direction dir : new Direction[] {Direction.WEST, Direction.NORTH, Direction.EAST}) {
            scene.overlay().showControls(util.vector().topOf(middle), Pointing.DOWN, 12).rightClick()
                    .withItem(item("screwdriver"));
            scene.idle(6);
            scene.world().setBlock(middle, belt("conveyor", dir), false);
            scene.idle(14);
        }
        scene.idle(10);

        scene.world().showSection(util.select().position(source), Direction.DOWN);
        scene.idle(5);
        scene.world().showSection(util.select().position(ejector), Direction.DOWN);
        scene.idle(15);
        scene.overlay().showControls(util.vector().topOf(ejector), Pointing.DOWN, 70).withItem(item("upgrade_ejector_1"));
        scene.overlay().showText(110)
                .text("The Conveyor Ejector takes items out of the container behind it and puts them on the belt. Upgrades make it faster and let it move whole stacks.")
                .pointAt(util.vector().blockSurface(ejector, Direction.NORTH))
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(120);

        scene.world().showSection(util.select().position(inserter), Direction.DOWN);
        scene.idle(5);
        scene.world().showSection(util.select().position(target), Direction.DOWN);
        scene.idle(15);
        scene.overlay().showText(110)
                .text("At the end of the line, a Conveyor Inserter puts the items into the container or machine behind it. Whatever does not fit waits in its own inventory.")
                .pointAt(util.vector().blockSurface(inserter, Direction.NORTH))
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(120);
        scene.overlay().showText(100)
                .colored(PonderPalette.RED)
                .text("When those are full too, it destroys the overflow by default. Turn \"Destroy overflow\" off in its GUI to drop the items instead.")
                .pointAt(util.vector().blockSurface(inserter, Direction.NORTH))
                .placeNearTarget();
        scene.idle(110);

        scene.overlay().showControls(util.vector().topOf(inserter), Pointing.DOWN, 60).rightClick()
                .withItem(item("screwdriver"));
        scene.idle(10);
        scene.overlay().showText(110)
                .text("Place both while looking at the container. With a Screwdriver, right-click a face to make it the belt side, sneak-right-click to make it the container side.")
                .pointAt(util.vector().topOf(inserter))
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(120);

        scene.world().showSection(util.select().position(lever), Direction.DOWN);
        scene.idle(15);
        scene.world().toggleRedstonePower(util.select().position(lever));
        scene.effects().indicateRedstone(lever);
        scene.overlay().showText(90)
                .text("A redstone signal stops both: the ejector takes nothing, the inserter keeps items in its slots.")
                .pointAt(util.vector().centerOf(lever))
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(100);
        scene.world().toggleRedstonePower(util.select().position(lever));
        scene.idle(10);

        for (int x = 2; x <= 4; x++)
            scene.world().setBlock(util.grid().at(x, 1, 3), belt("conveyor_express", Direction.EAST), true);
        scene.idle(10);
        scene.overlay().showText(90)
                .colored(PonderPalette.BLUE)
                .text("The Express Conveyor Belt moves items 3 times as fast. The Double-Lane belt carries two lanes side by side.")
                .pointAt(util.vector().topOf(middle))
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(50);
        for (int x = 2; x <= 4; x++)
            scene.world().setBlock(util.grid().at(x, 1, 3), belt("conveyor_double", Direction.EAST), true);
        scene.idle(60);
        scene.markAsFinished();
    }

    // ---- automatic crafting table --------------------------------------------------------------

    public static void autocrafter(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title("autocrafter", "Crafting Automatically");
        scene.configureBasePlate(0, 0, 5);
        scene.showBasePlate();
        scene.idle(10);
        BlockPos table = util.grid().at(2, 2, 2);
        BlockPos hopperIn = util.grid().at(2, 3, 2);
        BlockPos cableIn = util.grid().at(1, 2, 2);
        Vec3 front = util.vector().blockSurface(table, Direction.NORTH);
        rewire(scene, cableIn, "cable", Direction.EAST, Direction.WEST);
        rewire(scene, util.grid().at(0, 2, 2), "cable", Direction.EAST, Direction.DOWN);
        rewire(scene, util.grid().at(0, 1, 2), "cable", Direction.UP);

        scene.world().showSection(util.select().fromTo(2, 1, 2, 3, 1, 2), Direction.DOWN);
        scene.idle(5);
        scene.world().showSection(util.select().position(table), Direction.DOWN);
        scene.idle(20);
        scene.overlay().showText(80)
                .text("The Automatic Crafting Table crafts any crafting table recipe by itself.")
                .pointAt(front)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(90);

        scene.overlay().showControls(util.vector().topOf(table), Pointing.DOWN, 60).rightClick()
                .withItem(new ItemStack(Items.OAK_PLANKS));
        scene.idle(10);
        scene.overlay().showText(110)
                .text("Right-click it and click the 3x3 template grid with items to lay out the recipe. The items are only copied, not used up.")
                .pointAt(front)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(120);
        scene.overlay().showText(90)
                .text("If several recipes fit the template, right-click the result slot to switch between them.")
                .pointAt(front)
                .placeNearTarget();
        scene.idle(103);
        scene.overlay().showText(100)
                .text("Right-click a template slot to choose how it matches ingredients: the exact item, any variant of it, or any item from a matching group.")
                .pointAt(front)
                .placeNearTarget();
        scene.idle(110);

        scene.world().showSection(util.select().position(hopperIn), Direction.DOWN);
        scene.idle(15);
        scene.overlay().showText(110)
                .text("Ingredients go into the 9 slots below the template, up to 4 per slot and only where they match it. Hoppers and inserters can fill it from any side.")
                .pointAt(util.vector().centerOf(hopperIn))
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(120);

        scene.world().showSection(util.select().fromTo(0, 1, 2, 1, 2, 2), Direction.EAST);
        scene.idle(15);
        scene.overlay().showText(90)
                .text("Every craft uses 100 HE, so connect a cable.")
                .pointAt(util.vector().centerOf(cableIn))
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(100);

        // the hopper below hands the product to a chest on the east: look from the north-east
        scene.rotateCameraY(90);
        scene.idle(20);
        scene.overlay().showText(100)
                .colored(PonderPalette.GREEN)
                .text("The product lands in the output slot. Pull it out from any side, for example with a hopper below.")
                .pointAt(util.vector().centerOf(util.grid().at(2, 1, 2)))
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(110);
        scene.rotateCameraY(-90);
        scene.idle(20);
        scene.overlay().showText(100)
                .colored(PonderPalette.BLUE)
                .text("It has no redstone control: it keeps crafting whenever it has power, ingredients and room in the output.")
                .pointAt(front)
                .placeNearTarget();
        scene.idle(110);
        scene.markAsFinished();
    }

    // ---- large mining drill --------------------------------------------------------------------

    public static void excavator(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title("excavator", "Digging with the Large Mining Drill");
        scene.configureBasePlate(0, 0, 9);
        scene.scaleSceneView(0.6f);
        scene.setSceneOffsetY(-1f);
        scene.showBasePlate();
        scene.idle(10);
        BlockPos core = util.grid().at(4, 4, 4);
        BlockPos chest = util.grid().at(4, 1, 0);
        BlockPos cableTop = util.grid().at(0, 5, 4);
        // footprint x 1..7, y 1..7, z 1..7: the north (front) face lies at z = 1
        Vec3 front = util.vector().of(4.5, 4.5, 1.0);
        Vec3 top = util.vector().of(4.5, 8.0, 4.5);
        BlockPos westPort = util.grid().at(1, 5, 4);
        BlockPos frontPort = util.grid().at(3, 5, 1);
        rewire(scene, cableTop, "cable", Direction.EAST, Direction.DOWN);
        for (int y = 2; y <= 4; y++)
            rewire(scene, util.grid().at(0, y, 4), "cable", Direction.UP, Direction.DOWN);
        rewire(scene, util.grid().at(0, 1, 4), "cable", Direction.UP);

        scene.world().showSection(util.select().position(core), Direction.DOWN);
        scene.idle(20);
        scene.overlay().showText(100)
                .text("The Large Mining Drill digs a shaft straight down beneath it, until it hits Depth Rock or the bottom of the world.")
                .pointAt(front)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(110);

        scene.overlay().showControls(top, Pointing.DOWN, 60).rightClick().withItem(item("drillbit_steel"));
        scene.idle(10);
        scene.overlay().showText(110)
                .text("Put a drill bit into its GUI. Better bits drill faster and reach higher-tier bedrock ores; some also allow Fortune, Silk Touch or the vein miner.")
                .pointAt(front)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(120);

        scene.world().showSection(util.select().fromTo(0, 1, 4, 0, 5, 4), Direction.EAST);
        scene.idle(15);
        scene.overlay().chaseBoundingBoxOutline(PonderPalette.GREEN, westPort, new AABB(westPort), 110);
        scene.overlay().showText(110)
                .text("It needs 10,000 HE per tick. Cables connect to its ports just above half its height: one on the left and right sides and two on the front.")
                .pointAt(util.vector().blockSurface(westPort, Direction.WEST))
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(120);

        scene.overlay().showControls(top, Pointing.DOWN, 60).rightClick();
        scene.idle(10);
        // operational drives the drill spin in BlockEntityMachineExcavator#tickClient
        scene.world().modifyBlockEntity(core, BlockEntityMachineExcavator.class, be -> be.operational = true);
        scene.overlay().showText(110)
                .colored(PonderPalette.BLUE)
                .text("The switches in its GUI start the drill and turn on the crusher, walling, vein miner and silk touch.")
                .pointAt(front)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(120);

        scene.world().showSection(util.select().position(chest), Direction.DOWN);
        scene.idle(15);
        // chuteTimer > 0 shows the stream in the chute (RenderExcavator); only the server counts it down
        scene.world().modifyBlockEntity(core, BlockEntityMachineExcavator.class, be -> be.chuteTimer = 40);
        scene.overlay().showText(110)
                .colored(PonderPalette.GREEN)
                .text("Mined blocks drop down the chute on the front into a container or onto a conveyor belt at its foot. Up to 9 stacks wait inside if there is none.")
                .pointAt(util.vector().topOf(chest))
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(120);

        scene.world().modifyBlockEntity(core, BlockEntityMachineExcavator.class, be -> be.enableCrusher = true);
        scene.idle(10);
        scene.overlay().showText(90)
                .text("The crusher runs the mined blocks through Shredder recipes before they leave.")
                .pointAt(front)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(100);
        scene.overlay().showText(100)
                .text("Walling lines the shaft with Sand Bags where it is open. Liquids next to the shaft are walled off even without it.")
                .pointAt(front)
                .placeNearTarget();
        scene.idle(110);

        scene.overlay().showControls(top, Pointing.DOWN, 60).withItem(item("upgrade_effect_1"));
        scene.idle(10);
        scene.overlay().showText(110)
                .text("Upgrades: Speed (it also raises the power draw), Power Saving, and Effectiveness, which widens the shaft.")
                .pointAt(front)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(120);

        scene.overlay().chaseBoundingBoxOutline(PonderPalette.INPUT, frontPort, new AABB(frontPort), 100);
        scene.overlay().showText(100)
                .text("Mining bedrock ores may need a fluid, depending on the ore: water, Sulfuric Acid or Solvent. Set it with a Fluid Identifier in the GUI and pipe it into the same ports.")
                .pointAt(util.vector().blockSurface(frontPort, Direction.NORTH))
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(110);
        scene.markAsFinished();
    }

    // ---- mining laser --------------------------------------------------------------------------

    /**
     * Points the laser at a block: RenderLaserMiner draws the head and, while beam is set, the beam
     * from the synced fields beam / targetX..Z / lastTargetX..Z (interpolated between the two, so
     * both are set to the same block to avoid flicker).
     */
    private static void laserAt(SceneBuilder scene, BlockPos core, BlockPos target, boolean beam) {
        scene.world().modifyBlockEntity(core, BlockEntityMachineMiningLaser.class, be -> {
            be.targetX = be.lastTargetX = target.getX();
            be.targetY = be.lastTargetY = target.getY();
            be.targetZ = be.lastTargetZ = target.getZ();
            be.beam = beam;
        });
    }

    public static void miningLaser(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title("mining_laser", "Mining with the Mining Laser");
        scene.configureBasePlate(0, 0, 7);
        scene.scaleSceneView(0.55f);
        scene.setSceneOffsetY(-1f);
        scene.showBasePlate();
        scene.idle(10);
        // the laser hangs 4 empty layers above the ore layer (y = 1): BlockEntityMachineMiningLaser#scan
        // steps down through empty layers, so in game it would reach that layer the same way
        BlockPos core = util.grid().at(3, 7, 3);
        BlockPos chest = util.grid().at(3, 7, 1);
        BlockPos cableTop = util.grid().at(3, 9, 3);
        // footprint x 2..4, y 6..8, z 2..4: north face at z = 2, top at y = 9
        Vec3 front = util.vector().of(3.5, 7.5, 2.0);
        Vec3 top = util.vector().of(3.5, 9.0, 3.5);
        rewire(scene, cableTop, "cable", Direction.DOWN, Direction.SOUTH);
        rewire(scene, util.grid().at(3, 9, 4), "cable", Direction.NORTH, Direction.SOUTH);
        rewire(scene, util.grid().at(3, 9, 5), "cable", Direction.NORTH, Direction.DOWN);
        for (int y = 2; y <= 8; y++)
            rewire(scene, util.grid().at(3, y, 5), "cable", Direction.UP, Direction.DOWN);
        rewire(scene, util.grid().at(3, 1, 5), "cable", Direction.UP);
        laserAt(scene, core, util.grid().at(3, 1, 3), false);

        scene.world().showSection(util.select().fromTo(2, 1, 2, 4, 1, 4), Direction.UP);
        scene.idle(10);
        scene.world().showSection(util.select().position(core), Direction.DOWN);
        scene.idle(20);
        scene.overlay().showText(100)
                .text("The Mining Laser mines the ground beneath it layer by layer, all the way down to the bottom of the world. Bedrock is skipped.")
                .pointAt(front)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(110);

        scene.world().showSection(util.select().fromTo(3, 1, 5, 3, 9, 5), Direction.DOWN);
        scene.world().showSection(util.select().fromTo(3, 9, 3, 3, 9, 4), Direction.DOWN);
        scene.idle(15);
        scene.overlay().showText(100)
                .text("Power goes in only through the top. Each operation costs 10,000 HE.")
                .pointAt(util.vector().centerOf(cableTop))
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(110);

        scene.overlay().showControls(top, Pointing.DOWN, 60).rightClick();
        scene.idle(10);
        scene.overlay().showText(100)
                .colored(PonderPalette.BLUE)
                .text("Right-click it and press the button in its GUI to switch it on. A redstone signal at the middle block of any side pauses it.")
                .pointAt(front)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(110);

        // scan order of BlockEntityMachineMiningLaser#scan: x outer, z inner, the first breakable block
        scene.overlay().showText(110)
                .text("Without upgrades it mines a 3x3 area under its centre. The beam burns through one block at a time; harder blocks take longer.")
                .pointAt(util.vector().topOf(util.grid().at(2, 1, 4)))
                .placeNearTarget()
                .attachKeyFrame();
        for (int x = 2; x <= 4; x++)
            for (int z = 2; z <= 4; z++) {
                BlockPos target = util.grid().at(x, 1, z);
                laserAt(scene, core, target, true);
                scene.idle(9);
                scene.world().setBlock(target, Blocks.AIR.defaultBlockState(), true);
                scene.idle(3);
            }
        laserAt(scene, core, util.grid().at(4, 1, 4), false);
        scene.idle(15);

        scene.overlay().showText(90)
                .text("Liquids in its way are removed, and any liquid next to a mined block is walled off with Sand Bags.")
                .pointAt(util.vector().centerOf(util.grid().at(3, 1, 3)))
                .placeNearTarget();
        scene.idle(100);

        scene.world().showSection(util.select().fromTo(3, 1, 1, 3, 7, 1), Direction.DOWN);
        scene.idle(15);
        scene.overlay().showText(110)
                .colored(PonderPalette.GREEN)
                .text("It collects the drops inside and pushes them into containers placed against the middle of any side. They can also be pulled out from any side.")
                .pointAt(util.vector().blockSurface(chest, Direction.NORTH))
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(120);

        scene.overlay().showControls(top, Pointing.DOWN, 60).withItem(item("upgrade_effect_1"));
        scene.idle(10);
        scene.overlay().showText(120)
                .text("It takes Effectiveness (a wider area), Speed (faster, but more power), Power Saving, Overdrive (several operations at once) and Fortune upgrades.")
                .pointAt(front)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(130);

        scene.overlay().showControls(top, Pointing.DOWN, 60).withItem(item("upgrade_smelter"));
        scene.idle(10);
        scene.overlay().showText(110)
                .text("Smelter, Shredder, Centrifuge or Crystallizer upgrades process each mined block right away. The Scrap Destroyer deletes stone, dirt, gravel and similar junk.")
                .pointAt(front)
                .placeNearTarget();
        scene.idle(120);
        scene.markAsFinished();
    }
}
