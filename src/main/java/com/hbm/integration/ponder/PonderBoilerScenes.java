// SPDX-FileCopyrightText: 2026 SecretAgent12
// SPDX-License-Identifier: LGPL-3.0-only
// Additional terms under GPL-3.0 section 7 apply: see NOTICE.md

package com.hbm.integration.ponder;

import com.hbm.blockentity.machine.BlockEntityCondenser;
import com.hbm.blockentity.machine.BlockEntityHeatBoiler;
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
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.phys.Vec3;

/**
 * backport: Ponder storyboards for the steam side: what the boiler does (all fluids it can heat,
 * ports, overpressure) and one scene for the four machines that turn low-pressure steam back into
 * water (steam condenser, high-power steam condenser, auxiliary cooling tower, cooling tower). The
 * steam_cycle overview is registered after these. Facts come from DE's code and data; the English
 * texts are only Ponder's defaults, the game shows hbm.ponder.&lt;scene&gt;.header / .text_N.
 * Multiblocks are placed as their core only (the core renders the whole model).
 */
public final class PonderBoilerScenes {
    private PonderBoilerScenes() {}

    public static void register(PonderSceneRegistrationHelper<ResourceLocation> helper) {
        helper.forComponents(Library.id("machine_boiler"))
                .addStoryBoard("boiler", PonderBoilerScenes::boiler);
        helper.forComponents(Library.id("machine_condenser"), Library.id("machine_condenser_powered"))
                .addStoryBoard("steam_condensers", PonderBoilerScenes::steamCondensers);
        helper.forComponents(Library.id("machine_tower_small"), Library.id("machine_tower_large"))
                .addStoryBoard("cooling_towers", PonderBoilerScenes::coolingTowers);
    }

    // ---- helpers -------------------------------------------------------------------------------

    private static BlockState block(String id) {
        return BuiltInRegistries.BLOCK.get(Library.id(id)).defaultBlockState();
    }

