// SPDX-FileCopyrightText: 2026 SecretAgent12
// SPDX-License-Identifier: LGPL-3.0-only
// Additional terms under GPL-3.0 section 7 apply: see NOTICE.md

package com.hbm.integration.ponder;

import com.hbm.blockentity.network.BlockEntityPipeAnchor;
import com.hbm.blockentity.network.BlockEntityPipePaintable;
import com.hbm.blocks.ModBlocks;
import com.hbm.blocks.network.FluidDuctPaintableBlock;
import com.hbm.blocks.network.FluidPipeBlock;
import com.hbm.blocks.network.FluidPipeBlockItem;
import com.hbm.blocks.network.FluidValveBlock;
import com.hbm.inventory.fluid.NTMFluids;
import com.hbm.items.ModDataComponents;
import com.hbm.items.ModItems;
import com.hbm.items.machine.FluidIdentifierData;
import com.hbm.lib.Library;
import java.util.ArrayList;
import java.util.List;
import java.util.function.IntFunction;
import net.createmod.catnip.math.Pointing;
import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.registration.PonderSceneRegistrationHelper;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.createmod.ponder.api.scene.Selection;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.phys.Vec3;

/**
 * backport: Ponder storyboards for the fluid duct network: the duct kinds, setting a duct's fluid type
 * with the Multi Fluid Identifier, and the valves, pump and flow gauge. A duct's type lives in the
 * server's pipe graph and reaches the client only as a tint cache read from the real level
 * (FluidPipeTintData / FluidPipeBlockTintSource), so the Ponder level always draws ducts untyped
 * (grey). The scenes therefore show a type change only through what is blockstate: the connection
 * arms (FluidPipeBlock.NORTH..DOWN), recomputed in game by FluidPipeBlock#refreshAround. The English
 * texts are Ponder's defaults; the game shows hbm.ponder.&lt;scene&gt;.header / .text_N.
 */
public final class PonderFluidScenes {
    private PonderFluidScenes() {}

    private static final int LINE_Z = 3;
    /** Line of the valves scene (its plate is wider than the duct scenes' one). */
    private static final int VALVES_Z = 4;

    // ---------------------------------------------------------------- helpers

    private static BlockState duct(Block block, boolean west, boolean east) {
        return block.defaultBlockState()
                .setValue(FluidPipeBlock.NORTH, false)
                .setValue(FluidPipeBlock.SOUTH, false)
                .setValue(FluidPipeBlock.UP, false)
                .setValue(FluidPipeBlock.DOWN, false)
                .setValue(FluidPipeBlock.WEST, west)
                .setValue(FluidPipeBlock.EAST, east);
    }

    /** Replaces the duct run x = 1..5 with other duct blocks (state per x), with break particles. */
    private static void swapLine(SceneBuilder scene, SceneBuildingUtil util, IntFunction<BlockState> stateAt) {
        for (int x = 1; x <= 5; x++)
            scene.world().setBlock(util.grid().at(x, 1, LINE_Z), stateAt.apply(x), true);
    }

    /** Duct-shaped block on the run: arms toward its neighbours on the run, none at the ends. */
    private static BlockState runDuct(Block block, int x) {
        return duct(block, x > 1, x < 5);
    }

    /**
     * Ponder places the schematic with StructureTemplate#placeInWorld, which reshapes every placed block;
     * on a client level FluidPipeBlock#updateShape goes through PhysicalGraph#predictArm, which can add
     * arms (when the client thinks the neighbour joins) or drop them (toward air). world().setBlock stores
     * a state without shape updates, so each scene re-sets the arms it means to show before showing them.
     */
    private static void rewire(SceneBuilder scene, BlockPos pos, BlockState state) {
        scene.world().setBlock(pos, state, false);
    }

    /** Re-sets the duct run x = 1..5 (arms only along the run, none at its ends). */
    private static void rewireRun(SceneBuilder scene, SceneBuildingUtil util, Block block) {
        for (int x = 1; x <= 5; x++) rewire(scene, util.grid().at(x, 1, LINE_Z), runDuct(block, x));
    }

    private static void arm(SceneBuilder scene, BlockPos pos, BooleanProperty side, boolean on) {
        scene.world().modifyBlock(pos, s -> s.setValue(side, on), false);
    }

