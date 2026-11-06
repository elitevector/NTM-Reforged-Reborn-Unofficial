// SPDX-FileCopyrightText: 2026 SecretAgent12
// SPDX-License-Identifier: LGPL-3.0-only
// Additional terms under GPL-3.0 section 7 apply: see NOTICE.md

package com.hbm.integration.ponder;

import com.hbm.blockentity.machine.oil.BlockEntityMachineGasFlare;
import com.hbm.blockentity.machine.oil.BlockEntityMachinePumpjack;
import com.hbm.blocks.machine.MachineRefinery;
import com.hbm.blocks.network.CableBlock;
import com.hbm.blocks.network.FluidPipeBlock;
import com.hbm.blocks.network.FluidPipeBlockItem;
import com.hbm.inventory.fluid.NTMFluids;
import com.hbm.items.ModDataComponents;
import com.hbm.items.ModItems;
import com.hbm.items.machine.FluidIdentifierData;
import com.hbm.lib.Library;
import net.createmod.catnip.math.Pointing;
import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.registration.PonderSceneRegistrationHelper;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.createmod.ponder.api.scene.Selection;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * backport: Ponder storyboards for oil extraction and processing: the Oil Derrick, the Pumpjack, the
 * Oil Refinery, the Fractioning Tower and the Flare Stack. Bob has no World-in-a-Jar lesson for them,
 * so every text follows DE's code (BlockEntityOilDrillBase and its two subclasses with MachineData's
 * defaults, BlockEntityMachineRefinery, BlockEntityMachineFractionTower, BlockEntityMachineGasFlare);
 * the numbers match Bob's 1.7.10 tile entities. Multiblocks are placed as their core only (the core
 * renders the whole model); footprints and ports come from hbm/multiblock_layouts.nbt and are kept
 * clear in the schematics. Duct fluid types are not visible in Ponder (the tint comes from the real
 * level), so the texts name them. The English texts are only Ponder's defaults; the game shows
 * hbm.ponder.&lt;scene&gt;.header / .text_N.
 */
public final class PonderOilScenes {
    private PonderOilScenes() {}

    public static void register(PonderSceneRegistrationHelper<ResourceLocation> helper) {
        helper.forComponents(Library.id("machine_well"), Library.id("ore_oil"))
                .addStoryBoard("oil_derrick", PonderOilScenes::oilDerrick);
        helper.forComponents(Library.id("machine_pumpjack"))
                .addStoryBoard("pumpjack", PonderOilScenes::pumpjack);
        helper.forComponents(Library.id("machine_refinery"))
                .addStoryBoard("oil_refinery", PonderOilScenes::oilRefinery);
        helper.forComponents(Library.id("machine_fraction_tower"), Library.id("fraction_spacer"))
                .addStoryBoard("fraction_tower", PonderOilScenes::fractionTower);
        helper.forComponents(Library.id("machine_flare"))
                .addStoryBoard("flare_stack", PonderOilScenes::flareStack);
    }

    // ---- helpers -------------------------------------------------------------------------------

    private static BlockState block(String id) {
        return BuiltInRegistries.BLOCK.get(Library.id(id)).defaultBlockState();
    }

    private static ItemStack item(String id) {
        return new ItemStack(BuiltInRegistries.ITEM.get(Library.id(id)));
    }

    private static BooleanProperty cableArm(Direction dir) {
        return switch (dir) {
            case NORTH -> CableBlock.NORTH;
            case EAST -> CableBlock.EAST;
            case SOUTH -> CableBlock.SOUTH;
            case WEST -> CableBlock.WEST;
            case UP -> CableBlock.UP;
            case DOWN -> CableBlock.DOWN;
        };
    }

    private static BooleanProperty ductArm(Direction dir) {
        return switch (dir) {
            case NORTH -> FluidPipeBlock.NORTH;
            case EAST -> FluidPipeBlock.EAST;
            case SOUTH -> FluidPipeBlock.SOUTH;
            case WEST -> FluidPipeBlock.WEST;
            case UP -> FluidPipeBlock.UP;
            case DOWN -> FluidPipeBlock.DOWN;
        };
    }

    /** Red copper cable with arms only towards the given sides. */
    private static BlockState cable(Direction... arms) {
        BlockState state = block("cable");
        for (Direction dir : Direction.values()) state = state.setValue(cableArm(dir), false);
        for (Direction dir : arms) state = state.setValue(cableArm(dir), true);
        return state;
    }

