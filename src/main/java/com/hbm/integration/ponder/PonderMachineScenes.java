// SPDX-FileCopyrightText: 2026 SecretAgent12
// SPDX-License-Identifier: LGPL-3.0-only
// Additional terms under GPL-3.0 section 7 apply: see NOTICE.md

package com.hbm.integration.ponder;

import com.hbm.blockentity.machine.BlockEntityHeaterFirebox;
import com.hbm.blockentity.machine.BlockEntityMachineAssemblyMachine;
import com.hbm.blockentity.machine.BlockEntityStirling;
import com.hbm.lib.Library;
import net.createmod.catnip.math.Pointing;
import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.registration.PonderSceneRegistrationHelper;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * backport: Ponder storyboards for single machines: Stirling engines, FEnSU, gas centrifuge cascade
 * and the assembly machine. stirling, fensu and gas_centrifuge port Bob's World-in-a-Jar lessons
 * (cannery.stirling / .fensu / .centrifuge, texts verbatim and in his order); where DE's block works
 * differently (FEnSU ports) the scene follows DE's code. The English texts are only Ponder's
 * defaults; the game shows hbm.ponder.&lt;scene&gt;.header / .text_N. Multiblocks are placed as their
 * core only (the core renders the whole model); their footprints are kept clear in the schematics.
 */
public final class PonderMachineScenes {
    private PonderMachineScenes() {}

    public static void register(PonderSceneRegistrationHelper<ResourceLocation> helper) {
        helper.forComponents(Library.id("machine_stirling"), Library.id("machine_stirling_steel"))
                .addStoryBoard("stirling", PonderMachineScenes::stirling);
        helper.forComponents(Library.id("machine_battery_redd"))
                .addStoryBoard("fensu", PonderMachineScenes::fensu);
        helper.forComponents(Library.id("machine_gascent"))
                .addStoryBoard("gas_centrifuge", PonderMachineScenes::gasCentrifuge);
        helper.forComponents(Library.id("machine_assembly_machine"))
                .addStoryBoard("assembly_machine", PonderMachineScenes::assemblyMachine);
    }

    // ---- helpers -------------------------------------------------------------------------------

    private static BlockState block(String id) {
        return BuiltInRegistries.BLOCK.get(Library.id(id)).defaultBlockState();
    }

    /** A multiblock core in the given facing (BlockMultiblockCore.FACING is HORIZONTAL_FACING). */
    private static BlockState core(String id, Direction facing) {
        return block(id).setValue(BlockStateProperties.HORIZONTAL_FACING, facing);
    }

    /** Red copper cable with arms only towards the given sides (CableBlock keeps them as booleans). */
    private static BlockState cable(Direction... arms) {
        BlockState state = block("cable");
        for (Direction dir : arms) {
            BooleanProperty arm = switch (dir) {
                case NORTH -> BlockStateProperties.NORTH;
                case EAST -> BlockStateProperties.EAST;
                case SOUTH -> BlockStateProperties.SOUTH;
                case WEST -> BlockStateProperties.WEST;
                case UP -> BlockStateProperties.UP;
                case DOWN -> BlockStateProperties.DOWN;
            };
            state = state.setValue(arm, true);
        }
        return state;
    }

    private static ItemStack item(String id) {
        return new ItemStack(BuiltInRegistries.ITEM.get(Library.id(id)));
    }

    private static void detector(SceneBuilder scene, BlockPos pos, boolean powered) {
        scene.world().modifyBlock(pos, s -> s.setValue(BlockStateProperties.POWERED, powered), false);
    }

    /**
     * Ponder loads the schematic with StructureTemplate#placeInWorld, which runs
     * Block#updateFromNeighbourShapes on every placed block. On the client CableBlock#updateShape
     * drops an arm whose neighbour is air and no power contact (PhysicalGraph#predictArm), and a
     * multiblock's cells are not in the schematic, so arms into a machine port (or off the plate
     * edge) vanish. Setting the state again restores them: SchematicLevel#setBlock runs no shape
     * updates. Call before the cable is shown.
     */
    private static void rewire(SceneBuilder scene, BlockPos pos, Direction... arms) {
        scene.world().setBlock(pos, cable(arms), false);
    }