    private static ItemStack identifier(Fluid primary, Fluid secondary) {
        ItemStack stack = new ItemStack(ModItems.FLUID_IDENTIFIER.get());
        stack.set(ModDataComponents.FLUID_IDENTIFIER.get(), new FluidIdentifierData(primary, secondary));
        return stack;
    }

    private static ItemStack typedDuct(Fluid fluid) {
        Item item = ModBlocks.FLUID_PIPE.get().asItem();
        return item instanceof FluidPipeBlockItem pipe ? pipe.of(fluid) : new ItemStack(item);
    }

    private static void text(SceneBuilder scene, int ticks, String text, Vec3 at, boolean keyframe, PonderPalette color) {
        var builder = scene.overlay().showText(ticks).text(text).pointAt(at).placeNearTarget();
        if (color != null) builder.colored(color);
        if (keyframe) builder.attachKeyFrame();
    }

    // ---------------------------------------------------------------- scene 1: duct kinds

    public static void fluidDucts(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title("fluid_ducts", "Fluid Ducts");
        scene.configureBasePlate(0, 0, 7);
        rewireRun(scene, util, ModBlocks.FLUID_PIPE.get());
        for (int x : new int[] {1, 5})
            rewire(scene, util.grid().at(x, 1, 1), duct(ModBlocks.FLUID_PIPE.get(), false, false).setValue(FluidPipeBlock.UP, true));
        {
            scene.showBasePlate();
            scene.idle(10);
        }

        BlockPos mid = util.grid().at(3, 1, LINE_Z);
        Selection run = util.select().fromTo(1, 1, LINE_Z, 5, 1, LINE_Z);
        for (int x = 1; x <= 5; x++) {
            scene.world().showSection(util.select().position(x, 1, LINE_Z), Direction.DOWN);
            scene.idle(4);
        }
        scene.idle(10);

        text(scene, 90, "Universal Fluid Ducts carry fluids between machines, tanks and barrels. Placed next to each other, they connect by themselves.",
                util.vector().centerOf(mid), true, null);
        scene.idle(103);
        text(scene, 110, "Every duct carries a single fluid type and only connects to ducts of the same type and to machines that accept that fluid. The next scene shows how to set the type.",
                util.vector().centerOf(mid), false, PonderPalette.BLUE);
        scene.idle(120);

        // silver and colored ducts: same block class, other look (fluid_pipe_silver / fluid_pipe_colored)
        swapLine(scene, util, x -> runDuct(ModBlocks.FLUID_PIPE_SILVER.get(), x));
        scene.idle(0xF);
        text(scene, 110, "Two other crafting patterns give the silver and the colored duct. They work exactly the same; the colored one is painted all over in its fluid's color.",
                util.vector().centerOf(mid), true, null);
        scene.idle(55);
        swapLine(scene, util, x -> runDuct(ModBlocks.FLUID_PIPE_COLORED.get(), x));
        scene.idle(65);

        // boxducts: FLUID_DUCT_BOX[material][size], material 0 silver, 1 copper, 2 white; size 0 is the thickest
        swapLine(scene, util, x -> runDuct(ModBlocks.FLUID_DUCT_BOX[1][x - 1].get(), x));
        scene.idle(15);
        text(scene, 110, "Boxducts are made on an anvil: silver, copper and white, each in five thicknesses. All of them connect to each other and to normal ducts.",
                util.vector().centerOf(mid), true, null);
        scene.idle(55);
        swapLine(scene, util, x -> runDuct(ModBlocks.FLUID_DUCT_BOX[0][x - 1].get(), x));
        scene.idle(65);
        swapLine(scene, util, x -> runDuct(ModBlocks.FLUID_DUCT_BOX[2][x - 1].get(), x));
        scene.idle(15);
        text(scene, 90, "White boxducts take on the color of their fluid type. Silver and copper ones always keep their own color.",
                util.vector().centerOf(mid), false, null);
        scene.idle(100);

        // paintable coated duct: full block, camo in BlockEntityPipePaintable + blockstate PAINTED / OVERLAY
        swapLine(scene, util, x -> ModBlocks.FLUID_DUCT_PAINTABLE.get().defaultBlockState());
        scene.idle(15);
        text(scene, 100, "The Paintable Coated Duct is a full block. Right-click it with a solid block to cover it with that block's texture.",
                util.vector().blockSurface(mid, Direction.NORTH), true, null);
        scene.idle(30);
        scene.overlay().showControls(util.vector().topOf(mid), Pointing.DOWN, 40).rightClick()
                .withItem(new ItemStack(Items.BRICKS));
        scene.idle(20);
        scene.world().modifyBlockEntity(mid, BlockEntityPipePaintable.class,
                be -> be.setCamo(Blocks.BRICKS.defaultBlockState()));
        scene.world().modifyBlock(mid, s -> s.setValue(FluidDuctPaintableBlock.PAINTED, true), false);
        scene.idle(60);
        text(scene, 100, "A screwdriver removes the paint again, and a defuser hides the port markings on a painted duct.",
                util.vector().blockSurface(mid, Direction.NORTH), false, null);
        scene.idle(30);
        scene.overlay().showControls(util.vector().topOf(mid), Pointing.DOWN, 40).rightClick()
                .withItem(new ItemStack(ModItems.DEFUSER.get()));
        scene.idle(20);
        scene.world().modifyBlock(mid, s -> s.setValue(FluidDuctPaintableBlock.OVERLAY, false), false);
        scene.idle(60);

        // exhaust pipes: boxduct-shaped sizes 0..4 and the paintable exhaust block; all carry the three smokes
        swapLine(scene, util, x -> x == 3
                ? ModBlocks.FLUID_DUCT_PAINTABLE_EXHAUST.get().defaultBlockState()
                : runDuct(ModBlocks.FLUID_DUCT_EXHAUST[x - 1].get(), x));
        scene.idle(15);
        text(scene, 110, "Exhaust Pipes, also available as a paintable block, need no fluid type: they carry Smoke, Leaded Smoke and Poison Smoke together, and nothing else.",
                util.vector().centerOf(util.grid().at(2, 1, LINE_Z)), true, null);
        scene.idle(120);

        // pipe anchors: two anchors on duct stubs, linked with the wrench
        scene.world().hideSection(run, Direction.UP);
        scene.idle(15);
        BlockPos anchorA = util.grid().at(1, 2, 1);
        BlockPos anchorB = util.grid().at(5, 2, 1);
        scene.world().showSection(util.select().fromTo(1, 1, 1, 1, 2, 1), Direction.DOWN);
        scene.world().showSection(util.select().fromTo(5, 1, 1, 5, 2, 1), Direction.DOWN);
        scene.idle(15);
        text(scene, 110, "Pipe Anchors bridge gaps of up to 10 m. Right-click two anchors with a Pipe Wrench to connect them; both need the same fluid type.",
                util.vector().centerOf(anchorA), true, null);
        scene.idle(25);
        ItemStack wrench = new ItemStack(ModItems.WRENCH.get());
        scene.overlay().showControls(util.vector().centerOf(anchorA), Pointing.DOWN, 25).rightClick().withItem(wrench);
        scene.idle(30);
        scene.overlay().showControls(util.vector().centerOf(anchorB), Pointing.DOWN, 25).rightClick().withItem(wrench);
        scene.idle(20);
        // BlockEntityPipeAnchor#connections / #fluid are what RenderPipeAnchor draws the span from
        long keyA = anchorA.asLong();
        long keyB = anchorB.asLong();
        scene.world().modifyBlockEntity(anchorA, BlockEntityPipeAnchor.class, be -> {
            be.fluid = NTMFluids.WATER;
            be.connections = new long[] {keyB};
        });
        scene.world().modifyBlockEntity(anchorB, BlockEntityPipeAnchor.class, be -> {
            be.fluid = NTMFluids.WATER;
            be.connections = new long[] {keyA};
        });
        scene.idle(60);
        scene.markAsFinished();
    }