    private static BlockState core(String id, Direction facing) {
        return block(id).setValue(BlockStateProperties.HORIZONTAL_FACING, facing);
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

    // ---- boiler --------------------------------------------------------------------------------

    public static void boiler(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title("boiler", "What the Boiler Does");
        scene.configureBasePlate(0, 0, 5);
        scene.scaleSceneView(0.75f); // heater + 4 blocks of boiler + duct on top
        {
            scene.showBasePlate();
            scene.idle(10);
        }
        BlockPos heater = util.grid().at(2, 1, 2);
        BlockPos boiler = util.grid().at(2, 2, 2);
        BlockPos inlet = util.grid().at(0, 2, 2);
        BlockPos outlet = util.grid().at(2, 6, 2);
        // 3x4x3 boiler on a 3x1x3 heater: the north faces of both footprints lie at z = 1
        Vec3 boilerFront = util.vector().of(2.5, 3.5, 1.0);
        Vec3 heaterFront = util.vector().of(2.5, 1.5, 1.0);
        rewire(scene, inlet, "fluid_pipe", Direction.EAST, Direction.WEST);
        rewire(scene, outlet, "fluid_pipe", Direction.DOWN, Direction.WEST);
        rewire(scene, util.grid().at(0, 6, 2), "fluid_pipe", Direction.EAST, Direction.WEST);

        scene.world().showSection(util.select().position(heater), Direction.DOWN);
        scene.idle(10);
        scene.world().showSection(util.select().position(boiler), Direction.DOWN);
        scene.idle(0xF);
        scene.overlay().showText(110)
                .text("The boiler heats a fluid with heat from the machine below it: a firebox, heating oven, electric heater, fluid burner or heat exchanging heater.")
                .pointAt(heaterFront)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(40);
        scene.world().setBlock(heater, core("heater_oven", Direction.NORTH), true);
        scene.idle(35);
        scene.world().setBlock(heater, core("heater_electric", Direction.NORTH), true);
        scene.idle(45);

        scene.overlay().showText(110)
                .text("By default it boils Water: 1 mB of water and 200 TU of heat give 100 mB of Steam. It holds 16,000 mB of water and 1,600,000 mB of steam.")
                .pointAt(boilerFront)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(120);

        scene.overlay().showControls(util.vector().of(2.5, 6.0, 2.5), Pointing.DOWN, 60)
                .rightClick()
                .withItem(item("fluid_identifier_multi"));
        scene.idle(10);
        scene.overlay().showText(100)
                .text("To heat another fluid, right-click the boiler with a Multi Fluid Identifier set to it. Only fluids the boiler can heat are accepted.")
                .pointAt(boilerFront)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(110);
        scene.overlay().showText(120)
                .colored(PonderPalette.BLUE)
                .text("Crude Oil and Cracked Oil, plain or desulfurized, become their hot versions: 1 mB for 10 TU. Compressed Air becomes Hot Air Blast: 1 mB for 5 TU.")
                .pointAt(boilerFront)
                .placeNearTarget();
        scene.idle(130);

        scene.world().showSection(util.select().position(inlet), Direction.EAST);
        scene.idle(5);
        scene.world().showSection(util.select().fromTo(0, 6, 2, 2, 6, 2), Direction.DOWN);
        scene.idle(15);
        scene.overlay().showText(110)
                .text("Ducts connect at the middle of two opposite sides of its bottom layer and at the middle of the top. Every port takes the input fluid and gives out the product.")
                .pointAt(util.vector().centerOf(inlet))
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(120);

        // the product tank fills: the boiler swells above 90 percent (RenderHeatBoiler "breathing")
        scene.world().modifyBlockEntity(boiler, BlockEntityHeatBoiler.class, be -> be.tanks[1].setFill(1_500_000));
        scene.idle(20);
        scene.overlay().showText(110)
                .colored(PonderPalette.RED)
                .text("If the product is not drawn off, its tank fills up and the boiler bursts. Shortly before that it starts to swell.")
                .pointAt(boilerFront)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(80);
        scene.effects().emitParticles(util.vector().of(2.5, 4.0, 2.5),
                scene.effects().particleEmitterWithinBlockSpace(ParticleTypes.EXPLOSION, Vec3.ZERO), 3, 3);
        scene.world().modifyBlockEntity(boiler, BlockEntityHeatBoiler.class, be -> be.hasExploded = true);
        scene.world().hideSection(util.select().fromTo(0, 6, 2, 2, 6, 2), Direction.UP);
        scene.idle(40);
        scene.overlay().showText(90)
                .text("A burst boiler stops working. Breaking it gives back only 4 Steel Ingots and 8 Copper Plates.")
                .pointAt(boilerFront)
                .placeNearTarget();
        scene.idle(103);
        scene.markAsFinished();
    }

    // ---- steam condensers ----------------------------------------------------------------------

    public static void steamCondensers(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title("steam_condensers", "Steam Condensers");
        scene.configureBasePlate(0, 0, 9);
        scene.scaleSceneView(0.8f);
        scene.setSceneOffsetY(1f); // low machines: lift them clear of the bottom UI
        scene.showBasePlate();
        scene.idle(10);
        BlockPos condenser = util.grid().at(4, 1, 2);
        // powered condenser core facing north: 7x3x3, x 1..7, y 1..3, z 4..6; west end port (1,2,5)
        BlockPos powered = util.grid().at(4, 1, 5);
        BlockPos poweredCable = util.grid().at(0, 2, 5);
        Vec3 poweredFront = util.vector().of(4.5, 2.5, 4.0);
        rewire(scene, util.grid().at(2, 1, 2), "fluid_pipe", Direction.EAST, Direction.WEST);
        rewire(scene, util.grid().at(4, 1, 0), "fluid_pipe", Direction.NORTH, Direction.SOUTH);
        rewire(scene, poweredCable, "cable", Direction.EAST, Direction.DOWN);
        rewire(scene, util.grid().at(0, 1, 3), "cable", Direction.NORTH, Direction.SOUTH);

        scene.world().showSection(util.select().position(condenser), Direction.DOWN);
        scene.idle(10);
        scene.world().showSection(util.select().fromTo(2, 1, 2, 3, 1, 2), Direction.EAST);
        scene.world().showSection(util.select().fromTo(4, 1, 0, 4, 1, 1), Direction.SOUTH);
        scene.idle(15);
        scene.overlay().showText(110)
                .text("Turbines leave Low-Pressure Steam behind. Condensers turn it back into Water for the boilers, 1 mB for 1 mB.")
                .pointAt(util.vector().blockSurface(condenser, Direction.WEST))
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(120);
        scene.overlay().showText(100)
                .text("The Steam Condenser is a single block that needs no power. Its 100 mB tanks let it handle up to 100 mB per tick. Ducts connect on any side.")
                .pointAt(util.vector().blockSurface(condenser, Direction.NORTH))
                .placeNearTarget();
        scene.idle(110);

        scene.world().showSection(util.select().position(powered), Direction.DOWN);
        scene.idle(10);
        scene.world().showSection(util.select().fromTo(0, 1, 3, 0, 2, 5), Direction.EAST);
        scene.idle(15);
        // waterTimer > 0 spins the fans and puffs clouds (BlockEntityCondenserPowered#tickClient)
        scene.world().modifyBlockEntity(powered, BlockEntityCondenser.class, be -> be.waterTimer = 20);
        scene.overlay().showText(110)
                .text("The High-Power Steam Condenser (7x3x3) handles up to 1,000,000 mB per tick, but it uses 10 HE of power for every mB.")
                .pointAt(poweredFront)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(120);
        scene.overlay().showText(100)
                .text("Power, steam and water all connect at its middle layer: two ports on each long side and one at each end.")
                .pointAt(util.vector().centerOf(poweredCable))
                .placeNearTarget();
        scene.idle(110);
        scene.overlay().showText(110)
                .colored(PonderPalette.BLUE)
                .text("The plain condenser suits small setups. The high-power one takes huge steam flows in little space, as long as it gets the power.")
                .pointAt(poweredFront)
                .placeNearTarget();
        scene.idle(120);
        scene.markAsFinished();
    }

    // ---- cooling towers ------------------------------------------------------------------------

    public static void coolingTowers(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title("cooling_towers", "Cooling Towers");
        scene.configureBasePlate(0, 0, 14);
        scene.scaleSceneView(0.27f); // 19-block auxiliary tower next to the 9x9 tower: both tops in view
        scene.setSceneOffsetY(-2f);
        scene.showBasePlate();
        scene.idle(10);
        // both towers face north and stand side by side on screen (along x + z = const)
        BlockPos smallTower = util.grid().at(11, 1, 2); // 5x19x5: x 9..13, y 1..19, z 0..4 (on the plate edge)
        BlockPos largeTower = util.grid().at(4, 1, 9);  // 9x13x9: x 0..8, y 1..13, z 5..13

        scene.world().showSection(util.select().position(smallTower), Direction.DOWN);
        scene.idle(20);
        scene.overlay().showText(110)
                .text("Cooling towers turn the Low-Pressure Steam from turbines back into Water, 1 mB for 1 mB, and need no power.")
                .pointAt(util.vector().of(11.5, 6.0, 0.0))
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(120);
        scene.overlay().showText(110)
                .text("The Auxiliary Cooling Tower (5x5, 19 blocks tall) handles up to 1,000 mB per tick. Its ports are in the middle of each side at the bottom.")
                .pointAt(util.vector().of(11.5, 1.5, 0.0))
                .placeNearTarget();
        scene.idle(120);

        scene.world().showSection(util.select().position(largeTower), Direction.DOWN);
        scene.idle(20);
        scene.overlay().showText(110)
                .text("The Cooling Tower (9x9, 13 blocks tall) handles up to 10,000 mB per tick, through three ports on each side at the bottom.")
                .pointAt(util.vector().of(0.0, 1.5, 9.5))
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(120);

        // The towers' own plume (ParticleCoolingTower) is a Flywheel VisualParticle bound to the real
        // client level and gated by RenderConfig.coolingTowerParticles, so Ponder never shows it.
        // Stand-in: vanilla signal smoke rising from the top of each tower (purely visual).
        plume(scene, util.vector().of(11.5, 19.5, 2.5), 0.25f);
        for (Vec3 spot : new Vec3[] {
                util.vector().of(4.5, 13.5, 9.5), util.vector().of(2.5, 13.5, 9.5), util.vector().of(6.5, 13.5, 9.5),
                util.vector().of(4.5, 13.5, 7.5), util.vector().of(4.5, 13.5, 11.5)})
            plume(scene, spot, 0.15f);
        scene.idle(20);
        scene.overlay().showText(90)
                .text("While a tower is condensing steam, a plume of vapour rises from it.")
                .pointAt(util.vector().of(4.5, 14.0, 9.5))
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(100);
        scene.overlay().showText(110)
                .colored(PonderPalette.BLUE)
                .text("One Cooling Tower does the work of ten Auxiliary Cooling Towers. For even more steam in little space, use the High-Power Steam Condenser if you have the power.")
                .pointAt(util.vector().of(4.5, 7.0, 5.0))
                .placeNearTarget();
        scene.idle(120);
        scene.markAsFinished();
    }

    /** Steam plume stand-in: slow-rising signal smoke from one block, for the rest of the scene. */
    private static void plume(SceneBuilder scene, Vec3 spot, float perTick) {
        scene.effects().emitParticles(spot, scene.effects().particleEmitterWithinBlockSpace(
                ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, new Vec3(0, 0.05, 0)), perTick, 240);
    }
}
