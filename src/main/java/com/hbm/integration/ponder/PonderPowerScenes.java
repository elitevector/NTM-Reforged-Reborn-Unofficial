// SPDX-FileCopyrightText: 2026 SecretAgent12
// SPDX-License-Identifier: LGPL-3.0-only
// Additional terms under GPL-3.0 section 7 apply: see NOTICE.md

package com.hbm.integration.ponder;

import com.hbm.blockentity.machine.BlockEntityFEL;
import com.hbm.blockentity.machine.BlockEntityMachineIndustrialTurbine;
import com.hbm.blockentity.machine.storage.BlockEntityBatterySocket;
import com.hbm.items.machine.EnumWavelengths;
import com.hbm.lib.Library;
import net.createmod.catnip.math.Pointing;
import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.registration.PonderSceneRegistrationHelper;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.createmod.ponder.api.scene.Selection;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;

/**
 * backport: Ponder storyboards for power and energy machines: the FEL and SILEX (Bob's World-in-a-Jar
 * lesson cannery.silex, texts verbatim and in his order) and the basics of the NTM power grid
 * (the steam cycle moved to PonderSteamScenes). The English texts here are only Ponder's
 * defaults; the game shows hbm.ponder.&lt;scene&gt;.header / .text_N.
 */
public final class PonderPowerScenes {
    private PonderPowerScenes() {}

    /** FEL beam shown in the scene ends at the plate edge (x = 0): the renderer draws distance - 3 blocks. */
    private static final int BEAM_TO_EDGE = 12;
    /** First block of the test wall seen from the FEL (wall at x = 7, FEL core at x = 11). */
    private static final int BEAM_TO_WALL = 4;

    public static void register(PonderSceneRegistrationHelper<ResourceLocation> helper) {
        helper.forComponents(Library.id("machine_silex"), Library.id("machine_fel"))
                .addStoryBoard("silex_fel", PonderPowerScenes::silexFel);
        helper.forComponents(Library.id("cable"), Library.id("cable_switch"), Library.id("network_separator"),
                        Library.id("red_cable_gauge"), Library.id("machine_battery_socket"))
                .addStoryBoard("power_grid", PonderPowerScenes::powerGrid);
    }

    private static ItemStack stack(String id) {
        return new ItemStack(BuiltInRegistries.ITEM.get(Library.id(id)));
    }

    private static BlockState block(String id) {
        return BuiltInRegistries.BLOCK.get(Library.id(id)).defaultBlockState();
    }

    /**
     * Ponder places the schematic with StructureTemplate#placeInWorld, which reshapes every block; on
     * a client level CableBlock / FluidPipeBlock#updateShape (PhysicalGraph#predictArm) drop the arms
     * whose neighbour is air, i.e. arms into multiblock cells (only cores are in the schematic). This
     * sets the intended state again (SchematicLevel#setBlock runs no shape updates): only the listed
     * arms, everything else off. Call before the block is shown.
     */
    private static void rewire(SceneBuilder scene, BlockPos pos, String id, Direction... arms) {
        BlockState state = block(id);
        for (Direction dir : Direction.values())
            state = state.setValue(PipeBlock.PROPERTY_BY_DIRECTION.get(dir), false);
        for (Direction dir : arms)
            state = state.setValue(PipeBlock.PROPERTY_BY_DIRECTION.get(dir), true);
        scene.world().setBlock(pos, state, false);
    }

    private static void cable(SceneBuilder scene, BlockPos pos, Direction... arms) {
        rewire(scene, pos, "cable", arms);
    }

    private static void duct(SceneBuilder scene, BlockPos pos, Direction... arms) {
        rewire(scene, pos, "fluid_pipe", arms);
    }

    // ---------------------------------------------------------------- FEL & SILEX (cannery.silex)

    /** Drives the FEL's beam renderer: it draws while isOn, mode != NULL and power is high enough. */
    private static void beam(SceneBuilder scene, BlockPos fel, EnumWavelengths mode, int distance) {
        scene.world().modifyBlockEntity(fel, BlockEntityFEL.class, be -> {
            be.isOn = mode != EnumWavelengths.NULL;
            be.power = be.isOn ? BlockEntityFEL.maxPower : 0L;
            be.mode = mode;
            be.distance = distance;
        });
    }