    /**
     * Stirling speed: BlockEntityStirling#tickClient turns the gear by powerBuffer * 50 / maxHeat
     * degrees per tick, and Ponder ticks block entities with the client ticker, so setting the
     * buffer is enough to spin it. Steps of 5 ticks give a short run-up like Bob's lesson.
     */
    private static void spin(SceneBuilder scene, BlockPos engine, long... buffers) {
        for (long buffer : buffers) {
            scene.world().modifyBlockEntity(engine, BlockEntityStirling.class, be -> be.powerBuffer = buffer);
            scene.idle(5);
        }
    }

    // ---- Stirling engine (cannery.stirling) ----------------------------------------------------

    public static void stirling(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title("stirling", "Generating Power with a Stirling Engine");
        scene.configureBasePlate(0, 0, 5);
        scene.scaleSceneView(0.8f);
        scene.showBasePlate();
        scene.idle(0x0A);
        BlockPos heater = util.grid().at(2, 1, 2);
        BlockPos engine = util.grid().at(2, 2, 2);
        BlockPos raised = util.grid().at(2, 3, 2);
        BlockPos cableMid = util.grid().at(0, 2, 2);
        BlockPos cableTop = util.grid().at(0, 3, 2);
        BlockPos detector = util.grid().at(0, 1, 3);
        // footprints are 3x3 around the core, so their north faces lie at z = 1
        Vec3 heaterFront = util.vector().of(2.5, 1.5, 1.0);
        rewire(scene, cableMid, Direction.EAST, Direction.DOWN); // east arm: port of the Stirling

        scene.world().showSection(util.select().position(heater), Direction.DOWN);
        scene.idle(10);
        scene.world().showSection(util.select().position(engine), Direction.DOWN);
        scene.idle(15);
        scene.overlay().showText(80)
                .text("The Stirling engine uses heat energy from external sources to create power.")
                .pointAt(util.vector().of(2.5, 2.75, 1.0))
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(90);
        scene.overlay().showText(80)
                .text("It needs to be placed on top of a heat-producing machine, such as the firebox.")
                .pointAt(heaterFront)
                .placeNearTarget();
        scene.idle(90);

        // Bob opens the firebox, drops in coal and the engine spins up
        scene.overlay().showControls(heaterFront, Pointing.DOWN, 40).withItem(new ItemStack(Items.COAL));
        scene.idle(20);
        scene.world().modifyBlockEntity(heater, BlockEntityHeaterFirebox.class, be -> be.wasOn = true);
        scene.idle(20);
        spin(scene, engine, 15, 30, 45, 60);
        scene.idle(10);

        scene.world().showSection(util.select().fromTo(0, 1, 2, 0, 2, 3), Direction.EAST);
        scene.idle(15);
        detector(scene, detector, true);
        scene.overlay().showText(90)
                .text("Power comes out of the middle block on each side of its lower layer. Connect a cable there.")
                .pointAt(util.vector().centerOf(cableMid))
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(103);

        scene.overlay().showText(110)
                .colored(PonderPalette.RED)
                .text("The amount of heat it can utilize however is limited, overspinning can lead to catastrophic malfunction.")
                .pointAt(util.vector().of(2.5, 2.75, 1.0))
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(120);

        // swap the firebox for a fluid burner (2 blocks tall): the engine sits one block higher
        scene.world().hideSection(util.select().fromTo(2, 1, 2, 2, 2, 2), Direction.UP);
        scene.world().hideSection(util.select().position(cableMid), Direction.UP);
        detector(scene, detector, false);
        scene.idle(20);
        scene.world().setBlock(heater, core("heater_oilburner", Direction.NORTH), false);
        scene.world().setBlock(engine, Blocks.AIR.defaultBlockState(), false);
        scene.world().setBlock(raised, core("machine_stirling", Direction.NORTH), false);
        scene.world().setBlock(cableMid, cable(Direction.UP, Direction.DOWN), false);
        scene.world().setBlock(cableTop, cable(Direction.EAST, Direction.DOWN), false);
        scene.world().showSection(util.select().position(heater), Direction.DOWN);
        scene.idle(15);
        scene.world().showSection(util.select().position(raised), Direction.DOWN);
        scene.world().showSection(util.select().fromTo(0, 2, 2, 0, 3, 2), Direction.DOWN);
        scene.idle(15);
        detector(scene, detector, true);
        spin(scene, raised, 60, 150, 250, 350, 450, 550);
        scene.idle(30);

        // overspeed: the gear flies off (BlockEntityStirling#tickServer sets hasCog = false)
        scene.effects().emitParticles(util.vector().of(2.5, 4.0, 2.5),
                scene.effects().particleEmitterWithinBlockSpace(ParticleTypes.EXPLOSION, Vec3.ZERO), 2, 3);
        scene.world().modifyBlockEntity(raised, BlockEntityStirling.class, be -> be.hasCog = false);
        detector(scene, detector, false);
        spin(scene, raised, 300, 150, 50, 0);
        scene.idle(20);

        scene.overlay().showControls(util.vector().of(2.5, 5.0, 2.5), Pointing.DOWN, 50)
                .rightClick()
                .withItem(item("gear_large"));
        scene.idle(10);
        scene.overlay().showText(110)
                .text("An overspun engine throws out its gear and makes no more power. Right-click it with a Large Gear to fit a new one; the heavy engine takes a Large Steel Gear.")
                .pointAt(util.vector().of(2.5, 3.75, 1.0))
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(20);
        scene.world().modifyBlockEntity(raised, BlockEntityStirling.class, be -> be.hasCog = true);
        scene.idle(100);

        scene.world().setBlock(raised, core("machine_stirling_steel", Direction.NORTH), true);
        scene.idle(20);
        scene.overlay().showText(90)
                .text("The upgraded version can take significantly more heat without breaking.")
                .pointAt(util.vector().of(2.5, 3.75, 1.0))
                .placeNearTarget()
                .attachKeyFrame();
        spin(scene, raised, 300, 600, 900, 1200);
        detector(scene, detector, true);
        scene.idle(80);
        scene.overlay().showText(90)
                .colored(PonderPalette.BLUE)
                .text("The Stirling engine handles up to 300 TU/t, the heavy one up to 1500 TU/t.")
                .pointAt(util.vector().of(2.5, 3.75, 1.0))
                .placeNearTarget();
        scene.idle(100);
        scene.markAsFinished();
    }