    /** Universal fluid duct with arms only towards the given sides. */
    private static BlockState duct(Direction... arms) {
        BlockState state = block("fluid_pipe");
        for (Direction dir : Direction.values()) state = state.setValue(ductArm(dir), false);
        for (Direction dir : arms) state = state.setValue(ductArm(dir), true);
        return state;
    }

    /**
     * Loading the schematic reshapes every placed block: on a client level CableBlock / FluidPipeBlock
     * #updateShape goes through PhysicalGraph#predictArm, which drops arms into air (a multiblock's cells
     * are air here, only the core is placed) or adds arms the client guesses. world().setBlock stores the
     * state without shape updates, so each scene re-sets its cables and ducts before showing them.
     */
    private static void rewireCable(SceneBuilder scene, BlockPos pos, Direction... arms) {
        scene.world().setBlock(pos, cable(arms), false);
    }

    private static void rewireDuct(SceneBuilder scene, BlockPos pos, Direction... arms) {
        scene.world().setBlock(pos, duct(arms), false);
    }

    private static ItemStack identifier(Fluid primary) {
        ItemStack stack = new ItemStack(ModItems.FLUID_IDENTIFIER.get());
        stack.set(ModDataComponents.FLUID_IDENTIFIER.get(), new FluidIdentifierData(primary, primary));
        return stack;
    }

    private static ItemStack typedDuct(Fluid fluid) {
        Item duct = block("fluid_pipe").getBlock().asItem();
        return duct instanceof FluidPipeBlockItem pipe ? pipe.of(fluid) : new ItemStack(duct);
    }

    private static void outline(SceneBuilder scene, PonderPalette color, BlockPos pos, int ticks) {
        scene.overlay().chaseBoundingBoxOutline(color, pos, new AABB(pos), ticks);
    }

    // Camera: Ponder's default view shows the north and west faces; rotateCameraY(-90) turns it to the
    // south-west, +90 to the north-east, +45 looks straight at the north side.

    // ---- Oil Derrick -----------------------------------------------------------------------------