    // ---------------------------------------------------------------- scene 2: fluid types

    public static void fluidDuctTypes(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title("fluid_duct_types", "Setting the Fluid Type");
        scene.configureBasePlate(0, 0, 7);
        // untyped run: joined to each other, NOT to the barrels (text 1)
        rewireRun(scene, util, ModBlocks.FLUID_PIPE.get());
        scene.showBasePlate();
        scene.idle(10);

        BlockPos[] d = new BlockPos[6];
        for (int x = 1; x <= 5; x++) d[x] = util.grid().at(x, 1, LINE_Z);
        Fluid water = NTMFluids.WATER;
        Fluid oil = NTMFluids.OIL;

        scene.world().showSection(util.select().position(0, 1, LINE_Z), Direction.DOWN);
        scene.world().showSection(util.select().position(6, 1, LINE_Z), Direction.DOWN);
        scene.idle(10);
        for (int x = 1; x <= 5; x++) {
            scene.world().showSection(util.select().position(d[x]), Direction.DOWN);
            scene.idle(4);
        }
        scene.idle(10);
        text(scene, 100, "Freshly crafted ducts have no fluid type. They connect to each other, but not to tanks or machines like these water barrels.",
                util.vector().centerOf(d[1]), true, null);
        scene.idle(110);

        // the selector GUI (ScreenFluidIdentifier): left click = primary, right click = secondary
        Vec3 air = util.vector().of(3.5, 3.0, 3.5);
        text(scene, 110, "Sneak and right-click the air with a Multi Fluid Identifier to pick its fluids: left-click a fluid for the primary type, right-click one for the secondary type.",
                air, true, null);
        scene.idle(20);
        scene.overlay().showControls(air, Pointing.DOWN, 60).rightClick().whileSneaking()
                .withItem(new ItemStack(ModItems.FLUID_IDENTIFIER.get()));
        scene.idle(100);

        // single duct: FluidPipeBlock#retypeNode + #refreshAround
        ItemStack waterOil = identifier(water, oil);
        scene.overlay().showControls(util.vector().centerOf(d[1]), Pointing.DOWN, 30).rightClick().withItem(waterOil);
        scene.idle(20);
        arm(scene, d[1], FluidPipeBlock.WEST, true);
        arm(scene, d[1], FluidPipeBlock.EAST, false);
        arm(scene, d[2], FluidPipeBlock.WEST, false);
        scene.idle(10);
        text(scene, 110, "Right-click a duct to give it the primary type. Only this duct changes: it now joins the water barrel, but no longer the untyped duct next to it.",
                util.vector().centerOf(d[1]), true, null);
        scene.idle(120);

        // whole run: FluidPipeBlock#retypeRun (breadth-first, ducts of the old type, depth <= 64)
        scene.overlay().showControls(util.vector().centerOf(d[3]), Pointing.DOWN, 30).rightClick().whileSneaking()
                .withItem(waterOil);
        scene.idle(20);
        arm(scene, d[1], FluidPipeBlock.EAST, true);
        arm(scene, d[2], FluidPipeBlock.WEST, true);
        arm(scene, d[5], FluidPipeBlock.EAST, true);
        scene.idle(10);
        text(scene, 110, "Sneak and right-click instead to retype the whole connected run of ducts that had the same type, up to 64 ducts away.",
                util.vector().centerOf(d[3]), true, PonderPalette.GREEN);
        scene.idle(120);

        // swap: FluidIdentifierItem#use without sneaking
        text(scene, 70, "Right-click the air to swap the primary and secondary type.", air, true, null);
        scene.idle(10);
        scene.overlay().showControls(air, Pointing.DOWN, 25).rightClick().withItem(waterOil);
        scene.idle(30);
        ItemStack oilWater = identifier(oil, water);
        scene.overlay().showControls(air, Pointing.DOWN, 30).withItem(oilWater);
        scene.idle(40);

        // two single clicks: duct 4, then duct 5
        scene.overlay().showControls(util.vector().centerOf(d[4]), Pointing.DOWN, 25).rightClick().withItem(oilWater);
        scene.idle(15);
        arm(scene, d[3], FluidPipeBlock.EAST, false);
        arm(scene, d[4], FluidPipeBlock.WEST, false);
        arm(scene, d[4], FluidPipeBlock.EAST, false);
        arm(scene, d[5], FluidPipeBlock.WEST, false);
        scene.idle(15);
        scene.overlay().showControls(util.vector().centerOf(d[5]), Pointing.DOWN, 25).rightClick().withItem(oilWater);
        scene.idle(15);
        arm(scene, d[4], FluidPipeBlock.EAST, true);
        arm(scene, d[5], FluidPipeBlock.WEST, true);
        arm(scene, d[5], FluidPipeBlock.EAST, false);
        scene.idle(15);
        text(scene, 110, "Ducts of different types never connect, so fluids can't mix: the oil ducts are cut off from the water ducts and from the water barrel.",
                util.vector().centerOf(d[4]), true, PonderPalette.RED);
        scene.idle(120);

        text(scene, 100, "In the world, the stripe on each duct shows the color of its fluid, gray means no type. Look at a duct to read its type.",
                util.vector().centerOf(d[2]), false, null);
        scene.idle(110);

        // empty identifier on a typed duct: FluidIdentifierItem#useOn copies the duct's type into primary
        scene.overlay().showControls(util.vector().centerOf(d[4]), Pointing.DOWN, 40).rightClick()
                .withItem(new ItemStack(ModItems.FLUID_IDENTIFIER.get()));
        scene.idle(10);
        text(scene, 90, "Right-click a typed duct with an empty identifier to copy that duct's type into it.",
                util.vector().centerOf(d[4]), true, null);
        scene.idle(100);

        // DuctRetypeRecipe: FluidPipeBlockItem ducts + identifier -> typed ducts, identifier stays (StackRemainderItem)
        scene.overlay().showControls(util.vector().topOf(util.grid().at(6, 1, LINE_Z)), Pointing.DOWN, 110)
                .withItem(typedDuct(oil));
        text(scene, 120, "Normal, silver and colored ducts can also be typed in the crafting grid: ducts plus an identifier give typed ducts, which keep the type when placed. The identifier is not used up.",
                util.vector().topOf(util.grid().at(6, 1, LINE_Z)), true, PonderPalette.BLUE);
        scene.idle(130);
        scene.markAsFinished();
    }