    // ---- FEnSU (cannery.fensu, ports and redstone as DE's machine_battery_redd) ---------------

    public static void fensu(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title("fensu", "Storing Energy in the FEnSU");
        scene.configureBasePlate(0, 0, 11);
        scene.scaleSceneView(0.55f); // 9x10x5 machine
        scene.setSceneOffsetY(-1f);
        {
            scene.showBasePlate();
            scene.idle(10);
        }
        BlockPos core = util.grid().at(5, 1, 5);
        BlockPos cable = util.grid().at(0, 1, 5);
        BlockPos lever = util.grid().at(3, 1, 2);
        // MachineBatteryREDD#ports(core, NORTH): the bottom layer, on the outer edge of the footprint
        BlockPos[] ports = {
                util.grid().at(7, 1, 3), util.grid().at(3, 1, 3),
                util.grid().at(7, 1, 7), util.grid().at(3, 1, 7),
                util.grid().at(9, 1, 5), util.grid().at(1, 1, 5)
        };
        rewire(scene, cable, Direction.EAST, Direction.WEST); // east arm: the west port

        scene.world().showSection(util.select().position(core), Direction.DOWN);
        scene.idle(20);
        scene.overlay().showText(100)
                .text("The FEnSU is capable of storing absurd amounts of energy, over 9EHE (that's a nine followed by 18 zeros).")
                .pointAt(util.vector().of(5.5, 6.0, 3.0))
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(110);

        for (BlockPos port : ports)
            scene.overlay().chaseBoundingBoxOutline(PonderPalette.GREEN, port, new AABB(port), 120);
        scene.idle(10);
        scene.world().showSection(util.select().position(cable), Direction.EAST);
        scene.idle(10);
        scene.overlay().showText(100)
                .text("Energy goes in and out through six ports on its bottom layer: two on each long side and one at each end.")
                .pointAt(util.vector().blockSurface(ports[5], Direction.WEST))
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(110);

        scene.world().showSection(util.select().position(lever), Direction.DOWN);
        scene.idle(15);
        scene.overlay().chaseBoundingBoxOutline(PonderPalette.RED, ports[1], new AABB(ports[1]), 100);
        scene.overlay().showText(90)
                .text("The same six ports are the only places where the FEnSU picks up a redstone signal.")
                .pointAt(util.vector().centerOf(lever))
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(30);
        scene.world().toggleRedstonePower(util.select().position(lever));
        scene.effects().indicateRedstone(lever);
        scene.idle(70);

        scene.overlay().showControls(util.vector().of(5.5, 4.0, 3.0), Pointing.LEFT, 60).rightClick();
        scene.idle(10);
        scene.overlay().showText(110)
                .colored(PonderPalette.BLUE)
                .text("By default it only charges without a signal and only discharges with one. Right-click it to choose other modes for both cases in its GUI.")
                .pointAt(util.vector().of(5.5, 4.0, 3.0))
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(120);
        scene.overlay().showText(90)
                .text("The GUI also has two battery slots: one drains batteries into the FEnSU, the other charges them from it.")
                .pointAt(util.vector().of(5.5, 4.0, 3.0))
                .placeNearTarget();
        scene.idle(100);
        scene.markAsFinished();
    }

