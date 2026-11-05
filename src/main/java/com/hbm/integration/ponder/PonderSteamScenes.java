// SPDX-FileCopyrightText: 2026 SecretAgent12
// SPDX-License-Identifier: LGPL-3.0-only
// Additional terms under GPL-3.0 section 7 apply: see NOTICE.md

package com.hbm.integration.ponder;

import com.hbm.blockentity.machine.BlockEntityChungus;
import com.hbm.blockentity.machine.BlockEntityMachineIndustrialTurbine;
import com.hbm.lib.Library;
import net.createmod.catnip.math.Pointing;
import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.registration.PonderSceneRegistrationHelper;
import net.createmod.ponder.api.registration.PonderTagRegistrationHelper;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * backport: Ponder storyboards for steam power: one scene per steam turbine (industrial steam turbine,
 * steam engine, Leviathan steam turbine) and the steam cycle overview (boiler, turbine, condenser), which
 * is registered last for every block that takes part in it. Also the "Steam" Ponder tag that groups them
 * in the Ponder index. The English texts here are only Ponder's defaults; the game shows
 * hbm.ponder.&lt;scene&gt;.header / .text_N and hbm.ponder.tag.steam / .description.
 */
public final class PonderSteamScenes {
    private PonderSteamScenes() {}

    public static final ResourceLocation TAG_STEAM = Library.id("steam");

    /** Every block of the steam cycle, in the order they appear in the Ponder tag. */
    private static final String[] PARTICIPANTS = {"machine_boiler", "machine_industrial_turbine", "machine_steam_engine",
            "machine_chungus", "machine_condenser", "machine_condenser_powered", "machine_tower_small",
            "machine_tower_large"};

    public static void register(PonderSceneRegistrationHelper<ResourceLocation> helper) {
        helper.forComponents(Library.id("machine_industrial_turbine"))
                .addStoryBoard("industrial_turbine", PonderSteamScenes::industrialTurbine);
        helper.forComponents(Library.id("machine_steam_engine"))
                .addStoryBoard("steam_engine", PonderSteamScenes::steamEngine);
        helper.forComponents(Library.id("machine_chungus"))
                .addStoryBoard("leviathan_turbine", PonderSteamScenes::leviathanTurbine);
        // the overview comes last at every participant (the boiler / condenser / tower scenes register first)
        helper.forComponents(participants())
                .addStoryBoard("steam_cycle", PonderSteamScenes::steamCycle);
    }

    public static void registerTags(PonderTagRegistrationHelper<ResourceLocation> helper) {
        helper.registerTag(TAG_STEAM)
                .addToIndex()
                .item(BuiltInRegistries.ITEM.get(Library.id("machine_industrial_turbine")), true, false)
                .title("Steam")
                .description("Making steam and turning it into power")
                .register();
        var tag = helper.addToTag(TAG_STEAM);
        for (ResourceLocation id : participants())
            tag.add(id);
    }

