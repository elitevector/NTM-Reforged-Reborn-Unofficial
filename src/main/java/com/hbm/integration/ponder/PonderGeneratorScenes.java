// SPDX-FileCopyrightText: 2026 SecretAgent12
// SPDX-License-Identifier: LGPL-3.0-only
// Additional terms under GPL-3.0 section 7 apply: see NOTICE.md

package com.hbm.integration.ponder;

import com.hbm.blockentity.machine.BlockEntityMachineCombustionEngine;
import com.hbm.blockentity.machine.BlockEntityMachineDiesel;
import com.hbm.blockentity.machine.BlockEntityMachineWoodBurner;
import com.hbm.blockentity.machine.BlockEntitySolarMirror;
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
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * backport: Ponder storyboards for fuel and solar generators: the wood-burning generator, the
 * diesel generator, the industrial combustion engine and the solar tower boiler with its heliostat
 * mirrors. There are no World-in-a-Jar lessons for them; every claim comes from DE's code and data
 * (block entities, MachineData defaults, fluid_property JSON). The English texts are only Ponder's
 * defaults, the game shows hbm.ponder.&lt;scene&gt;.header / .text_N. Multiblocks are placed as their
 * core only (the core renders the whole model); their footprints are kept clear in the schematics.
 */
public final class PonderGeneratorScenes {
    private PonderGeneratorScenes() {}

    public static void register(PonderSceneRegistrationHelper<ResourceLocation> helper) {
        helper.forComponents(Library.id("machine_wood_burner"))
                .addStoryBoard("wood_burner", PonderGeneratorScenes::woodBurner);
        helper.forComponents(Library.id("machine_diesel"))
                .addStoryBoard("diesel_generator", PonderGeneratorScenes::dieselGenerator);
        helper.forComponents(Library.id("machine_combustion_engine"))
                .addStoryBoard("combustion_engine", PonderGeneratorScenes::combustionEngine);
        helper.forComponents(Library.id("machine_solar_boiler"), Library.id("solar_mirror"))
                .addStoryBoard("solar_boiler", PonderGeneratorScenes::solarBoiler);
    }

    // ---- helpers -------------------------------------------------------------------------------

    private static BlockState block(String id) {
        return BuiltInRegistries.BLOCK.get(Library.id(id)).defaultBlockState();
    }

    /** Cable or fluid duct with arms only towards the given sides (blockstate booleans). */
    private static BlockState wired(String id, Direction... arms) {
        BlockState state = block(id);
        for (Direction dir : arms) {
            Property<?> arm = state.getBlock().getStateDefinition().getProperty(dir.getSerializedName());
            if (arm instanceof BooleanProperty bool)
                state = state.setValue(bool, true);
        }
        return state;
    }

    /**
     * Ponder loads the schematic with StructureTemplate#placeInWorld, which reshapes every block; on
     * the client CableBlock / FluidPipeBlock#updateShape drop an arm that faces air
     * (PhysicalGraph#predictArm), and a multiblock's cells are air here. Setting the state again
     * restores the arm (SchematicLevel#setBlock runs no shape updates). Call before showing it.
     */
    private static void rewire(SceneBuilder scene, BlockPos pos, String id, Direction... arms) {
        scene.world().setBlock(pos, wired(id, arms), false);
    }

    private static ItemStack item(String id) {
        return new ItemStack(BuiltInRegistries.ITEM.get(Library.id(id)));
    }

    // ---- wood-burning generator ----------------------------------------------------------------