    public static void silexFel(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title("silex_fel", "FEL & SILEX");
        // Bob's jar is a 17 x 5 strip: a square plate config of 17 centred on z 0..4, no square shadow
        scene.configureBasePlate(0, -6, 17);
        scene.removeShadow();
        scene.scaleSceneView(0.55f);
        scene.showBasePlate();
        scene.idle(0xa);

        BlockPos fel = util.grid().at(11, 1, 2);
        BlockPos silex = util.grid().at(5, 1, 2);
        BlockPos silex2 = util.grid().at(1, 1, 2);
        Selection wall = util.select().fromTo(7, 1, 1, 7, 3, 3);

        // arms into the SILEX ports, the FEL power port and along the duct lines (see rewire)
        cable(scene, util.grid().at(16, 2, 2), Direction.WEST, Direction.DOWN);
        cable(scene, util.grid().at(16, 1, 2), Direction.UP);
        duct(scene, util.grid().at(5, 2, 0), Direction.SOUTH, Direction.DOWN);
        duct(scene, util.grid().at(5, 1, 0), Direction.UP, Direction.EAST);
        duct(scene, util.grid().at(6, 1, 0), Direction.WEST, Direction.EAST);
        duct(scene, util.grid().at(1, 2, 0), Direction.SOUTH, Direction.DOWN);
        duct(scene, util.grid().at(1, 1, 0), Direction.UP, Direction.EAST);
        duct(scene, util.grid().at(2, 1, 0), Direction.WEST, Direction.EAST);
        duct(scene, util.grid().at(3, 1, 0), Direction.WEST, Direction.EAST);
        duct(scene, util.grid().at(4, 1, 0), Direction.WEST, Direction.EAST);
        scene.world().showSection(util.select().position(fel), Direction.DOWN);
        scene.world().showSection(util.select().fromTo(16, 1, 2, 16, 2, 2), Direction.WEST);
        scene.idle(20);
        scene.overlay().showText(90)
                .text("The Free Electron Laser (FEL) uses energy and a laser crystal to create a powerful laser beam.")
                .pointAt(util.vector().topOf(util.grid().at(12, 3, 2)))
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(103);

        // the five crystals, weakest to strongest, as in Bob's lesson
        String[] crystals = {"laser_crystal_co2", "laser_crystal_bismuth", "laser_crystal_cmb", "laser_crystal_dnt",
                "laser_crystal_digamma"};
        EnumWavelengths[] modes = {EnumWavelengths.IR, EnumWavelengths.VISIBLE, EnumWavelengths.UV,
                EnumWavelengths.GAMMA, EnumWavelengths.DRX};
        for (int i = 0; i < crystals.length; i++) {
            scene.overlay().showControls(util.vector().topOf(util.grid().at(12, 3, 2)), Pointing.DOWN, 25)
                    .rightClick()
                    .withItem(stack(crystals[i]));
            scene.idle(5);
            beam(scene, fel, modes[i], BEAM_TO_EDGE);
            scene.idle(30);
        }
        beam(scene, fel, EnumWavelengths.NULL, 0);
        scene.idle(15);

        scene.world().showSection(wall, Direction.DOWN);
        scene.idle(20);
        beam(scene, fel, EnumWavelengths.UV, BEAM_TO_WALL);
        scene.overlay().showText(90)
                .colored(PonderPalette.RED)
                .text("Be careful, as the laser will burn/melt through weaker blocks...")
                .pointAt(util.vector().blockSurface(util.grid().at(7, 2, 2), Direction.EAST))
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(30);
        scene.world().setBlock(util.grid().at(7, 2, 2), Blocks.FIRE.defaultBlockState(), false);
        scene.idle(10);
        scene.world().setBlock(util.grid().at(7, 2, 2), Blocks.AIR.defaultBlockState(), false);
        beam(scene, fel, EnumWavelengths.UV, BEAM_TO_EDGE);
        scene.idle(60);

        scene.world().setBlocks(wall, block("brick_concrete"), true);
        beam(scene, fel, EnumWavelengths.UV, BEAM_TO_WALL);
        scene.idle(10);
        scene.overlay().showText(70)
                .text("...but not blast-proof ones.")
                .pointAt(util.vector().blockSurface(util.grid().at(7, 2, 2), Direction.EAST))
                .placeNearTarget();
        scene.idle(80);
        scene.world().hideSection(wall, Direction.UP);
        beam(scene, fel, EnumWavelengths.UV, BEAM_TO_EDGE);
        scene.idle(20);
        beam(scene, fel, EnumWavelengths.NULL, 0);
        scene.idle(10);

        scene.world().showSection(util.select().position(silex), Direction.DOWN);
        scene.idle(20);
        scene.overlay().showText(110)
                .text("The FEL is used to power the Laser Isotope Separation Chamber (SILEX). The FEL and SILEX have to be at least two blocks apart.")
                .pointAt(util.vector().of(7.0, 2.5, 2.5))
                .placeNearTarget()
                .attachKeyFrame();
        // the two-block gap between the SILEX (x 4..6) and the FEL (x 9..15)
        scene.overlay().chaseBoundingBoxOutline(PonderPalette.GREEN, "fel_gap", new AABB(7, 1, 1, 9, 4, 4), 110);
        scene.idle(120);
        scene.overlay().showText(100)
                .colored(PonderPalette.RED)
                .text("The laser has to enter through the glass openings of the SILEX. Aiming it wrong could destroy it.")
                .pointAt(util.vector().blockSurface(util.grid().at(6, 2, 2), Direction.EAST))
                .placeNearTarget();
        scene.idle(110);
        scene.overlay().showText(90)
                .text("The openings on the sides can be used to connect fluid ducts to the SILEX.")
                .pointAt(util.vector().blockSurface(util.grid().at(5, 2, 1), Direction.NORTH))
                .placeNearTarget();
        scene.idle(100);

        scene.world().showSection(util.select().fromTo(5, 1, 0, 7, 2, 0), Direction.SOUTH);
        scene.idle(20);
        beam(scene, fel, EnumWavelengths.UV, BEAM_TO_EDGE);
        scene.idle(10);
        scene.overlay().showText(100)
                .text("In addition to the two connectors on the sides, there is a third hidden connector at the bottom from which items can be extracted.")
                .pointAt(util.vector().of(5.5, 1.0, 1.0))
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(110);
        scene.overlay().showText(100)
                .colored(PonderPalette.BLUE)
                .text("Each recipe requires a specific laser type. Using a stronger type than required will process items faster.")
                .pointAt(util.vector().topOf(util.grid().at(12, 3, 2)))
                .placeNearTarget();
        scene.idle(110);

        scene.world().showSection(util.select().position(silex2), Direction.DOWN);
        scene.idle(10);
        duct(scene, util.grid().at(5, 1, 0), Direction.UP, Direction.EAST, Direction.WEST);
        scene.world().showSection(util.select().fromTo(1, 1, 0, 4, 2, 0), Direction.SOUTH);
        scene.idle(15);
        scene.overlay().showText(100)
                .text("One FEL can supply up to 5 SILEX. Each SILEX has to be one block apart from one another.")
                .pointAt(util.vector().topOf(util.grid().at(3, 0, 2)))
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(110);
        scene.markAsFinished();
    }