    public static void oilDerrick(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title("oil_derrick", "Pumping Oil with the Oil Derrick");
        scene.configureBasePlate(0, 0, 7);
        scene.scaleSceneView(0.42f); // 3 layers of ground + the derrick, texts at its upper half in view
        scene.setSceneOffsetY(-2f);
        BlockPos core = util.grid().at(3, 4, 3);
        BlockPos cableEnd = util.grid().at(2, 4, 3);
        BlockPos oilDuct = util.grid().at(3, 4, 1);
        BlockPos gasDuct = util.grid().at(5, 4, 3);
        BlockPos deposit = util.grid().at(3, 1, 3);
        Vec3 body = util.vector().of(3.5, 7.0, 2.0);
        // MachineOilWell's bottom layer has cells only at the corners; the ports are the core's four
        // horizontal faces, so (2,4,3) (3,4,2) (4,4,3) touch the core
        for (int x = 0; x <= 2; x++) rewireCable(scene, util.grid().at(x, 4, 3), Direction.EAST, Direction.WEST);
        for (int z = 0; z <= 2; z++) rewireDuct(scene, util.grid().at(3, 4, z), Direction.NORTH, Direction.SOUTH);
        for (int x = 4; x <= 6; x++) rewireDuct(scene, util.grid().at(x, 4, 3), Direction.EAST, Direction.WEST);
        Selection cut = util.select().fromTo(0, 1, 0, 6, 3, 2); // ground in front of the drill column

        { scene.showBasePlate(); scene.idle(10); }
        scene.world().showSection(util.select().fromTo(0, 1, 0, 6, 3, 6), Direction.UP);
        scene.idle(15);
        scene.world().showSection(util.select().position(core), Direction.DOWN);
        scene.idle(20);
        scene.overlay().showText(100)
                .text("The Oil Derrick drills down to underground Oil Deposits and pumps up Crude Oil and Natural Gas. Place it right above the oil.")
                .pointAt(body)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(110);

        scene.world().showSection(util.select().fromTo(0, 4, 3, 2, 4, 3), Direction.EAST);
        scene.idle(15);
        scene.overlay().showText(100)
                .text("It needs 100 HE per tick. Cables and ducts connect to its middle block, through the gaps in the middle of each side of its base.")
                .pointAt(util.vector().centerOf(cableEnd))
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(110);

        // cut-away: BlockEntityOilDrillBase#tryDrill turns each block under the core into hbm:oil_pipe
        scene.world().hideSection(cut, Direction.NORTH);
        scene.idle(20);
        scene.overlay().showText(110)
                .text("Once powered, it drills straight down: every 50 ticks the next block below becomes an extraction pipe, until the drill reaches oil.")
                .pointAt(util.vector().blockSurface(util.grid().at(3, 3, 3), Direction.NORTH))
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(20);
        scene.world().setBlock(util.grid().at(3, 3, 3), block("oil_pipe"), true);
        scene.idle(30);
        scene.world().setBlock(util.grid().at(3, 2, 3), block("oil_pipe"), true);
        scene.idle(70);

        scene.overlay().showText(100)
                .colored(PonderPalette.BLUE)
                .text("Each pump from a deposit gives 500 mB of Crude Oil and 100 to 500 mB of Natural Gas.")
                .pointAt(util.vector().blockSurface(deposit, Direction.NORTH))
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(110);

        // BlockEntityMachineOilWell#onSuck: 5% chance to turn the deposit into ore_oil_empty;
        // BlockEntityOilDrillBase#suckRec then walks through empty deposits (64 steps) to a full one
        scene.world().setBlock(deposit, block("ore_oil_empty"), true);
        scene.idle(10);
        scene.overlay().showText(110)
                .text("Every pump has a 5%% chance to empty the deposit. The derrick then searches through connected empty deposits, up to 64 blocks deep, for the next full one.")
                .pointAt(util.vector().blockSurface(util.grid().at(2, 1, 3), Direction.NORTH))
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(120);

        scene.world().showSection(cut, Direction.SOUTH);
        scene.idle(20);
        scene.world().showSection(util.select().fromTo(3, 4, 0, 3, 4, 2), Direction.SOUTH);
        scene.idle(10);
        scene.world().showSection(util.select().fromTo(4, 4, 3, 6, 4, 3), Direction.WEST);
        scene.idle(10);
        // the gas duct leaves to the east: look from the north-east
        scene.rotateCameraY(90);
        scene.idle(25);
        scene.overlay().showControls(util.vector().centerOf(oilDuct), Pointing.DOWN, 50).withItem(typedDuct(NTMFluids.OIL));
        scene.overlay().showControls(util.vector().centerOf(gasDuct), Pointing.DOWN, 50).withItem(typedDuct(NTMFluids.GAS));
        scene.idle(10);
        scene.overlay().showText(110)
                .text("Oil and gas leave through the same ports. Use one duct set to Crude Oil and another set to Natural Gas.")
                .pointAt(util.vector().centerOf(oilDuct))
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(120);

        scene.overlay().showText(100)
                .colored(PonderPalette.RED)
                .text("It stops as soon as either of its tanks is full. Keep the gas flowing too, or burn it off in a Flare Stack.")
                .pointAt(util.vector().centerOf(gasDuct))
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(110);

        scene.rotateCameraY(-90);
        scene.idle(25);
        scene.overlay().showControls(util.vector().of(3.5, 9.0, 2.0), Pointing.LEFT, 70).rightClick()
                .withItem(item("upgrade_afterburn_1"));
        scene.idle(10);
        scene.overlay().showText(110)
                .colored(PonderPalette.BLUE)
                .text("Its three upgrade slots take Speed, Power Saving, Overdrive and Afterburner upgrades, up to level 3. The Afterburner burns some of the gas to power the derrick.")
                .pointAt(body)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(120);

        scene.overlay().showText(90)
                .colored(PonderPalette.RED)
                .text("Careful: an explosion hitting a derrick with oil or gas inside sets off a much bigger blast.")
                .pointAt(body)
                .placeNearTarget();
        scene.idle(100);
        scene.markAsFinished();
    }

    // ---- Pumpjack --------------------------------------------------------------------------------