    public static void woodBurner(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title("wood_burner", "Burning Fuel in the Wood-Burning Generator");
        scene.configureBasePlate(0, 0, 5);
        scene.scaleSceneView(0.9f);
        { scene.showBasePlate(); scene.idle(10); }
        // core facing north: cells x 2..3, y 1..2, z 1..2 (multiblock_layouts); the front (north face,
        // z = 1) looks at the default camera. Ports = the two bottom cells of the back row, (2,1,2) and
        // (3,1,2), on their south faces (MachineWoodBurner#caps: side == FACING.getOpposite())
        BlockPos core = util.grid().at(2, 1, 1);
        // both ports take power and fluid (caps / multiblock_layouts make no difference between them);
        // the model draws the power connector behind (2,1,2) and the fluid connector behind (3,1,2)
        BlockPos cable = util.grid().at(2, 1, 3);
        BlockPos duct = util.grid().at(3, 1, 3);
        Vec3 front = util.vector().of(3.0, 1.5, 1.0);
        Vec3 top = util.vector().of(3.0, 3.0, 2.0);
        rewire(scene, duct, "fluid_pipe", Direction.NORTH, Direction.SOUTH);
        rewire(scene, cable, "cable", Direction.NORTH, Direction.SOUTH);
        rewire(scene, util.grid().at(2, 1, 4), "cable", Direction.NORTH, Direction.SOUTH);

        scene.world().showSection(util.select().position(core), Direction.DOWN);
        scene.idle(20);
        scene.overlay().showText(90)
                .text("The wood-burning generator burns furnace fuel and makes 100 HE per tick while it burns.")
                .pointAt(front)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(100);

        scene.overlay().showControls(front, Pointing.DOWN, 60).rightClick().withItem(new ItemStack(Items.OAK_LOG));
        scene.idle(10);
        scene.overlay().showText(100)
                .text("Right-click it to open the GUI, put fuel into the fuel slot and press the on/off button. It is switched off when placed.")
                .pointAt(front)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(110);

        // powerGen > 0 makes BlockEntityMachineWoodBurner#tickClient puff smoke from the chimney
        scene.world().modifyBlockEntity(core, BlockEntityMachineWoodBurner.class, be -> be.powerGen = 100);
        scene.idle(10);
        scene.overlay().showText(110)
                .colored(PonderPalette.GREEN)
                .text("Logs burn 4 times as long as in a furnace; planks, saplings and wood briquettes twice as long. Coal and other fuels burn as long as in a furnace.")
                .pointAt(top)
                .placeNearTarget();
        scene.idle(120);

        scene.overlay().showControls(front, Pointing.DOWN, 60).withItem(item("powder_ash_wood"));
        scene.idle(10);
        scene.overlay().showText(100)
                .text("Ash collects in its own slot: one Wood Ash, Coal Ash or Ash for every 2000 ticks of that kind of fuel burned. Keep the slot emptied.")
                .pointAt(front)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(110);

        // the ports are on the back (south): turn the camera round to it
        scene.rotateCameraY(180);
        scene.idle(30);
        scene.world().showSection(util.select().fromTo(2, 1, 3, 2, 1, 4), Direction.NORTH);
        scene.idle(15);
        scene.overlay().showText(90)
                .text("Cables and ducts connect only at the back: the two bottom blocks of the side opposite its front.")
                .pointAt(util.vector().centerOf(cable))
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(100);

        scene.world().showSection(util.select().fromTo(3, 1, 3, 3, 1, 4), Direction.NORTH);
        scene.idle(15);
        scene.overlay().showText(120)
                .text("The mode switch in the GUI makes it burn flammable fluids instead: 2 mB per tick at 50%% efficiency. It takes Wood Oil by default; a Fluid Identifier in the GUI sets another fluid.")
                .pointAt(util.vector().centerOf(duct))
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(130);

        scene.rotateCameraY(-180);
        scene.idle(30);
        scene.overlay().showText(100)
                .colored(PonderPalette.BLUE)
                .text("When its power storage is full, it pauses and keeps the rest of its fuel.")
                .pointAt(front)
                .placeNearTarget();
        scene.idle(110);
        scene.markAsFinished();
    }

    // ---- diesel generator ----------------------------------------------------------------------