    // ---- gas centrifuge cascade (cannery.centrifuge) -------------------------------------------

    public static void gasCentrifuge(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title("gas_centrifuge", "Gas Centrifuge Cascades");
        scene.configureBasePlate(0, 0, 9);
        scene.scaleSceneView(0.75f);
        scene.showBasePlate();
        scene.idle(10);
        BlockPos barrel = util.grid().at(7, 1, 4);
        BlockPos duct = util.grid().at(6, 1, 4);
        // facing east: each centrifuge hands its product to the block behind it, i.e. to the west
        BlockPos first = util.grid().at(5, 1, 4);
        BlockPos second = util.grid().at(4, 1, 4);
        BlockPos third = util.grid().at(3, 1, 4);
        BlockPos fourth = util.grid().at(2, 1, 4);
        rewire(scene, util.grid().at(8, 1, 5), Direction.EAST, Direction.WEST); // east arm: off the plate

        scene.world().showSection(util.select().position(barrel), Direction.DOWN);
        scene.idle(5);
        scene.world().showSection(util.select().position(duct), Direction.DOWN);
        scene.idle(5);
        scene.world().showSection(util.select().position(first), Direction.DOWN);
        scene.idle(15);
        scene.overlay().showText(80)
                .text("Gas centrifuges can be supplied with fluid using regular fluid ducts.")
                .pointAt(util.vector().centerOf(duct))
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(90);
        scene.overlay().showText(90)
                .text("Most recipes require multiple centrifuges. The intermediate products cannot be transported via pipes.")
                .pointAt(util.vector().of(5.5, 5.0, 4.5))
                .placeNearTarget();
        scene.idle(100);

        scene.overlay().chaseBoundingBoxOutline(PonderPalette.OUTPUT, first,
                new AABB(5.0, 1.0, 4.0, 5.0625, 2.0, 5.0), 90);
        scene.overlay().showText(90)
                .text("This side acts as a connector which outputs the intermediate product into an adjacent centrifuge.")
                .pointAt(util.vector().blockSurface(first, Direction.WEST))
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(100);

        scene.world().showSection(util.select().position(second), Direction.DOWN);
        scene.idle(15);
        scene.overlay().showText(110)
                .text("Uranium hexafluoride can be processed with just two centrifuges, this however will produce Uranium fuel and Uranium-238.")
                .pointAt(util.vector().of(4.5, 5.0, 4.5))
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(120);
        scene.overlay().showText(90)
                .text("Fully processing it into Uranium-235 and Uranium-238 requires a total of four centrifuges.")
                .pointAt(util.vector().of(3.5, 5.0, 4.5))
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(30);
        scene.world().showSection(util.select().position(third), Direction.DOWN);
        scene.idle(10);
        scene.world().showSection(util.select().position(fourth), Direction.DOWN);
        scene.idle(60);

        scene.overlay().showControls(util.vector().of(2.5, 5.0, 4.5), Pointing.DOWN, 70)
                .withItem(item("upgrade_gc_speed"));
        scene.idle(10);
        scene.overlay().showText(80)
                .text("Some recipes also require the centrifuge overclocking upgrade.")
                .pointAt(util.vector().blockSurface(fourth, Direction.WEST))
                .placeNearTarget();
        scene.idle(90);

        scene.world().showSection(util.select().fromTo(2, 1, 5, 8, 1, 5), Direction.NORTH);
        scene.idle(15);
        scene.overlay().showText(90)
                .colored(PonderPalette.BLUE)
                .text("Every centrifuge also needs power. Cables and ducts connect only to its bottom block.")
                .pointAt(util.vector().centerOf(util.grid().at(3, 1, 5)))
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(100);
        scene.markAsFinished();
    }