    public static void pumpjack(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title("pumpjack", "Pumping Oil with the Pumpjack");
        scene.configureBasePlate(0, 0, 9);
        scene.scaleSceneView(0.6f); // 3 layers of ground + the pumpjack
        scene.setSceneOffsetY(-1f);
        BlockPos core = util.grid().at(7, 4, 4);
        // MachinePumpjack, facing north: the base runs from x 1 to x 7, the ports are on the long sides
        BlockPos[] ports = {
                util.grid().at(5, 4, 3), util.grid().at(3, 4, 3),
                util.grid().at(5, 4, 5), util.grid().at(3, 4, 5)
        };
        BlockPos cable = util.grid().at(5, 4, 1);
        BlockPos oilDuct = util.grid().at(3, 4, 1);
        BlockPos gasDuct = util.grid().at(3, 4, 7);
        Vec3 body = util.vector().of(4.5, 6.0, 4.0);
        for (int z = 0; z <= 2; z++) {
            rewireCable(scene, util.grid().at(5, 4, z), Direction.NORTH, Direction.SOUTH);
            rewireDuct(scene, util.grid().at(3, 4, z), Direction.NORTH, Direction.SOUTH);
            rewireDuct(scene, util.grid().at(3, 4, z + 6), Direction.NORTH, Direction.SOUTH);
        }
        Selection cut = util.select().fromTo(0, 1, 0, 8, 3, 3); // ground in front of the drill column

        scene.showBasePlate();
        scene.idle(0xA);
        scene.world().showSection(util.select().fromTo(0, 1, 0, 8, 3, 8), Direction.UP);
        scene.idle(15);
        scene.world().showSection(util.select().position(core), Direction.DOWN);
        scene.idle(15);
        // BlockEntityMachinePumpjack#tickClient turns the rotor by speed while indicator == 0;
        // the server sends 5 without upgrades (#writeDrillState)
        scene.world().modifyBlockEntity(core, BlockEntityMachinePumpjack.class, be -> be.speed = 5f);
        scene.idle(10);
        // cut-away as in the derrick scene, only for the picture: the drill column under the core
        scene.world().hideSection(cut, Direction.NORTH);
        scene.idle(15);
        scene.overlay().showText(110)
                .text("The Pumpjack works like the Oil Derrick: placed above oil and powered, it drills down under this end and pumps up Crude Oil and Natural Gas.")
                .pointAt(util.vector().blockSurface(util.grid().at(7, 3, 4), Direction.NORTH))
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(15);
        scene.world().setBlock(util.grid().at(7, 3, 4), block("oil_pipe"), true);
        scene.idle(25);
        scene.world().setBlock(util.grid().at(7, 2, 4), block("oil_pipe"), true);
        scene.idle(80);
        scene.world().showSection(cut, Direction.SOUTH);
        scene.idle(20);

        scene.overlay().showText(110)
                .colored(PonderPalette.BLUE)
                .text("It is faster: every 25 ticks it pumps 750 mB of Crude Oil and 50 to 250 mB of Natural Gas, three times as much oil per tick as the derrick.")
                .pointAt(body)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(120);

        for (BlockPos port : ports) outline(scene, PonderPalette.GREEN, port, 110);
        scene.idle(10);
        scene.world().showSection(util.select().fromTo(5, 4, 0, 5, 4, 2), Direction.SOUTH);
        scene.idle(15);
        scene.overlay().showText(100)
                .text("Cables and ducts connect to four ports, two on each long side of its base. It draws 200 HE per tick.")
                .pointAt(util.vector().centerOf(cable))
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(110);

        scene.world().showSection(util.select().fromTo(3, 4, 0, 3, 4, 2), Direction.SOUTH);
        scene.idle(10);
        scene.world().showSection(util.select().fromTo(3, 4, 6, 3, 4, 8), Direction.NORTH);
        scene.idle(10);
        // the gas duct is on the far (south) side: look from the south-west
        scene.rotateCameraY(-90);
        scene.idle(25);
        scene.overlay().showControls(util.vector().centerOf(oilDuct), Pointing.DOWN, 50).withItem(typedDuct(NTMFluids.OIL));
        scene.overlay().showControls(util.vector().centerOf(gasDuct), Pointing.DOWN, 50).withItem(typedDuct(NTMFluids.GAS));
        scene.idle(10);
        scene.overlay().showText(100)
                .text("Oil and gas share these ports: give one duct the Crude Oil type and another the Natural Gas type.")
                .pointAt(util.vector().centerOf(gasDuct))
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(110);

        scene.overlay().showText(90)
                .colored(PonderPalette.GREEN)
                .text("A deposit runs dry with only a 2.5%% chance per pump, half as often as under a derrick.")
                .pointAt(body)
                .placeNearTarget();
        scene.idle(100);

        scene.overlay().showText(90)
                .colored(PonderPalette.RED)
                .text("Like the derrick, it stops as soon as either of its tanks is full.")
                .pointAt(util.vector().centerOf(gasDuct))
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(100);

        scene.rotateCameraY(90);
        scene.idle(25);
        scene.overlay().showControls(util.vector().of(4.5, 7.0, 4.5), Pointing.DOWN, 70).rightClick()
                .withItem(item("upgrade_speed_1"));
        scene.idle(10);
        // speed 5 + 2 per Speed level (#writeDrillState): level 3
        scene.world().modifyBlockEntity(core, BlockEntityMachinePumpjack.class, be -> be.speed = 11f);
        scene.overlay().showText(110)
                .colored(PonderPalette.BLUE)
                .text("It takes the same upgrades as the derrick: Speed, Power Saving, Overdrive and Afterburner. Speed and Overdrive also make it pump faster.")
                .pointAt(body)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(120);
        scene.markAsFinished();
    }