    private static ResourceLocation[] participants() {
        ResourceLocation[] ids = new ResourceLocation[PARTICIPANTS.length];
        for (int i = 0; i < ids.length; i++)
            ids[i] = Library.id(PARTICIPANTS[i]);
        return ids;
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

    // ---------------------------------------------------------------- industrial steam turbine

    public static void industrialTurbine(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title("industrial_turbine", "The Industrial Steam Turbine");
        scene.configureBasePlate(0, 0, 9);
        scene.scaleSceneView(0.8f);
        scene.showBasePlate();
        scene.idle(10);

        // facing north: cells x 3..5, y 1..3, z 1..7; lever (compressor) at the front, power port at the back
        BlockPos turbine = util.grid().at(4, 1, 4);
        BlockPos lever = util.grid().at(4, 2, 1);
        duct(scene, util.grid().at(2, 1, 1), Direction.EAST, Direction.WEST);
        duct(scene, util.grid().at(1, 1, 1), Direction.EAST);
        duct(scene, util.grid().at(6, 1, 5), Direction.WEST, Direction.EAST);
        duct(scene, util.grid().at(7, 1, 5), Direction.WEST);
        cable(scene, util.grid().at(4, 2, 8), Direction.NORTH, Direction.DOWN);
        cable(scene, util.grid().at(4, 1, 8), Direction.UP);

        scene.world().showSection(util.select().position(turbine), Direction.DOWN);
        scene.idle(0x14);
        scene.overlay().showText(100)
                .text("The industrial steam turbine turns steam into power: every 100 mB of steam gives 200 HE and leaves 1 mB of low-pressure steam.")
                .pointAt(util.vector().topOf(util.grid().at(4, 3, 4)))
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(110);
        scene.overlay().showText(90)
                .colored(PonderPalette.BLUE)
                .text("It works at 100%% efficiency, more than the steam engine and the Leviathan turbine with their 85%%.")
                .pointAt(util.vector().topOf(util.grid().at(4, 3, 4)))
                .placeNearTarget();
        scene.idle(103);

        scene.world().showSection(util.select().fromTo(1, 1, 1, 2, 1, 1), Direction.EAST);
        scene.world().showSection(util.select().fromTo(6, 1, 5, 7, 1, 5), Direction.WEST);
        scene.idle(15);
        scene.overlay().showText(100)
                .text("The fluid ports sit low on both sides and two on top. Each one takes steam in and lets the used steam out.")
                .pointAt(util.vector().centerOf(util.grid().at(2, 1, 1)))
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(110);

        scene.world().showSection(util.select().fromTo(4, 1, 8, 4, 2, 8), Direction.NORTH);
        scene.idle(15);
        scene.overlay().showText(70)
                .text("Power comes out at the back end.")
                .pointAt(util.vector().centerOf(util.grid().at(4, 2, 8)))
                .placeNearTarget();
        scene.idle(80);

        scene.world().modifyBlockEntity(turbine, BlockEntityMachineIndustrialTurbine.class, be -> be.spin = 0.15);
        scene.idle(30);
        scene.world().modifyBlockEntity(turbine, BlockEntityMachineIndustrialTurbine.class, be -> be.spin = 0.6);
        scene.overlay().showText(100)
                .text("Steam first spins up the flywheel. The faster it spins, the more power the turbine gives out each tick, so it needs a while to reach full output.")
                .pointAt(util.vector().topOf(util.grid().at(4, 3, 6)))
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(110);
        scene.overlay().showText(80)
                .text("Each tick it uses up to a fifth of the steam in its tank.")
                .pointAt(util.vector().topOf(util.grid().at(4, 3, 4)))
                .placeNearTarget();
        scene.idle(90);

        scene.world().modifyBlockEntity(turbine, BlockEntityMachineIndustrialTurbine.class, be -> be.spin = 0.0);
        scene.idle(20);
        scene.overlay().showControls(util.vector().blockSurface(lever, Direction.NORTH), Pointing.RIGHT, 40)
                .rightClick();
        scene.idle(10);
        scene.overlay().showText(110)
                .text("Right-click the lever at the front to switch the compressor: steam, dense, super dense or ultra dense steam, then back to steam. This only works while the turbine is idle.")
                .pointAt(util.vector().blockSurface(lever, Direction.NORTH))
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(120);
        scene.overlay().showText(120)
                .text("Each grade leaves the next lower one: 1 mB of ultra dense steam gives 120 HE and 10 mB of super dense steam, super dense gives 18 HE and 10 mB of dense, dense gives 2 HE and 10 mB of steam.")
                .pointAt(util.vector().blockSurface(lever, Direction.NORTH))
                .placeNearTarget();
        scene.idle(130);
        scene.overlay().showText(100)
                .text("The input tank holds 750000 mB of steam; every step up shrinks both tanks to a tenth.")
                .pointAt(util.vector().topOf(util.grid().at(4, 3, 4)))
                .placeNearTarget();
        scene.idle(110);
        scene.markAsFinished();
    }

    // ---------------------------------------------------------------- steam engine

    public static void steamEngine(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title("steam_engine", "The Steam Engine");
        scene.configureBasePlate(0, 0, 7);
        scene.scaleSceneView(0.9f);
        {
            scene.showBasePlate();
            scene.idle(10);
        }

        // facing west: cells x 0..6, y 1..2, z 2..4; ports on the north faces of (0..2, 2, 2)
        BlockPos engine = util.grid().at(1, 1, 3);
        duct(scene, util.grid().at(2, 2, 1), Direction.SOUTH, Direction.UP);
        duct(scene, util.grid().at(2, 3, 1), Direction.DOWN);
        duct(scene, util.grid().at(1, 2, 1), Direction.SOUTH, Direction.NORTH);
        duct(scene, util.grid().at(1, 2, 0), Direction.SOUTH);
        cable(scene, util.grid().at(0, 2, 1), Direction.SOUTH, Direction.DOWN);
        cable(scene, util.grid().at(0, 1, 1), Direction.UP);

        scene.world().showSection(util.select().position(engine), Direction.DOWN);
        scene.idle(20);
        scene.overlay().showText(90)
                .text("The steam engine turns steam into power. It runs on plain steam only.")
                .pointAt(util.vector().topOf(util.grid().at(3, 2, 3)))
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(100);
        scene.overlay().showText(100)
                .text("Every 100 mB of steam gives 170 HE, an efficiency of 85%%, and leaves 1 mB of low-pressure steam.")
                .pointAt(util.vector().topOf(util.grid().at(3, 2, 3)))
                .placeNearTarget();
        scene.idle(110);

        scene.world().showSection(util.select().fromTo(0, 1, 0, 2, 3, 1), Direction.SOUTH);
        scene.idle(15);
        scene.overlay().showText(110)
                .text("Its three connectors sit high on one long side. Each takes steam in and gives out low-pressure steam and power.")
                .pointAt(util.vector().blockSurface(util.grid().at(1, 2, 2), Direction.NORTH))
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(120);
        scene.overlay().showText(110)
                .colored(PonderPalette.RED)
                .text("It holds 2000 mB of steam but only 20 mB of low-pressure steam, and stops as soon as that is full. Keep it drained.")
                .pointAt(util.vector().centerOf(util.grid().at(1, 2, 1)))
                .placeNearTarget();
        scene.idle(120);
        scene.overlay().showText(100)
                .text("That limits it to 2000 mB of steam and 3400 HE per tick.")
                .pointAt(util.vector().topOf(util.grid().at(3, 2, 3)))
                .placeNearTarget();
        scene.idle(110);
        scene.overlay().showText(100)
                .colored(PonderPalette.BLUE)
                .text("It has no flywheel and no compressor lever: its power follows the steam supply right away.")
                .pointAt(util.vector().topOf(util.grid().at(3, 2, 3)))
                .placeNearTarget();
        scene.idle(110);
        scene.markAsFinished();
    }

    // ---------------------------------------------------------------- Leviathan steam turbine

    /** The fan runs while the client tick sees turnTimer > 0 (server-side); keep the public speed up instead. */
    private static void fanIdle(SceneBuilder scene, BlockPos core, int ticks) {
        for (int t = 0; t < ticks; t += 20) {
            scene.world().modifyBlockEntity(core, BlockEntityChungus.class, be -> be.fanAcceleration = 25.0f);
            scene.idle(Math.min(20, ticks - t));
        }
    }

    public static void leviathanTurbine(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title("leviathan_turbine", "The Leviathan Steam Turbine");
        // a 17 x 7 strip: square plate config of 17 centred on z 0..6, no square shadow
        scene.configureBasePlate(0, -5, 17);
        scene.removeShadow();
        scene.scaleSceneView(0.5f);
        scene.showBasePlate();
        scene.idle(10);

        // facing east: cells x 1..15, y 1..5, z 1..5; fluid ports (11,1,1) N, (11,1,5) S, (15,3,3) E;
        // power port (1,1,3) W; compressor lever on cells (12..13, 1..2, 1)
        BlockPos core = util.grid().at(11, 1, 3);
        BlockPos lever = util.grid().at(12, 2, 1);
        duct(scene, util.grid().at(11, 1, 0), Direction.SOUTH, Direction.WEST);
        duct(scene, util.grid().at(10, 1, 0), Direction.EAST);
        duct(scene, util.grid().at(11, 1, 6), Direction.NORTH, Direction.WEST);
        duct(scene, util.grid().at(10, 1, 6), Direction.EAST);
        duct(scene, util.grid().at(16, 3, 3), Direction.WEST, Direction.DOWN);
        duct(scene, util.grid().at(16, 2, 3), Direction.UP, Direction.DOWN);
        duct(scene, util.grid().at(16, 1, 3), Direction.UP);
        cable(scene, util.grid().at(0, 1, 3), Direction.EAST);

        scene.world().showSection(util.select().position(core), Direction.DOWN);
        scene.idle(20);
        scene.overlay().showText(100)
                .text("The Leviathan steam turbine is the largest steam turbine. Every tick it can use up all the steam in its tank.")
                .pointAt(util.vector().topOf(util.grid().at(8, 5, 3)))
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(110);
        scene.overlay().showText(100)
                .text("Its tanks hold 1000000000 mB each, so it can take whatever a huge steam plant delivers.")
                .pointAt(util.vector().topOf(util.grid().at(8, 5, 3)))
                .placeNearTarget();
        scene.idle(110);

        scene.world().showSection(util.select().fromTo(10, 1, 0, 11, 1, 0), Direction.SOUTH);
        scene.world().showSection(util.select().fromTo(10, 1, 6, 11, 1, 6), Direction.NORTH);
        scene.world().showSection(util.select().fromTo(16, 1, 3, 16, 3, 3), Direction.WEST);
        scene.idle(15);
        scene.overlay().showText(100)
                .text("Fluid goes in and out through the ports on both sides near the front and one high up on the front end.")
                .pointAt(util.vector().centerOf(util.grid().at(11, 1, 0)))
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(110);

        scene.world().showSection(util.select().position(0, 1, 3), Direction.EAST);
        scene.idle(15);
        scene.overlay().showText(80)
                .text("Power leaves at the bottom of the far back end.")
                .pointAt(util.vector().centerOf(util.grid().at(0, 1, 3)))
                .placeNearTarget();
        scene.idle(90);

        scene.overlay().showText(100)
                .text("Every 100 mB of steam gives 170 HE, an efficiency of 85%%, and leaves 1 mB of low-pressure steam.")
                .pointAt(util.vector().topOf(util.grid().at(8, 5, 3)))
                .placeNearTarget()
                .attachKeyFrame();
        fanIdle(scene, core, 110);
        scene.overlay().showText(100)
                .colored(PonderPalette.BLUE)
                .text("It has no flywheel: its power follows the steam supply right away.")
                .pointAt(util.vector().topOf(util.grid().at(8, 5, 3)))
                .placeNearTarget();
        fanIdle(scene, core, 110);
        scene.idle(60);

        scene.overlay().showControls(util.vector().blockSurface(lever, Direction.NORTH), Pointing.RIGHT, 40)
                .rightClick();
        scene.idle(10);
        scene.overlay().showText(110)
                .text("The compressor lever on the side near the front switches between the four steam grades, like on the industrial turbine. Here the tanks keep their size.")
                .pointAt(util.vector().blockSurface(lever, Direction.NORTH))
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(120);
        scene.markAsFinished();
    }

    // ---------------------------------------------------------------- steam cycle overview

    public static void steamCycle(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title("steam_cycle", "Boiler, Steam Turbine and Condenser");
        scene.configureBasePlate(0, 0, 9);
        scene.scaleSceneView(0.75f);
        {
            scene.showBasePlate();
            scene.idle(10);
        }

        BlockPos firebox = util.grid().at(2, 1, 2);
        BlockPos boiler = util.grid().at(2, 2, 2);
        BlockPos turbine = util.grid().at(6, 1, 4);
        BlockPos lever = util.grid().at(6, 2, 1);
        BlockPos condenser = util.grid().at(3, 1, 5);

        // arms into boiler / turbine / condenser ports and along the lines (see rewire)
        duct(scene, util.grid().at(4, 2, 2), Direction.WEST, Direction.DOWN);
        duct(scene, util.grid().at(4, 1, 2), Direction.UP, Direction.NORTH);
        duct(scene, util.grid().at(4, 1, 1), Direction.SOUTH, Direction.EAST);
        duct(scene, util.grid().at(4, 1, 5), Direction.EAST, Direction.WEST);
        duct(scene, util.grid().at(2, 1, 5), Direction.EAST, Direction.WEST);
        duct(scene, util.grid().at(1, 1, 5), Direction.EAST, Direction.WEST);
        duct(scene, util.grid().at(0, 1, 5), Direction.EAST, Direction.NORTH);
        duct(scene, util.grid().at(0, 1, 4), Direction.SOUTH, Direction.NORTH);
        duct(scene, util.grid().at(0, 1, 3), Direction.SOUTH, Direction.NORTH);
        duct(scene, util.grid().at(0, 1, 2), Direction.SOUTH, Direction.UP);
        duct(scene, util.grid().at(0, 2, 2), Direction.DOWN, Direction.EAST);
        cable(scene, util.grid().at(6, 2, 8), Direction.NORTH, Direction.DOWN);
        cable(scene, util.grid().at(6, 1, 8), Direction.UP);
        scene.world().showSection(util.select().position(firebox), Direction.DOWN);
        scene.idle(5);
        scene.world().showSection(util.select().position(boiler), Direction.DOWN);
        scene.idle(20);
        scene.overlay().showText(90)
                .text("A boiler turns 1 mB of water and 200 TU of heat into 100 mB of steam.")
                .pointAt(util.vector().blockSurface(util.grid().at(2, 3, 1), Direction.NORTH))
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(100);

        scene.world().showSection(util.select().position(turbine), Direction.DOWN);
        scene.idle(20);
        scene.overlay().showText(100)
                .text("The industrial steam turbine turns steam into power: every 100 mB of steam gives 200 HE and leaves 1 mB of low-pressure steam.")
                .pointAt(util.vector().topOf(util.grid().at(6, 3, 4)))
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(110);

        scene.world().showSection(util.select().fromTo(4, 1, 1, 4, 2, 2), Direction.DOWN);
        scene.idle(15);
        scene.overlay().showText(100)
                .text("Connect a boiler port to one of the turbine's fluid ports with a duct. Each duct carries only one fluid type.")
                .pointAt(util.vector().centerOf(util.grid().at(4, 1, 1)))
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(110);
        scene.overlay().showText(90)
                .text("The turbine has fluid ports low on both sides and two on top.")
                .pointAt(util.vector().topOf(util.grid().at(6, 3, 5)))
                .placeNearTarget();
        scene.idle(100);

        scene.overlay().showControls(util.vector().blockSurface(lever, Direction.NORTH), Pointing.RIGHT, 40)
                .rightClick();
        scene.idle(10);
        scene.overlay().showText(110)
                .text("Right-click the lever at the front to switch the steam it takes: steam, dense, super dense or ultra dense steam. This only works while the turbine is idle.")
                .pointAt(util.vector().blockSurface(lever, Direction.NORTH))
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(120);

        scene.world().modifyBlockEntity(turbine, BlockEntityMachineIndustrialTurbine.class, be -> be.spin = 0.15);
        scene.idle(30);
        scene.world().modifyBlockEntity(turbine, BlockEntityMachineIndustrialTurbine.class, be -> be.spin = 0.6);
        scene.overlay().showText(100)
                .text("Steam first spins up the flywheel. The faster it spins, the more power the turbine gives out.")
                .pointAt(util.vector().topOf(util.grid().at(6, 3, 6)))
                .placeNearTarget();
        scene.idle(110);

        scene.world().showSection(util.select().fromTo(6, 1, 8, 6, 2, 8), Direction.NORTH);
        scene.idle(15);
        scene.overlay().showText(80)
                .text("Power comes out at the back end. Connect a cable there.")
                .pointAt(util.vector().centerOf(util.grid().at(6, 2, 8)))
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(90);

        // the condenser stands south of the boiler: turn the camera to look at it from the south-west
        scene.rotateCameraY(-90);
        scene.idle(20);
        scene.world().showSection(util.select().position(4, 1, 5), Direction.EAST);
        scene.idle(5);
        scene.world().showSection(util.select().position(condenser), Direction.DOWN);
        scene.idle(15);
        scene.overlay().showText(100)
                .text("The low-pressure steam goes to a steam condenser, which turns it back into the same amount of water.")
                .pointAt(util.vector().topOf(condenser))
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(110);

        scene.world().showSection(util.select().fromTo(0, 1, 2, 2, 2, 5).substract(util.select().fromTo(1, 1, 2, 2, 2, 4)),
                Direction.DOWN);
        scene.idle(15);
        scene.overlay().showText(100)
                .colored(PonderPalette.GREEN)
                .text("Pipe that water back into the boiler: for every 1 mB of water boiled, 1 mB comes back, so the loop needs no fresh water.")
                .pointAt(util.vector().centerOf(util.grid().at(0, 1, 4)))
                .placeNearTarget();
        scene.idle(110);

        scene.rotateCameraY(90);
        scene.idle(20);
        scene.overlay().showText(100)
                .colored(PonderPalette.RED)
                .text("Keep the steam flowing: if the boiler's steam tank fills up, the boiler explodes.")
                .pointAt(util.vector().blockSurface(util.grid().at(2, 4, 1), Direction.NORTH))
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(110);
        scene.markAsFinished();
    }
}