    // ---------------------------------------------------------------- scene 3: valves, pump, gauge

    public static void fluidValves(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title("fluid_valves", "Valves, Pump and Flow Gauge");
        scene.configureBasePlate(0, 0, 9);
        scene.scaleSceneView(0.9f);
        // typed ducts: barrel - duct - valve and valve - duct - pump intake
        rewire(scene, util.grid().at(1, 1, VALVES_Z), duct(ModBlocks.FLUID_PIPE.get(), true, true));
        rewire(scene, util.grid().at(3, 1, VALVES_Z), duct(ModBlocks.FLUID_PIPE.get(), true, true));
        scene.showBasePlate();
        scene.idle(10);

        BlockPos valve = util.grid().at(2, 1, VALVES_Z);
        BlockPos lever = util.grid().at(2, 2, VALVES_Z);
        // flow control pump: core (5,1,z), intake end (4,1,z), output end (6,1,z)
        BlockPos pump = util.grid().at(5, 1, VALVES_Z);
        BlockPos pumpIntake = util.grid().at(4, 1, VALVES_Z);
        BlockPos gauge = util.grid().at(7, 1, VALVES_Z);

        scene.world().showSection(util.select().fromTo(0, 1, VALVES_Z, 8, 1, VALVES_Z), Direction.DOWN);
        scene.idle(20);
        text(scene, 100, "Valves and the Flow Gauge Pipe are ducts too: give them a fluid type with the identifier like any other duct.",
                util.vector().blockSurface(valve, Direction.NORTH), true, null);
        scene.idle(110);

        // FluidValveBlock: closed by default (node mask 0), right-click toggles OPEN
        text(scene, 100, "A Fluid Valve is closed when placed and splits the network in two. Right-click it to open or close it.",
                util.vector().blockSurface(valve, Direction.NORTH), true, null);
        scene.idle(30);
        scene.overlay().showControls(util.vector().topOf(valve), Pointing.DOWN, 30).rightClick();
        scene.idle(15);
        scene.world().modifyBlock(valve, s -> s.setValue(FluidValveBlock.OPEN, true), false);
        scene.idle(65);

        // FluidSwitchBlock: OPEN follows hasNeighborSignal, clicks pass
        scene.world().setBlock(valve, ModBlocks.FLUID_SWITCH.get().defaultBlockState().setValue(FluidValveBlock.OPEN, false), true);
        scene.idle(10);
        scene.world().showSection(util.select().position(lever), Direction.DOWN);
        scene.idle(15);
        text(scene, 90, "The Redstone Fluid Valve can't be clicked: it is open only while it gets a redstone signal.",
                util.vector().blockSurface(valve, Direction.NORTH), true, null);
        scene.idle(30);
        scene.world().modifyBlock(lever, s -> s.setValue(LeverBlock.POWERED, true), false);
        scene.effects().indicateRedstone(lever);
        scene.world().modifyBlock(valve, s -> s.setValue(FluidValveBlock.OPEN, true), false);
        scene.idle(70);

        // FluidCounterValveBlock: a FluidValveBlock with BlockEntityFluidCounterValve (counter + RoR values)
        scene.world().hideSection(util.select().position(lever), Direction.UP);
        scene.idle(10);
        scene.world().setBlock(valve, ModBlocks.FLUID_COUNTER_VALVE.get().defaultBlockState().setValue(FluidValveBlock.OPEN, true), true);
        scene.idle(15);
        text(scene, 110, "The Fluid Valve with Counter opens and closes on right-click like the normal valve and counts all fluid that passes through it. Look at it to see the counter.",
                util.vector().blockSurface(valve, Direction.NORTH), true, null);
        scene.idle(120);
        text(scene, 90, "Redstone-over-Radio can read its counter and state, reset the counter and open or close it remotely.",
                util.vector().blockSurface(valve, Direction.NORTH), false, null);
        scene.idle(100);

        // FlowControlPumpBlock / BlockEntityFlowControlPump: facing south -> intake west end, output east end
        text(scene, 110, "The Flow Control Pump moves one fluid type from its intake on this side to the opposite side. Right-click it with an identifier to set the type.",
                util.vector().blockSurface(pumpIntake, Direction.WEST), true, null);
        scene.idle(30);
        scene.overlay().showControls(util.vector().topOf(pump), Pointing.DOWN, 40).rightClick()
                .withItem(identifier(NTMFluids.WATER, NTMFluids.OIL));
        scene.idle(90);
        text(scene, 110, "Right-click it with an empty hand to set the rate (up to 10000 mB/t, 100 by default), the pressure and the priority. A redstone signal stops it.",
                util.vector().topOf(pump), false, null);
        scene.idle(20);
        scene.overlay().showControls(util.vector().topOf(pump), Pointing.DOWN, 40).rightClick();
        scene.idle(100);

        // FluidDuctGaugeBlock: look overlay shows the network's mB/t and mB/s (BlockEntityPipeGauge)
        text(scene, 110, "The Flow Gauge Pipe shows how much fluid moves through its network: look at it to read mB/t and mB/s. Networks joined through barrels or tanks count as one.",
                util.vector().blockSurface(gauge, Direction.NORTH), true, null);
        scene.idle(120);
        scene.markAsFinished();
    }