    // ---- Oil Refinery ----------------------------------------------------------------------------

    public static void oilRefinery(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title("oil_refinery", "Refining Oil");
        scene.configureBasePlate(0, 0, 9);
        scene.scaleSceneView(0.48f); // tall refinery, texts at its upper half in view
        scene.setSceneOffsetY(-2f);
        BlockPos refinery = util.grid().at(6, 1, 4);
        BlockPos firebox = util.grid().at(2, 1, 4);
        BlockPos boiler = util.grid().at(2, 2, 4);
        BlockPos hotOil = util.grid().at(4, 1, 3);
        BlockPos cable = util.grid().at(5, 1, 7);
        Vec3 front = util.vector().of(6.5, 4.0, 3.0); // north face of the refinery
        // MachineRefinery ports: the bottom corners, outer faces only (fluidFaces excludes DOWN)
        BlockPos[] corners = {
                util.grid().at(5, 1, 3), util.grid().at(7, 1, 3),
                util.grid().at(5, 1, 5), util.grid().at(7, 1, 5)
        };
        rewireDuct(scene, util.grid().at(0, 2, 4), Direction.EAST, Direction.WEST);
        // hot crude oil: boiler east port (3,2,4) -> along the north edge of the gap -> corner (5,1,3), west face
        rewireDuct(scene, util.grid().at(4, 2, 4), Direction.WEST, Direction.DOWN);
        rewireDuct(scene, util.grid().at(4, 1, 4), Direction.UP, Direction.NORTH);
        rewireDuct(scene, hotOil, Direction.SOUTH, Direction.EAST);
        for (int z = 0; z <= 2; z++) {
            rewireDuct(scene, util.grid().at(5, 1, z), Direction.NORTH, Direction.SOUTH);
            rewireDuct(scene, util.grid().at(7, 1, z), Direction.NORTH, Direction.SOUTH);
            rewireCable(scene, util.grid().at(5, 1, z + 6), Direction.NORTH, Direction.SOUTH);
        }
        rewireDuct(scene, util.grid().at(8, 1, 3), Direction.WEST, Direction.EAST);
        rewireDuct(scene, util.grid().at(8, 1, 5), Direction.WEST, Direction.EAST);

        scene.showBasePlate();
        scene.idle(10);
        scene.world().showSection(util.select().position(refinery), Direction.DOWN);
        scene.idle(20);
        scene.overlay().showText(90)
                .text("The Oil Refinery splits hot oil into four fluid products and a solid byproduct.")
                .pointAt(front)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(103);

        scene.world().showSection(util.select().position(firebox), Direction.DOWN);
        scene.idle(10);
        scene.world().showSection(util.select().position(boiler), Direction.DOWN);
        scene.idle(10);
        scene.world().showSection(util.select().position(0, 2, 4), Direction.EAST);
        scene.idle(5);
        scene.world().showSection(util.select().fromTo(4, 1, 3, 4, 2, 4), Direction.DOWN);
        scene.idle(10);
        // look straight at the north side: the duct in the gap between boiler and refinery is in view
        scene.rotateCameraY(45);
        scene.idle(25);
        scene.overlay().showControls(util.vector().of(2.5, 4.0, 3.0), Pointing.DOWN, 60).rightClick()
                .withItem(identifier(NTMFluids.OIL));
        scene.idle(10);
        scene.overlay().showText(110)
                .text("It cannot use Crude Oil directly. Heat it into Hot Crude Oil first in a Boiler set to Crude Oil, then pipe that into the refinery.")
                .pointAt(util.vector().centerOf(hotOil))
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(120);

        for (BlockPos corner : corners) outline(scene, PonderPalette.GREEN, corner, 110);
        scene.idle(10);
        scene.overlay().showText(100)
                .text("Ducts and cables connect to the four corner blocks of its bottom layer, on their outer sides.")
                .pointAt(util.vector().blockSurface(corners[0], Direction.NORTH))
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(110);

        // the cable comes in from the south: look from the south-west
        scene.rotateCameraY(-135);
        scene.idle(30);
        scene.world().showSection(util.select().fromTo(5, 1, 6, 5, 1, 8), Direction.NORTH);
        scene.idle(15);
        scene.overlay().showText(90)
                .text("It needs only 5 HE per tick while it works.")
                .pointAt(util.vector().centerOf(cable))
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(100);

        scene.rotateCameraY(90);
        scene.idle(25);
        scene.world().showSection(util.select().fromTo(5, 1, 0, 5, 1, 2), Direction.SOUTH);
        scene.world().showSection(util.select().fromTo(7, 1, 0, 7, 1, 2), Direction.SOUTH);
        scene.idle(10);
        scene.world().showSection(util.select().position(8, 1, 3), Direction.WEST);
        scene.world().showSection(util.select().position(8, 1, 5), Direction.WEST);
        scene.idle(15);
        scene.overlay().showControls(util.vector().centerOf(util.grid().at(5, 1, 1)), Pointing.DOWN, 50)
                .withItem(typedDuct(NTMFluids.HEAVYOIL));
        scene.idle(10);
        scene.overlay().showText(120)
                .colored(PonderPalette.BLUE)
                .text("Hot Crude Oil comes out as Heavy Oil, Naphtha, Light Oil and Petroleum Gas, all through the same ports: give each output duct the type of one product. If any output tank fills up, the refinery stops.")
                .pointAt(util.vector().centerOf(util.grid().at(5, 1, 1)))
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(130);

        scene.overlay().showControls(util.vector().of(6.5, 6.0, 3.0), Pointing.LEFT, 60).withItem(item("sulfur"));
        scene.idle(10);
        scene.overlay().showText(90)
                .text("Hot Crude Oil also leaves Sulfur in its solid output slot.")
                .pointAt(front)
                .placeNearTarget();
        scene.idle(100);

        scene.overlay().showControls(util.vector().of(6.5, 6.0, 3.0), Pointing.LEFT, 60).rightClick()
                .withItem(identifier(NTMFluids.HOTCRACKOIL));
        scene.idle(10);
        scene.overlay().showText(110)
                .text("To refine Hot Cracked Oil or a desulfurized hot oil instead, put a Multi Fluid Identifier set to it into its GUI. Each gives its own products.")
                .pointAt(front)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(120);

        // MachineRefinery#onExplosionHit -> BlockEntityMachineRefinery#explode: EXPLODED, onFire
        scene.effects().emitParticles(util.vector().of(6.5, 3.0, 4.5),
                scene.effects().particleEmitterWithinBlockSpace(ParticleTypes.EXPLOSION, Vec3.ZERO), 2, 3);
        scene.world().modifyBlock(refinery, s -> s.setValue(MachineRefinery.EXPLODED, true), true);
        scene.effects().emitParticles(util.vector().of(6.5, 3.0, 4.5),
                scene.effects().particleEmitterWithinBlockSpace(ParticleTypes.FLAME, new Vec3(0, 0.05, 0)), 3, 160);
        scene.idle(10);
        scene.overlay().showText(110)
                .colored(PonderPalette.RED)
                .text("An explosion wrecks the refinery and sets it on fire: it burns up its fluids and sets everything nearby alight. Foam or CO2 puts it out; water makes it explode if fluids are left.")
                .pointAt(front)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(120);

        scene.overlay().showControls(util.vector().of(6.5, 5.0, 3.0), Pointing.LEFT, 60).rightClick()
                .withItem(item("blowtorch"));
        scene.idle(10);
        scene.overlay().showText(110)
                .text("Repair it with a Blowtorch: this takes 8 Steel Plates and 4 Duct Tape from your inventory.")
                .pointAt(front)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(30);
        scene.world().modifyBlock(refinery, s -> s.setValue(MachineRefinery.EXPLODED, false), false);
        scene.effects().indicateSuccess(refinery);
        scene.idle(90);
        scene.markAsFinished();
    }