    // ---- assembly machine (own scene, facts from DE's BlockEntityMachineAssemblyMachine) ------

    public static void assemblyMachine(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title("assembly_machine", "Choosing Recipes in the Assembly Machine");
        scene.configureBasePlate(0, 0, 7);
        scene.scaleSceneView(0.9f);
        scene.showBasePlate();
        scene.idle(10);
        BlockPos core = util.grid().at(3, 1, 3);
        BlockPos cable = util.grid().at(1, 1, 3);
        Vec3 front = util.vector().of(3.5, 2.0, 2.0); // north face of the 3x3x3 footprint
        Vec3 top = util.vector().of(3.5, 4.0, 3.5);
        // (2,1,3) is the middle cell of the west side, bottom layer: a power port (multiblock_layouts)
        rewire(scene, cable, Direction.EAST, Direction.WEST);
        rewire(scene, cable.west(), Direction.EAST, Direction.WEST);

        scene.world().showSection(util.select().position(core), Direction.DOWN);
        scene.idle(20);
        scene.overlay().showText(90)
                .text("The assembly machine builds parts and machines from their components. It takes up 3x3x3 blocks.")
                .pointAt(front)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(100);

        scene.world().showSection(util.select().fromTo(0, 1, 3, 1, 1, 3), Direction.EAST);
        scene.idle(15);
        scene.overlay().showText(90)
                .text("It needs power: connect a cable to any side of its bottom layer. Fluid ducts connect there too.")
                .pointAt(util.vector().centerOf(cable))
                .placeNearTarget();
        scene.idle(100);

        scene.overlay().showControls(top, Pointing.DOWN, 60).rightClick();
        scene.idle(10);
        scene.overlay().showText(100)
                .text("Right-click it to open the GUI, then click the button in the lower left corner to choose a recipe. No template is needed.")
                .pointAt(front)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(110);

        scene.overlay().showControls(top, Pointing.DOWN, 60).withItem(item("blueprints"));
        scene.idle(10);
        scene.overlay().showText(100)
                .text("Some recipes, mostly alternative ones, also need the matching Blueprints in the slot next to that button. Without them, the recipe is cleared.")
                .pointAt(front)
                .placeNearTarget();
        scene.idle(110);

        scene.overlay().showText(110)
                .text("Ingredients go into the 12 input slots and fluids into the input tank. The product lands in the output slot, and fluid products are pushed out into connected ducts.")
                .pointAt(front)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(120);

        // isProgressing drives the arm and ring animation in BlockEntityMachineAssemblyMachine#tickClient
        scene.world().modifyBlockEntity(core, BlockEntityMachineAssemblyMachine.class, be -> be.isProgressing = true);
        scene.idle(20);
        scene.overlay().showText(90)
                .colored(PonderPalette.GREEN)
                .text("While it works, its arms move. It stops when power or ingredients run out or the output is full.")
                .pointAt(top)
                .placeNearTarget();
        scene.idle(100);

        scene.overlay().showControls(top, Pointing.DOWN, 70).withItem(item("upgrade_speed_1"));
        scene.idle(10);
        scene.overlay().showText(110)
                .colored(PonderPalette.BLUE)
                .text("Two upgrade slots take Speed, Power Saving and Overdrive upgrades, up to level 3 each. Speed raises the power draw, Power Saving cuts it by 25%% per level.")
                .pointAt(front)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(120);
        scene.markAsFinished();
    }
}