    // ---------------------------------------------------------------- power grid

    private static void battery(SceneBuilder scene, BlockPos socket) {
        ItemStack battery = stack("battery_pack_battery_redstone");
        scene.world().modifyBlockEntity(socket, BlockEntityBatterySocket.class, be -> be.syncStack = battery.copy());
    }

    public static void powerGrid(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title("power_grid", "Power Grid Basics");
        scene.configureBasePlate(0, 0, 12);
        scene.scaleSceneView(0.75f);
        scene.showBasePlate();
        scene.idle(10);

        BlockPos left = util.grid().at(0, 1, 5);
        BlockPos right = util.grid().at(10, 1, 5);
        BlockPos lever = util.grid().at(0, 1, 4);
        BlockPos gauge = util.grid().at(3, 1, 5);
        BlockPos power = util.grid().at(4, 1, 5);
        // network separator: core (7,1,5), intake end (6,1,5), output end (8,1,5)
        BlockPos separator = util.grid().at(7, 1, 5);
        BlockPos intake = util.grid().at(6, 1, 5);
        BlockPos output = util.grid().at(8, 1, 5);

        // arms into the socket ports and the separator's end cells (see rewire)
        cable(scene, util.grid().at(2, 1, 5), Direction.WEST, Direction.EAST);
        cable(scene, util.grid().at(5, 1, 5), Direction.WEST, Direction.EAST);
        cable(scene, util.grid().at(9, 1, 5), Direction.WEST, Direction.EAST);
        scene.world().showSection(util.select().position(left), Direction.DOWN);
        scene.idle(15);
        scene.overlay().showControls(util.vector().topOf(util.grid().at(0, 2, 5)), Pointing.DOWN, 30)
                .rightClick()
                .withItem(stack("battery_pack_battery_redstone"));
        scene.idle(10);
        battery(scene, left);
        scene.overlay().showText(80)
                .text("The battery socket stores HE in the battery you put into it.")
                .pointAt(util.vector().topOf(util.grid().at(1, 2, 6)))
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(90);

        scene.world().showSection(util.select().fromTo(2, 1, 5, 9, 2, 5), Direction.DOWN);
        scene.idle(5);
        scene.world().showSection(util.select().position(right), Direction.DOWN);
        battery(scene, right);
        scene.idle(15);
        scene.overlay().showText(90)
                .text("Red copper cables connect generators, machines and storage. Everything joined by cables is one power network.")
                .pointAt(util.vector().centerOf(util.grid().at(2, 1, 5)))
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(100);

        scene.overlay().showText(110)
                .text("Each socket has two modes, set in its GUI: one for no redstone signal and one for an active signal. A mode is charge, charge and discharge, discharge, or off.")
                .pointAt(util.vector().topOf(util.grid().at(0, 2, 5)))
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(120);

        scene.world().showSection(util.select().position(lever), Direction.DOWN);
        scene.idle(15);
        scene.world().toggleRedstonePower(util.select().position(lever));
        scene.effects().indicateRedstone(lever);
        scene.idle(10);
        scene.overlay().showText(100)
                .text("By default a socket charges without a signal and discharges with one. Here the lever makes the left socket feed the line.")
                .pointAt(util.vector().centerOf(lever))
                .placeNearTarget();
        scene.idle(110);

        scene.overlay().showText(110)
                .text("The priority button sets the charge priority: Low, Normal or High. Receivers with a higher priority get power first; machines count as Normal.")
                .pointAt(util.vector().topOf(util.grid().at(10, 2, 5)))
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(120);
        scene.overlay().showText(100)
                .colored(PonderPalette.BLUE)
                .text("Low, the default, suits most grids: batteries only store the surplus and never take power away from machines.")
                .pointAt(util.vector().topOf(util.grid().at(10, 2, 5)))
                .placeNearTarget();
        scene.idle(110);

        scene.overlay().showText(100)
                .text("The power gauge works as a piece of cable. Look at it to see how much HE per tick and per second flows through its network.")
                .pointAt(util.vector().blockSurface(gauge, Direction.NORTH))
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(110);

        scene.overlay().showControls(util.vector().topOf(power), Pointing.DOWN, 30).rightClick();
        scene.idle(10);
        scene.world().modifyBlock(power, s -> s.setValue(BlockStateProperties.OPEN, false), false);
        scene.overlay().showText(100)
                .colored(PonderPalette.RED)
                .text("Right-click the power switch to turn it off. A switch that is off cuts the line into two separate networks.")
                .pointAt(util.vector().topOf(power))
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(110);
        scene.overlay().showControls(util.vector().topOf(power), Pointing.DOWN, 30).rightClick();
        scene.idle(10);
        scene.world().modifyBlock(power, s -> s.setValue(BlockStateProperties.OPEN, true), false);
        scene.idle(20);

        // NetworkSeparatorBlock / BlockEntityNetworkSeparator: POWER_IN only at the intake end, POWER_OUT only at the
        // output end, so the two sides stay separate networks; limit (default 1000 HE/t) and priority in the GUI
        scene.overlay().showLine(PonderPalette.GREEN, util.vector().centerOf(util.grid().at(5, 1, 5)), util.vector().centerOf(util.grid().at(9, 1, 5)), 110);
        scene.overlay().showText(110)
                .text("The network separator joins two networks without merging them into one: power goes in at one end and comes out of the other.")
                .pointAt(util.vector().blockSurface(intake, Direction.WEST))
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(120);
        scene.overlay().showText(110)
                .text("It passes no more than its limit, 1000 HE/t by default. Set the limit and its priority in its GUI, and look at it to see how much it passes.")
                .pointAt(util.vector().topOf(separator.above()))
                .placeNearTarget();
        scene.idle(120);
        scene.overlay().showText(100)
                .colored(PonderPalette.RED)
                .text("A redstone signal to any of its lower blocks switches it off.")
                .pointAt(util.vector().blockSurface(output, Direction.NORTH))
                .placeNearTarget();
        scene.idle(110);
        scene.markAsFinished();
    }
}