    public static void dieselGenerator(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title("diesel_generator", "Making Power with the Diesel Generator");
        scene.configureBasePlate(0, 0, 5);
        scene.showBasePlate();
        scene.idle(0xA);
        // facing north: the front (north face) looks at the default camera; the cable is on the east
        // side and the lever on the south side, shown after the camera turns round
        BlockPos diesel = util.grid().at(2, 1, 2);
        BlockPos duct = util.grid().at(1, 1, 2);
        BlockPos cable = util.grid().at(3, 1, 2);
        BlockPos lever = util.grid().at(2, 1, 3);
        Vec3 top = util.vector().topOf(diesel);
        Vec3 front = util.vector().blockSurface(diesel, Direction.NORTH);
        rewire(scene, duct, "fluid_pipe", Direction.EAST, Direction.WEST);
        rewire(scene, cable, "cable", Direction.EAST, Direction.WEST);
        rewire(scene, util.grid().at(4, 1, 2), "cable", Direction.EAST, Direction.WEST);

        scene.world().showSection(util.select().position(diesel), Direction.DOWN);
        scene.idle(20);
        scene.overlay().showText(80)
                .text("The diesel generator burns liquid fuel to make power.")
                .pointAt(front)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(90);

        scene.world().showSection(util.select().fromTo(0, 1, 2, 1, 1, 2), Direction.EAST);
        scene.idle(15);
        scene.overlay().showText(110)
                .text("Fuel comes in through a duct or from canisters put into its GUI; the tank holds 16,000 mB. It takes Diesel by default, a Fluid Identifier in the GUI sets another fuel.")
                .pointAt(util.vector().centerOf(duct))
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(120);

        scene.overlay().showText(110)
                .text("It burns 1 mB per tick. Each mB gives the fuel's combustion energy times the efficiency of its grade: 50%% for medium, 75%% for high and 10%% for aviation grade.")
                .pointAt(top)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(120);
        scene.overlay().showText(80)
                .colored(PonderPalette.RED)
                .text("Low-grade and gaseous fuels do not work in it at all.")
                .pointAt(top)
                .placeNearTarget();
        scene.idle(90);

        scene.overlay().showControls(top, Pointing.DOWN, 50).rightClick();
        scene.idle(10);
        // isOn plus fuel in the tank makes the model shake (DieselVisual / RenderDiesel); wasOn,
        // which starts the engine sound, stays false
        scene.world().modifyBlockEntity(diesel, BlockEntityMachineDiesel.class, be -> {
            be.isOn = true;
            be.tank.setFill(16000);
        });
        scene.overlay().showText(80)
                .text("Press the button in its GUI to switch it on.")
                .pointAt(top)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(90);
        scene.overlay().showText(100)
                .colored(PonderPalette.BLUE)
                .text("Diesel gives 1,027 HE per tick, Gasoline 1,132 HE, Kerosene only 385 HE.")
                .pointAt(top)
                .placeNearTarget();
        scene.idle(110);

        // the cable and the lever are on the far sides: turn the camera round
        scene.rotateCameraY(180);
        scene.idle(30);
        scene.world().showSection(util.select().fromTo(3, 1, 2, 4, 1, 2), Direction.WEST);
        scene.idle(15);
        scene.overlay().showText(80)
                .text("Power goes out on every side into cables.")
                .pointAt(util.vector().centerOf(cable))
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(90);

        scene.world().showSection(util.select().position(lever), Direction.DOWN);
        scene.idle(15);
        scene.world().toggleRedstonePower(util.select().position(lever));
        scene.effects().indicateRedstone(lever);
        scene.overlay().showText(80)
                .colored(PonderPalette.RED)
                .text("A redstone signal stops it.")
                .pointAt(util.vector().centerOf(lever))
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(90);
        scene.world().toggleRedstonePower(util.select().position(lever));
        scene.idle(10);

        scene.rotateCameraY(-180);
        scene.idle(30);
        scene.overlay().showText(110)
                .text("Its exhaust smoke can be piped out through ducts to a smokestack. When its small smoke buffer is full and the smoke has nowhere to go, it pollutes the air.")
                .pointAt(top)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(120);
        scene.markAsFinished();
    }