    // ---- Fractioning Tower -----------------------------------------------------------------------

    public static void fractionTower(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title("fraction_tower", "Splitting Fluids in the Fractioning Tower");
        scene.configureBasePlate(0, 0, 7);
        // scaleSceneView is not an instruction (PonderSceneBuilder sets PonderScene.scaleFactor once), so the
        // scale is chosen for the tallest step: four stacked segments with a separator, 11 blocks
        scene.scaleSceneView(0.4f);
        scene.setSceneOffsetY(-2f);
        BlockPos bottom = util.grid().at(3, 1, 3);
        BlockPos middle = util.grid().at(3, 4, 3);
        BlockPos top = util.grid().at(3, 7, 3);
        BlockPos raised = util.grid().at(3, 8, 3);
        // MachineFractionTower ports: the middle block of each side of a segment's bottom layer
        BlockPos[] ports = {
                util.grid().at(2, 1, 3), util.grid().at(4, 1, 3),
                util.grid().at(3, 1, 2), util.grid().at(3, 1, 4)
        };
        Vec3 front = util.vector().of(3.5, 2.5, 2.0);
        for (int x = 0; x <= 1; x++) rewireDuct(scene, util.grid().at(x, 1, 3), Direction.EAST, Direction.WEST);
        for (int z : new int[] {0, 1, 5, 6}) rewireDuct(scene, util.grid().at(3, 1, z), Direction.NORTH, Direction.SOUTH);

        scene.showBasePlate();
        scene.idle(10);
        scene.world().showSection(util.select().position(bottom), Direction.DOWN);
        scene.idle(20);
        scene.overlay().showText(100)
                .text("The Fractioning Tower splits one fluid into exactly two. It needs neither power nor heat.")
                .pointAt(front)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(110);

        // MachineFractionTower#useItemOnAtCore: the identifier's primary fluid becomes the input type
        scene.overlay().showControls(util.vector().of(3.5, 3.0, 2.0), Pointing.DOWN, 60).rightClick()
                .withItem(identifier(NTMFluids.HEAVYOIL));
        scene.idle(10);
        scene.overlay().showText(100)
                .text("Right-click it with a Multi Fluid Identifier to set the input fluid. A new tower starts with Heavy Oil.")
                .pointAt(front)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(110);

        scene.overlay().showText(100)
                .colored(PonderPalette.BLUE)
                .text("Every 10 ticks it splits a batch of its input. Heavy Oil, for example, becomes Bitumen and Industrial Oil.")
                .pointAt(front)
                .placeNearTarget();
        scene.idle(110);

        for (BlockPos port : ports) outline(scene, PonderPalette.GREEN, port, 140);
        scene.world().showSection(util.select().fromTo(0, 1, 3, 1, 1, 3), Direction.EAST);
        scene.idle(5);
        scene.world().showSection(util.select().fromTo(3, 1, 0, 3, 1, 1), Direction.SOUTH);
        scene.idle(5);
        scene.world().showSection(util.select().fromTo(3, 1, 5, 3, 1, 6), Direction.NORTH);
        scene.idle(10);
        // one duct leaves to the south: look from the south-west, then back
        scene.rotateCameraY(-90);
        scene.idle(25);
        scene.overlay().showText(110)
                .text("Ducts connect to the middle block of each side of its bottom layer. The input and both products share these ports, so give each duct its type.")
                .pointAt(util.vector().centerOf(util.grid().at(3, 1, 5)))
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(120);
        scene.rotateCameraY(90);
        scene.idle(25);

        scene.world().showSection(util.select().position(middle), Direction.DOWN);
        scene.idle(15);
        scene.world().showSection(util.select().position(top), Direction.DOWN);
        scene.idle(15);
        scene.overlay().showText(110)
                .colored(PonderPalette.BLUE)
                .text("Stack more towers on top to split faster: every segment works on its own. The input rises through the stack and the products sink back down.")
                .pointAt(util.vector().of(3.5, 6.0, 2.0))
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(120);

        scene.overlay().showControls(util.vector().of(3.5, 3.0, 2.0), Pointing.DOWN, 60).rightClick()
                .withItem(identifier(NTMFluids.HEAVYOIL));
        scene.idle(10);
        scene.overlay().showText(100)
                .text("Set the type on the bottom segment only; it is passed up the stack. Connect the ducts to the bottom segment as well.")
                .pointAt(front)
                .placeNearTarget();
        scene.idle(110);

        // BlockEntityMachineFractionTower#tickServer only links to a tower exactly 3 blocks above;
        // a separator in between breaks the link
        scene.world().hideSection(util.select().position(top), Direction.UP);
        scene.idle(20);
        scene.world().setBlock(top, block("fraction_spacer"), false);
        scene.world().setBlock(raised, block("machine_fraction_tower"), false);
        scene.world().showSection(util.select().fromTo(3, 7, 3, 3, 8, 3), Direction.DOWN);
        scene.idle(20);
        scene.overlay().showText(110)
                .text("A Fractioning Tower Separator splits the stack: the towers above it form a new stack with its own fluid type.")
                .pointAt(util.vector().of(3.5, 7.5, 2.0))
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(120);
        scene.markAsFinished();
    }