    // ---------------------------------------------------------------- registration

    private static ResourceLocation[] ids(List<String> names) {
        return names.stream().map(Library::id).toArray(ResourceLocation[]::new);
    }

    public static void register(PonderSceneRegistrationHelper<ResourceLocation> helper) {
        List<String> boxes = new ArrayList<>();
        for (String material : new String[] {"silver", "copper", "white"})
            for (int size = 0; size < 5; size++) boxes.add("fluid_duct_box_" + material + "_" + size);
        List<String> exhausts = new ArrayList<>();
        for (int size = 0; size < 5; size++) exhausts.add("fluid_duct_exhaust_" + size);

        List<String> kinds = new ArrayList<>(List.of("fluid_pipe", "fluid_pipe_silver", "fluid_pipe_colored"));
        kinds.addAll(boxes);
        kinds.add("fluid_duct_paintable");
        kinds.addAll(exhausts);
        kinds.add("fluid_duct_paintable_block_exhaust");
        kinds.add("pipe_anchor");
        helper.forComponents(ids(kinds)).addStoryBoard("fluid_ducts", PonderFluidScenes::fluidDucts);

        List<String> typed = new ArrayList<>(List.of("fluid_identifier_multi", "fluid_pipe", "fluid_pipe_silver", "fluid_pipe_colored"));
        typed.addAll(boxes);
        typed.add("fluid_duct_paintable");
        helper.forComponents(ids(typed)).addStoryBoard("fluid_duct_types", PonderFluidScenes::fluidDuctTypes);

        helper.forComponents(ids(List.of("fluid_valve", "fluid_switch", "fluid_counter_valve", "flow_control_pump", "fluid_duct_gauge")))
                .addStoryBoard("fluid_valves", PonderFluidScenes::fluidValves);
    }
}