    // ---- industrial combustion engine ----------------------------------------------------------

    public static void combustionEngine(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title("combustion_engine", "Running an Industrial Combustion Engine");
        scene.configureBasePlate(0, 0, 8);
        scene.scaleSceneView(0.8f);
        scene.showBasePlate();
        scene.idle(10);
        // core facing north: cells x 1..6, y 1..2, z 3..4 (multiblock_layouts), front = north side;
        // ports: (2,1,3) and (4,1,3) on their north faces, (2,1,4) and (4,1,4) on their south faces
        BlockPos core = util.grid().at(3, 1, 3);
        BlockPos duct = util.grid().at(2, 1, 2);
        BlockPos cable = util.grid().at(4, 1, 2);
        BlockPos[] ports = {
                util.grid().at(2, 1, 3), util.grid().at(4, 1, 3),
                util.grid().at(2, 1, 4), util.grid().at(4, 1, 4)
        };
        Vec3 front = util.vector().of(4.0, 2.0, 3.0);
        Vec3 top = util.vector().of(4.0, 3.0, 4.0);
        rewire(scene, duct, "fluid_pipe", Direction.NORTH, Direction.SOUTH);
        rewire(scene, cable, "cable", Direction.NORTH, Direction.SOUTH);
        rewire(scene, util.grid().at(4, 1, 1), "cable", Direction.NORTH, Direction.SOUTH);
        rewire(scene, util.grid().at(4, 1, 0), "cable", Direction.NORTH, Direction.SOUTH);

        scene.world().showSection(util.select().position(core), Direction.DOWN);
        scene.idle(20);
        scene.overlay().showText(80)
                .text("The industrial combustion engine burns liquid fuel to make power.")
                .pointAt(front)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(90);

        // playersUsing > 0 swings the hatch open (BlockEntityMachineCombustionEngine#tickClient)
        scene.overlay().showControls(top, Pointing.DOWN, 70).rightClick().withItem(item("piston_set_steel"));
        scene.world().modifyBlockEntity(core, BlockEntityMachineCombustionEngine.class, be -> be.playersUsing = 1);
        scene.idle(10);
        scene.overlay().showText(90)
                .text("It needs pistons to run: put a piston set into its GUI. Without pistons it doesn't work.")
                .pointAt(top)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(103);
        scene.overlay().showText(120)
                .colored(PonderPalette.BLUE)
                .text("The set decides how well each fuel grade burns: steel suits low-grade fuel, high-speed steel medium, desh high grade. Starmetal is good at all of them and the only set that burns gaseous fuel.")
                .pointAt(top)
                .placeNearTarget();
        scene.idle(130);
        scene.world().modifyBlockEntity(core, BlockEntityMachineCombustionEngine.class, be -> be.playersUsing = 0);
        scene.idle(10);

        scene.overlay().showText(100)
                .text("Its tank holds 24,000 mB. It takes Diesel by default; a Fluid Identifier in the GUI sets another fuel.")
                .pointAt(front)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(110);

        scene.overlay().showControls(top, Pointing.DOWN, 50).rightClick();
        scene.idle(10);
        scene.overlay().showText(100)
                .text("Set the throttle in the GUI from 0 to 30 and switch it on. At throttle 30 it burns 6 mB of fuel per tick.")
                .pointAt(top)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(110);
        scene.overlay().showText(110)
                .colored(PonderPalette.GREEN)
                .text("Diesel at throttle 30 gives 8,220 HE per tick with desh pistons, but only 2,055 HE with steel ones.")
                .pointAt(top)
                .placeNearTarget();
        scene.idle(120);

        for (BlockPos port : ports)
            scene.overlay().chaseBoundingBoxOutline(PonderPalette.GREEN, port, new AABB(port), 210);
        scene.world().showSection(util.select().fromTo(2, 1, 1, 2, 1, 2), Direction.SOUTH);
        scene.world().showSection(util.select().fromTo(4, 1, 0, 4, 1, 2), Direction.SOUTH);
        scene.idle(15);
        scene.overlay().showText(200)
                .text("Fuel goes in and power comes out through four ports: two on each long side of its bottom layer.")
                .pointAt(util.vector().centerOf(cable))
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(50);
        // the other two ports are on the back (south): turn round to them and back again
        scene.rotateCameraY(180);
        scene.idle(80);
        scene.rotateCameraY(-180);
        scene.idle(80);

        scene.overlay().showText(110)
                .colored(PonderPalette.RED)
                .text("Exhaust smoke leaves through the same ports: pipe it to a smokestack. When its small smoke buffer is full and the smoke has nowhere to go, it pollutes the air.")
                .pointAt(util.vector().centerOf(duct))
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(120);
        scene.markAsFinished();
    }