    // ---- Flare Stack -----------------------------------------------------------------------------

    public static void flareStack(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title("flare_stack", "Burning Gas in the Flare Stack");
        scene.configureBasePlate(0, 0, 5);
        scene.scaleSceneView(0.38f); // the tall stack, its flame and the texts at its tip in view
        scene.setSceneOffsetY(-2f);
        BlockPos core = util.grid().at(2, 1, 2);
        BlockPos duct = util.grid().at(0, 1, 2);
        BlockPos cable = util.grid().at(2, 1, 0);
        Vec3 front = util.vector().of(2.5, 5.0, 1.0); // north face of the stack
        Vec3 tip = util.vector().of(2.5, 12.9, 2.5);   // the flame sits at y + 11.75
        // MachineGasFlare ports: the middle block of each side of the bottom layer
        rewireDuct(scene, duct, Direction.EAST, Direction.WEST);
        rewireCable(scene, cable, Direction.NORTH, Direction.SOUTH);

        scene.showBasePlate();
        scene.idle(10);
        scene.world().showSection(util.select().position(core), Direction.DOWN);
        scene.idle(20);
        scene.overlay().showText(100)
                .text("The Flare Stack gets rid of fluids you have no use for, such as surplus Natural Gas.")
                .pointAt(front)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(110);

        scene.world().showSection(util.select().position(duct), Direction.EAST);
        scene.idle(15);
        scene.overlay().showText(90)
                .text("Ducts and cables connect to the middle block of each side of its base.")
                .pointAt(util.vector().centerOf(duct))
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(100);

        scene.overlay().showControls(util.vector().of(2.5, 3.0, 1.0), Pointing.LEFT, 60).rightClick()
                .withItem(identifier(NTMFluids.PETROLEUM));
        scene.idle(10);
        scene.overlay().showText(110)
                .text("Right-click it to open its GUI. It takes Natural Gas by default; a Multi Fluid Identifier in its slot picks another fluid.")
                .pointAt(front)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(120);

        // Flow Valve open, Ignition off: BlockEntityMachineGasFlare#tickClient puts out the vent plume
        // for a gaseous fluid in the tank (the server ticks, venting and pollution, do not run here)
        scene.world().modifyBlockEntity(core, BlockEntityMachineGasFlare.class, be -> {
            be.doesBurn = false;
            be.isOn = true;
            be.tank.setFill(32000);
        });
        scene.idle(10);
        scene.overlay().showText(110)
                .colored(PonderPalette.RED)
                .text("Open the Flow Valve to start. With Ignition off, it vents gases into the air, up to 50 mB per tick, and that pollutes. Liquids are not vented.")
                .pointAt(tip)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(120);

        // Ignition on. The real flame is a server effect packet and the client smoke follows the real
        // player, so the tank is emptied here (no client effects) and the flame is drawn with particles.
        scene.world().modifyBlockEntity(core, BlockEntityMachineGasFlare.class, be -> {
            be.tank.setFill(0);
            be.doesBurn = true;
        });
        scene.effects().emitParticles(tip,
                scene.effects().particleEmitterWithinBlockSpace(ParticleTypes.FLAME, new Vec3(0, 0.1, 0)), 4, 600);
        scene.idle(10);
        scene.overlay().showText(100)
                .colored(PonderPalette.GREEN)
                .text("Turn Ignition on and it burns flammable fluids instead, 10 mB per tick, and makes power.")
                .pointAt(tip)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(110);

        scene.overlay().showText(110)
                .colored(PonderPalette.BLUE)
                .text("Natural Gas gives 100 HE per tick, Petroleum Gas 3,300 HE. A liquid fuel gives half the power of a gas with the same energy.")
                .pointAt(front)
                .placeNearTarget();
        scene.idle(120);

        scene.world().showSection(util.select().position(cable), Direction.SOUTH);
        scene.idle(15);
        scene.overlay().showText(90)
                .text("The power leaves through the same ports into cables.")
                .pointAt(util.vector().centerOf(cable))
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(100);

        scene.overlay().showControls(util.vector().of(2.5, 3.0, 1.0), Pointing.LEFT, 60).rightClick()
                .withItem(item("upgrade_effect_1"));
        scene.idle(10);
        scene.overlay().showText(110)
                .text("Speed upgrades add 100%% flow per level, Effectiveness upgrades a third more power per level, up to level 3 each.")
                .pointAt(front)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(120);

        scene.overlay().showText(90)
                .colored(PonderPalette.RED)
                .text("The flame sets fire to anything right above the stack and hurts it.")
                .pointAt(tip)
                .placeNearTarget();
        scene.idle(100);
        scene.markAsFinished();
    }
}