    // ---- solar tower boiler + heliostat mirrors ------------------------------------------------

    /** Heliostat mirrors of the scene, all on the plate (y = 1). */
    private static final int[][] MIRRORS = {
            {2, 2}, {6, 2}, {2, 6}, {6, 6},
            {2, 1}, {6, 1}, {1, 2}, {7, 2}, {1, 6}, {7, 6}, {2, 7}, {6, 7},
            {4, 0}, {8, 4}, {4, 8}
    };

    /** Points a mirror at the tool's target (boiler core + 1, as ItemMirrorTool stores it). */
    private static void aim(SceneBuilder scene, BlockPos mirror, BlockPos target, boolean sun) {
        scene.world().modifyBlockEntity(mirror, BlockEntitySolarMirror.class, be -> {
            be.tX = target.getX();
            be.tY = target.getY();
            be.tZ = target.getZ();
            be.isOn = sun;
        });
    }

    public static void solarBoiler(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title("solar_boiler", "Boiling Water with Sunlight");
        scene.configureBasePlate(0, 0, 9);
        scene.scaleSceneView(0.6f); // tower + texts anchored at its top
        scene.setSceneOffsetY(-1f);
        scene.showBasePlate();
        scene.idle(10);
        // boiler core (4,4,4): cells x 3..5, y 4..6, z 3..5 on four concrete legs;
        // ports: bottom face of (4,4,4) and top face of (4,6,4) (multiblock_layouts)
        BlockPos core = util.grid().at(4, 4, 4);
        BlockPos target = core.above(); // ItemMirrorTool#useOn stores boilerCore.above()
        BlockPos inlet = util.grid().at(4, 3, 4);
        BlockPos outlet = util.grid().at(4, 7, 4);
        Vec3 boilerFront = util.vector().of(4.5, 5.5, 3.0);
        Vec3 boilerTop = util.vector().of(4.5, 7.0, 4.5);
        BlockPos first = util.grid().at(2, 1, 2);
        BlockPos second = util.grid().at(6, 1, 2);
        rewire(scene, inlet, "fluid_pipe", Direction.UP, Direction.DOWN);
        rewire(scene, util.grid().at(4, 2, 4), "fluid_pipe", Direction.UP, Direction.DOWN);
        rewire(scene, util.grid().at(4, 1, 4), "fluid_pipe", Direction.UP, Direction.WEST);
        for (int x = 1; x <= 3; x++)
            rewire(scene, util.grid().at(x, 1, 4), "fluid_pipe", Direction.EAST, Direction.WEST);
        rewire(scene, outlet, "fluid_pipe", Direction.DOWN, Direction.EAST);
        for (int x = 5; x <= 8; x++)
            rewire(scene, util.grid().at(x, 7, 4), "fluid_pipe", Direction.EAST, Direction.WEST);

        for (int x = 3; x <= 5; x += 2)
            for (int z = 3; z <= 5; z += 2)
                scene.world().showSection(util.select().fromTo(x, 1, z, x, 3, z), Direction.UP);
        scene.idle(10);
        scene.world().showSection(util.select().position(core), Direction.DOWN);
        scene.idle(20);
        scene.overlay().showText(100)
                .text("The solar tower boiler boils water with sunlight that heliostat mirrors reflect onto it. It stands high up on a tower.")
                .pointAt(boilerFront)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(110);

        for (int[] m : MIRRORS)
            scene.world().showSection(util.select().position(m[0], 1, m[1]), Direction.DOWN);
        scene.idle(20);

        scene.overlay().showControls(boilerFront, Pointing.RIGHT, 60).rightClick().withItem(item("mirror_tool"));
        scene.idle(10);
        scene.overlay().showText(90)
                .text("To aim the mirrors, right-click the boiler with a Mirror Adjustment Tool. The tool remembers its position.")
                .pointAt(boilerFront)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(100);

        scene.overlay().showControls(util.vector().topOf(first), Pointing.DOWN, 40).rightClick().withItem(item("mirror_tool"));
        scene.idle(15);
        aim(scene, first, target, false);
        scene.idle(25);
        scene.overlay().showControls(util.vector().topOf(second), Pointing.DOWN, 40).rightClick().withItem(item("mirror_tool"));
        scene.idle(15);
        aim(scene, second, target, false);
        scene.overlay().showText(90)
                .text("Then right-click every mirror with the tool: it turns towards the boiler.")
                .pointAt(util.vector().topOf(second))
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(40);
        for (int[] m : MIRRORS) {
            aim(scene, util.grid().at(m[0], 1, m[1]), target, false);
            scene.idle(2);
        }
        scene.idle(30);

        // ItemMirrorTool#backport$useOn: target t = boiler core + 1 (the boiler's centre block);
        // withinReach = sqrt(dx² + dy² + dz²) <= 100, withinAngle = dx² + dz² <= dy²
        scene.overlay().showText(130)
                .colored(PonderPalette.RED)
                .text("The tool only aims a mirror that is at most 100 blocks from the centre of the boiler in a straight line, and lies at least as far below it as it is away to the side (45° or steeper). Otherwise it refuses.")
                .pointAt(util.vector().topOf(util.grid().at(4, 1, 0)))
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(140);

        // isOn makes BlockEntitySolarMirror#tickClient report the mirror to the boiler, whose
        // renderer then draws the light rays (BlockEntitySolarBoiler#secondary)
        for (int[] m : MIRRORS)
            aim(scene, util.grid().at(m[0], 1, m[1]), target, true);
        scene.idle(20);
        scene.overlay().showText(110)
                .text("Mirrors only work in daylight with open sky above them. In full sun each gives 4 heat; less when the sky is darker, as at dusk or in rain, and none at night.")
                .pointAt(util.vector().topOf(first))
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(30);
        scene.rotateCameraY(90); // a look at the mirror field from the side
        scene.idle(90);
        scene.rotateCameraY(-90);
        scene.idle(30);

        scene.world().showSection(util.select().fromTo(0, 1, 4, 4, 3, 4), Direction.DOWN);
        scene.idle(15);
        scene.overlay().showText(110)
                .text("Water comes in through the port in the middle of its bottom or top face. Every 50 heat boils 1 mB of water into 100 mB of steam per tick.")
                .pointAt(util.vector().centerOf(inlet))
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(120);
        scene.overlay().showText(110)
                .colored(PonderPalette.BLUE)
                .text("So it needs at least 13 mirrors in full sun. These 15 give 60 heat: 100 mB of steam per tick.")
                .pointAt(boilerFront)
                .placeNearTarget();
        scene.idle(120);

        scene.world().showSection(util.select().fromTo(4, 7, 4, 8, 7, 4), Direction.DOWN);
        scene.idle(15);
        scene.overlay().showText(110)
                .colored(PonderPalette.GREEN)
                .text("The steam leaves through the same two ports. Pipe it to a steam turbine to make power; the steam scenes show how.")
                .pointAt(util.vector().centerOf(outlet))
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(120);
        scene.markAsFinished();
    }
}
