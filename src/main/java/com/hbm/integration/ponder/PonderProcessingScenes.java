// SPDX-FileCopyrightText: 2026 SecretAgent12
// SPDX-License-Identifier: LGPL-3.0-only
// Additional terms under GPL-3.0 section 7 apply: see NOTICE.md

package com.hbm.integration.ponder;

import com.hbm.blockentity.machine.BlockEntityCrucible;
import com.hbm.blockentity.machine.BlockEntityMachineArcFurnace;
import com.hbm.blockentity.machine.BlockEntityMachineChemicalPlant;
import com.hbm.blockentity.machine.BlockEntityMachineEPress;
import com.hbm.blockentity.machine.BlockEntityMachinePress;
import com.hbm.inventory.material.Mats;
import com.hbm.lib.Library;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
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
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * backport: Ponder storyboards for the basic processing machines: burner press, electric press, shredder,
 * centrifuge, chemical plant and electric arc furnace. Bob has no World-in-a-Jar lessons for them, so the texts are
 * our own and every claim comes from DE's block entities (BlockEntityMachinePress, -EPress, -Shredder,
 * -Centrifuge, -ChemicalPlant, -ArcFurnace), their recipes and MachineData defaults. The English texts
 * are only Ponder's defaults; the game shows hbm.ponder.&lt;scene&gt;.header / .text_N. Multiblocks are
 * placed as their core only (the core renders the whole model); their footprints are kept clear.
 * Visible machine state is set through the same client sync path the server uses (readSyncUnit) or
 * through public render fields, so no looping machine sound is started (the chemical plant's mixer is
 * turned through its anim counter with isProgressing left off, see chemIdle).
 */
public final class PonderProcessingScenes {
    private PonderProcessingScenes() {}

    public static void register(PonderSceneRegistrationHelper<ResourceLocation> helper) {
        helper.forComponents(Library.id("machine_press"), Library.id("press_preheater"))
                .addStoryBoard("burner_press", PonderProcessingScenes::burnerPress);
        helper.forComponents(Library.id("machine_epress"))
                .addStoryBoard("electric_press", PonderProcessingScenes::electricPress);
        helper.forComponents(Library.id("machine_shredder"))
                .addStoryBoard("shredder", PonderProcessingScenes::shredder);
        helper.forComponents(Library.id("machine_centrifuge"))
                .addStoryBoard("centrifuge", PonderProcessingScenes::centrifuge);
        helper.forComponents(Library.id("machine_chemical_plant"))
                .addStoryBoard("chemical_plant", PonderProcessingScenes::chemicalPlant);
        helper.forComponents(Library.id("machine_arc_furnace"))
                .addStoryBoard("arc_furnace", PonderProcessingScenes::arcFurnace);
    }

    // ---- helpers -------------------------------------------------------------------------------

    private static BlockState block(String id) {
        return BuiltInRegistries.BLOCK.get(Library.id(id)).defaultBlockState();
    }

    private static ItemStack item(String id) {
        return new ItemStack(BuiltInRegistries.ITEM.get(Library.id(id)));
    }

    /** Cable / fluid duct with arms only towards the given sides (blockstate booleans). */
    private static BlockState wired(String id, Direction... arms) {
        BlockState state = block(id);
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

    /**
     * On load the client drops cable/duct arms whose neighbour is air (PhysicalGraph#predictArm), and
     * multiblock cells are air in the schematic. Setting the state again restores them (no shape update).
     */
    private static void rewire(SceneBuilder scene, BlockPos pos, String id, Direction... arms) {
        scene.world().setBlock(pos, wired(id, arms), false);
    }

    // ---- burner press --------------------------------------------------------------------------

    /** Press head position: BlockEntityMachinePress#readSyncUnit(0) sets progress, syncPress and the 2-tick lerp. */
    private static void pressHead(SceneBuilder scene, BlockPos press, int progress) {
        scene.world().modifyBlockEntity(press, BlockEntityMachinePress.class, be -> {
            ByteBuf buf = Unpooled.buffer(4);
            buf.writeInt(progress);
            be.readSyncUnit(0, buf);
            buf.release();
        });
    }

    /** Item on the press bed: readSyncUnit(3) puts the synced input preview into slot 2 (PressVisual draws it). */
    private static void pressInput(SceneBuilder scene, BlockPos press, ItemStack stack) {
        scene.world().modifyBlockEntity(press, BlockEntityMachinePress.class, be -> {
            ByteBuf buf = Unpooled.buffer(5);
            buf.writeInt(stack.isEmpty() ? -1 : BuiltInRegistries.ITEM.getId(stack.getItem()));
            buf.writeByte(stack.getCount());
            be.readSyncUnit(3, buf);
            buf.release();
        });
    }

    private static void pressStroke(SceneBuilder scene, BlockPos press) {
        for (int p = 40; p <= 200; p += 40) {
            pressHead(scene, press, p);
            scene.idle(2);
        }
        scene.idle(6);
        for (int p = 160; p >= 0; p -= 40) {
            pressHead(scene, press, p);
            scene.idle(3);
        }
    }

    public static void burnerPress(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title("burner_press", "Pressing Plates with the Burner Press");
        scene.configureBasePlate(0, 0, 5);
        scene.scaleSceneView(0.9f);
        { scene.showBasePlate(); scene.idle(10); }
        BlockPos press = util.grid().at(2, 1, 2);
        BlockPos preheater = util.grid().at(1, 1, 2);
        // 1x3x1 column above the core (multiblock_layouts); its north face lies at z = 2
        Vec3 front = util.vector().of(2.5, 2.0, 2.0);
        Vec3 top = util.vector().of(2.5, 4.0, 2.5);

        scene.world().showSection(util.select().position(press), Direction.DOWN);
        scene.idle(20);
        scene.overlay().showText(90)
                .text("The Burner Press stamps ingots and other items into plates, wires and other shapes. It runs on solid fuel.")
                .pointAt(front)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(100);

        scene.overlay().showControls(top, Pointing.DOWN, 60).rightClick().withItem(new ItemStack(Items.COAL));
        scene.idle(10);
        scene.overlay().showText(80)
                .text("Right-click it to open the GUI. Solid fuel such as coal goes into the slot on the left.")
                .pointAt(front)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(90);
        scene.overlay().showText(90)
                .text("Every operation burns 200 ticks of fuel, so one piece of coal lasts for 8 operations. The GUI shows how many are left.")
                .pointAt(front)
                .placeNearTarget();
        scene.idle(100);

        scene.overlay().showText(110)
                .text("The dial in the top left of the GUI shows the heat. With fuel and work the press heats up, reaching full heat after 20 seconds, and the hotter it is, the faster it stamps. Without work it cools down again.")
                .pointAt(front)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(120);

        scene.overlay().showControls(top, Pointing.DOWN, 40).withItem(item("stamp_iron_plate"));
        scene.idle(45);
        scene.overlay().showControls(top, Pointing.DOWN, 40).withItem(new ItemStack(Items.IRON_INGOT));
        scene.idle(10);
        pressInput(scene, press, new ItemStack(Items.IRON_INGOT));
        scene.overlay().showText(100)
                .text("The top slot holds the stamp, the slot below it the item to press. The stamp's type picks the recipe: an iron ingot under a plate stamp becomes an Iron Plate.")
                .pointAt(util.vector().of(2.5, 1.5, 2.0))
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(40);
        pressStroke(scene, press);
        pressInput(scene, press, ItemStack.EMPTY);
        scene.idle(45);

        scene.overlay().showControls(util.vector().of(2.5, 2.0, 2.0), Pointing.LEFT, 50).withItem(item("plate_iron"));
        scene.idle(10);
        scene.overlay().showText(100)
                .text("Products go into the output slot on the right, and the press stops when it is full. Hoppers can fill fuel, stamp and input and empty the output through the bottom block.")
                .pointAt(util.vector().blockSurface(press, Direction.NORTH))
                .placeNearTarget();
        scene.idle(110);

        pressInput(scene, press, new ItemStack(Items.IRON_INGOT));
        scene.overlay().showText(110)
                .colored(PonderPalette.RED)
                .text("Every operation wears the stamp down until it breaks. Stone stamps last 32 operations, iron 64, steel 192, titanium 256 and obsidian 512. Desh stamps never wear out.")
                .pointAt(front)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(20);
        pressStroke(scene, press);
        pressInput(scene, press, ItemStack.EMPTY);
        scene.idle(70);

        scene.world().showSection(util.select().position(preheater), Direction.EAST);
        scene.idle(15);
        scene.overlay().showText(90)
                .colored(PonderPalette.GREEN)
                .text("A Burner Press Preheater placed right next to the bottom block makes the press heat up 4 times as fast.")
                .pointAt(util.vector().blockSurface(preheater, Direction.WEST))
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(100);
        scene.markAsFinished();
    }

    // ---- electric press ------------------------------------------------------------------------

    /** BlockEntityMachineEPress#readSyncUnit: unit 1 = progress (head), unit 2 = input preview (slot 2). */
    private static void ePressHead(SceneBuilder scene, BlockPos press, int progress) {
        scene.world().modifyBlockEntity(press, BlockEntityMachineEPress.class, be -> {
            ByteBuf buf = Unpooled.buffer(4);
            buf.writeInt(progress);
            be.readSyncUnit(1, buf);
            buf.release();
        });
    }

    private static void ePressInput(SceneBuilder scene, BlockPos press, ItemStack stack) {
        scene.world().modifyBlockEntity(press, BlockEntityMachineEPress.class, be -> {
            ByteBuf buf = Unpooled.buffer(5);
            buf.writeInt(stack.isEmpty() ? -1 : BuiltInRegistries.ITEM.getId(stack.getItem()));
            buf.writeByte(stack.getCount());
            be.readSyncUnit(2, buf);
            buf.release();
        });
    }

    /** One stroke at the base speed: 56 progress per tick down, 25 up (tickServer, scale 1.25). */
    private static void ePressStroke(SceneBuilder scene, BlockPos press) {
        for (int p : new int[] {56, 112, 168, 200}) {
            ePressHead(scene, press, p);
            scene.idle(1);
        }
        scene.idle(5);
        for (int p = 175; p >= 0; p -= 25) {
            ePressHead(scene, press, p);
            scene.idle(1);
        }
        scene.idle(5);
    }

    public static void electricPress(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title("electric_press", "Pressing with Power in the Electric Press");
        scene.configureBasePlate(0, 0, 5);
        scene.scaleSceneView(0.9f);
        scene.showBasePlate();
        scene.idle(10);
        BlockPos press = util.grid().at(2, 1, 2);
        BlockPos cable = util.grid().at(1, 1, 2);
        // 1x3x1 column above the core (multiblock_layouts); its north face lies at z = 2
        Vec3 front = util.vector().of(2.5, 2.0, 2.0);
        Vec3 top = util.vector().of(2.5, 4.0, 2.5);
        rewire(scene, cable, "cable", Direction.EAST, Direction.WEST);
        rewire(scene, cable.west(), "cable", Direction.EAST, Direction.WEST);

        scene.world().showSection(util.select().position(press), Direction.DOWN);
        scene.idle(20);
        scene.overlay().showText(90)
                .text("The Electric Press does the same job as the Burner Press, but runs on power instead of fuel.")
                .pointAt(front)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(100);

        scene.world().showSection(util.select().fromTo(0, 1, 2, 1, 1, 2), Direction.EAST);
        scene.idle(15);
        scene.overlay().showText(90)
                .text("It uses 100 HE per tick while working and stores 50,000 HE. Cables connect only to its bottom block.")
                .pointAt(util.vector().centerOf(cable))
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(100);

        scene.overlay().showControls(top, Pointing.DOWN, 50).rightClick().withItem(item("stamp_iron_plate"));
        scene.idle(55);
        scene.overlay().showControls(top, Pointing.DOWN, 40).withItem(new ItemStack(Items.IRON_INGOT));
        scene.idle(10);
        ePressInput(scene, press, new ItemStack(Items.IRON_INGOT));
        scene.overlay().showText(110)
                .text("Right-click it to open the GUI. The stamp goes into the top left slot and the item to press below it; the product lands in the slot in the middle.")
                .pointAt(util.vector().of(2.5, 1.5, 2.0))
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(40);
        ePressStroke(scene, press);
        ePressInput(scene, press, ItemStack.EMPTY);
        scene.idle(50);

        ePressInput(scene, press, new ItemStack(Items.IRON_INGOT));
        scene.overlay().showText(100)
                .colored(PonderPalette.GREEN)
                .text("Unlike the Burner Press it needs no warm-up: every stroke runs at full speed right away, a bit faster than a fully heated Burner Press.")
                .pointAt(front)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(10);
        for (int i = 0; i < 3; i++)
            ePressStroke(scene, press);
        ePressInput(scene, press, ItemStack.EMPTY);
        scene.idle(30);

        scene.overlay().showText(100)
                .text("It uses the same recipes and stamps. Stamps wear out just as in the Burner Press; desh stamps never do.")
                .pointAt(front)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(110);

        scene.overlay().showText(80)
                .text("Hoppers can fill the stamp and input slots and take the products out through the bottom block.")
                .pointAt(util.vector().blockSurface(press, Direction.NORTH))
                .placeNearTarget();
        scene.idle(90);

        scene.overlay().showControls(top, Pointing.DOWN, 70).withItem(item("upgrade_speed_1"));
        scene.idle(10);
        scene.overlay().showText(110)
                .colored(PonderPalette.BLUE)
                .text("Its upgrade slot takes Speed upgrades up to level 3. They make the strokes faster and the pauses shorter, while the draw stays at 100 HE per tick.")
                .pointAt(front)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(120);
        scene.markAsFinished();
    }

    // ---- shredder ------------------------------------------------------------------------------

    public static void shredder(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title("shredder", "Grinding Items in the Shredder");
        scene.configureBasePlate(0, 0, 5);
        scene.showBasePlate();
        scene.idle(0x0A);
        BlockPos shredder = util.grid().at(2, 1, 2);
        BlockPos hopper = util.grid().at(2, 2, 2);
        BlockPos cable = util.grid().at(1, 1, 2);
        Vec3 front = util.vector().blockSurface(shredder, Direction.NORTH);
        Vec3 top = util.vector().topOf(shredder);
        rewire(scene, cable, "cable", Direction.EAST, Direction.WEST);
        rewire(scene, cable.west(), "cable", Direction.EAST, Direction.WEST);

        scene.world().showSection(util.select().position(shredder), Direction.DOWN);
        scene.idle(20);
        scene.overlay().showText(90)
                .text("The Shredder grinds items into powder. Ores give twice as much powder as they would give ingots.")
                .pointAt(front)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(100);

        scene.world().showSection(util.select().fromTo(0, 1, 2, 1, 1, 2), Direction.EAST);
        scene.idle(15);
        scene.overlay().showText(90)
                .text("It uses 5 HE per tick while working and stores 10,000 HE. Connect a cable to any side.")
                .pointAt(util.vector().centerOf(cable))
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(100);

        scene.overlay().showControls(top, Pointing.DOWN, 60).rightClick().withItem(item("blades_steel"));
        scene.idle(10);
        scene.overlay().showText(80)
                .text("It only runs with Shredder Blades in both blade slots below the input grid of its GUI.")
                .pointAt(front)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(90);

        scene.world().showSection(util.select().position(hopper), Direction.DOWN);
        scene.idle(15);
        scene.overlay().showText(110)
                .text("Items go into the 9 input slots, by hand or through a hopper. Every 3 seconds it shreds one item from each filled slot at once, so filling all 9 slots is more efficient.")
                .pointAt(util.vector().centerOf(hopper))
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(120);

        scene.overlay().showControls(front, Pointing.LEFT, 50).withItem(item("scrap"));
        scene.idle(10);
        scene.overlay().showText(80)
                .text("Products land in the 18 output slots. Items without a shredder recipe become Scrap.")
                .pointAt(front)
                .placeNearTarget();
        scene.idle(90);

        scene.overlay().showText(100)
                .colored(PonderPalette.RED)
                .text("Every cycle wears both blades down by one use: Steel blades last 400 cycles, Titanium blades 500. Once a blade is used up, the shredder stops.")
                .pointAt(front)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(110);

        scene.overlay().showControls(top.add(0, 1, 0), Pointing.DOWN, 50).withItem(item("plate_steel"));
        scene.idle(10);
        scene.overlay().showText(110)
                .colored(PonderPalette.GREEN)
                .text("Worn blades can be resharpened on a crafting table: the blades between two plates in one row give fresh blades. Steel blades take Steel Plates, Titanium blades take Titanium Plates.")
                .pointAt(front)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(120);

        scene.overlay().showControls(top.add(0, 1, 0), Pointing.DOWN, 50).withItem(item("blades_desh"));
        scene.idle(10);
        scene.overlay().showText(90)
                .colored(PonderPalette.BLUE)
                .text("Desh Shredder Blades never wear out. They are made from fresh Titanium blades and 4 Desh Compound Plates.")
                .pointAt(front)
                .placeNearTarget();
        scene.idle(100);
        scene.markAsFinished();
    }

    // ---- centrifuge ----------------------------------------------------------------------------

    public static void centrifuge(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title("centrifuge", "Separating Items in the Centrifuge");
        scene.configureBasePlate(0, 0, 5);
        scene.scaleSceneView(0.8f);
        scene.showBasePlate();
        scene.idle(10);
        BlockPos centrifuge = util.grid().at(2, 1, 2);
        BlockPos cable = util.grid().at(1, 1, 2);
        // 1x4x1 column above the core; its north face lies at z = 2
        Vec3 front = util.vector().of(2.5, 3.0, 2.0);
        Vec3 bottom = util.vector().blockSurface(centrifuge, Direction.NORTH);
        Vec3 top = util.vector().of(2.5, 5.0, 2.5);
        rewire(scene, cable, "cable", Direction.EAST, Direction.WEST);
        rewire(scene, cable.west(), "cable", Direction.EAST, Direction.WEST);

        scene.world().showSection(util.select().position(centrifuge), Direction.DOWN);
        scene.idle(20);
        scene.overlay().showText(80)
                .text("The Centrifuge splits one item into up to four different products.")
                .pointAt(front)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(90);

        scene.world().showSection(util.select().fromTo(0, 1, 2, 1, 1, 2), Direction.EAST);
        scene.idle(15);
        scene.overlay().showText(90)
                .text("It needs 200 HE per tick and stores up to 100,000 HE. Cables connect only to its bottom block.")
                .pointAt(util.vector().centerOf(cable))
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(103);

        scene.overlay().showControls(top, Pointing.DOWN, 60).rightClick().withItem(new ItemStack(Items.IRON_ORE));
        scene.idle(10);
        scene.overlay().showText(90)
                .text("Right-click it to open the GUI. The input slot only takes items that have a centrifuge recipe. Each item takes 10 seconds.")
                .pointAt(front)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(100);
        scene.overlay().showText(90)
                .text("The products fill the 4 output slots: Iron Ore, for example, gives Iron Powder and Gravel. The centrifuge stops when an output slot is full.")
                .pointAt(front)
                .placeNearTarget();
        scene.idle(100);

        scene.overlay().showControls(top, Pointing.DOWN, 50).withItem(new ItemStack(Items.REDSTONE_ORE));
        scene.idle(10);
        scene.overlay().showText(100)
                .text("Raw ores work just like ore blocks, so Silk Touch is not needed. Redstone Ore is an early source of mercury: besides redstone, it gives Drops of Mercury.")
                .pointAt(front)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(110);

        scene.overlay().showControls(top, Pointing.DOWN, 50).withItem(item("crystal_iron"));
        scene.idle(10);
        scene.overlay().showText(100)
                .text("Ore crystals from the Ore Acidizer give more powder and add byproducts: Iron Crystals also give Titanium and Lithium Powder.")
                .pointAt(front)
                .placeNearTarget();
        scene.idle(110);

        scene.overlay().showText(80)
                .text("Hoppers can fill the input and take the products out through the bottom block.")
                .pointAt(bottom)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(90);

        scene.overlay().showControls(top, Pointing.DOWN, 70).withItem(item("upgrade_speed_1"));
        scene.idle(10);
        scene.overlay().showText(120)
                .colored(PonderPalette.BLUE)
                .text("Two upgrade slots take Speed, Power Saving and Overdrive upgrades, up to level 3. Each Speed level adds the base speed and the base power draw once more, Power Saving divides the draw by 2, 3 or 4, and Overdrive makes it 6, 11 or 16 times as fast but adds 50 times the base draw per level.")
                .pointAt(front)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(130);
        scene.markAsFinished();
    }

    // ---- chemical plant ------------------------------------------------------------------------

    /**
     * Idles while turning the mixer. BlockEntityMachineChemicalPlant#tickClient advances anim only while
     * isProgressing, and isProgressing also starts the CHEMICAL_PLANT_LOOP sound (ChemPlantSound), so the
     * scene advances anim itself one step per tick and leaves isProgressing off. The visual rotates the
     * mixer by anim * 15 degrees and slides it by sin(anim * 0.125).
     */
    private static void chemIdle(SceneBuilder scene, BlockPos core, int ticks) {
        for (int t = 0; t < ticks; t++) {
            scene.world().modifyBlockEntity(core, BlockEntityMachineChemicalPlant.class, be -> {
                be.prevAnim = be.anim;
                be.anim++;
            });
            scene.idle(1);
        }
    }

    public static void chemicalPlant(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title("chemical_plant", "Running Recipes in the Chemical Plant");
        scene.configureBasePlate(0, 0, 7);
        scene.scaleSceneView(0.85f);
        scene.showBasePlate();
        scene.idle(10);
        BlockPos core = util.grid().at(3, 1, 3);
        BlockPos cable = util.grid().at(1, 1, 3);
        BlockPos ductIn = util.grid().at(2, 1, 1);
        BlockPos ductOut = util.grid().at(4, 1, 1);
        Vec3 front = util.vector().of(3.5, 2.0, 2.0); // north face of the 3x3x3 footprint
        Vec3 top = util.vector().of(3.5, 4.0, 3.5);
        // (2,1,3) is the middle cell of the west side, (2,1,2) and (4,1,2) are the north corners of the
        // bottom ring: all of them are ports for power, fluids and items (multiblock_layouts)
        rewire(scene, cable, "cable", Direction.EAST, Direction.WEST);
        rewire(scene, cable.west(), "cable", Direction.EAST, Direction.WEST);
        for (BlockPos duct : new BlockPos[] {ductIn, ductIn.north(), ductOut, ductOut.north()})
            rewire(scene, duct, "fluid_pipe", Direction.NORTH, Direction.SOUTH);

        scene.world().showSection(util.select().position(core), Direction.DOWN);
        scene.idle(20);
        scene.overlay().showText(80)
                .text("The Chemical Plant processes items and fluids with chemical recipes.")
                .pointAt(front)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(90);

        scene.world().showSection(util.select().fromTo(0, 1, 3, 1, 1, 3), Direction.EAST);
        scene.idle(15);
        scene.overlay().showText(90)
                .text("It needs power: connect a cable to any side of its bottom layer. Fluid ducts and hoppers connect there too.")
                .pointAt(util.vector().centerOf(cable))
                .placeNearTarget()
                .attachKeyFrame();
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
        scene.overlay().showText(90)
                .text("Some recipes also need the matching Blueprints in the slot next to that button. Without them, the recipe is cleared.")
                .pointAt(front)
                .placeNearTarget();
        scene.idle(100);

        scene.world().showSection(util.select().fromTo(2, 1, 0, 4, 1, 1), Direction.SOUTH);
        scene.idle(15);
        scene.overlay().showText(110)
                .text("The chosen recipe sets the fluids of its three input and three output tanks. Input fluids arrive through ducts on the bottom layer, and fluid products are pushed out into connected ducts.")
                .pointAt(util.vector().centerOf(ductIn))
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(120);

        scene.overlay().showText(110)
                .text("Solid ingredients go into the 3 input slots and solid products land in the 3 output slots. Fluid containers can be emptied into the input tanks and filled from the output tanks in the GUI.")
                .pointAt(front)
                .placeNearTarget();
        scene.idle(120);

        scene.overlay().showText(100)
                .colored(PonderPalette.GREEN)
                .text("While it works, the mixer in its window turns. It stops when power, ingredients or room for the products run out.")
                .pointAt(front)
                .placeNearTarget()
                .attachKeyFrame();
        chemIdle(scene, core, 110);

        scene.overlay().showControls(top, Pointing.DOWN, 70).withItem(item("upgrade_speed_1"));
        chemIdle(scene, core, 10);
        scene.overlay().showText(110)
                .text("Two upgrade slots take Speed, Power Saving and Overdrive upgrades, up to level 3 each. Speed and Overdrive raise the power draw, Power Saving cuts it by 25%% per level.")
                .pointAt(front)
                .placeNearTarget()
                .attachKeyFrame();
        chemIdle(scene, core, 120);

        scene.overlay().showControls(top, Pointing.DOWN, 70).withItem(item("machine_chemical_factory"));
        chemIdle(scene, core, 10);
        scene.overlay().showText(120)
                .colored(PonderPalette.BLUE)
                .text("The Chemical Factory is its bigger version: it runs four recipes at once, each twice as fast for twice the power, and needs water for cooling, which comes out as low-pressure steam.")
                .pointAt(front)
                .placeNearTarget()
                .attachKeyFrame();
        chemIdle(scene, core, 130);
        scene.markAsFinished();
    }

    // ---- electric arc furnace ------------------------------------------------------------------

    private static final byte FRESH = BlockEntityMachineArcFurnace.ELECTRODE_FRESH;
    private static final byte USED = BlockEntityMachineArcFurnace.ELECTRODE_USED;
    private static final byte DEPLETED = BlockEntityMachineArcFurnace.ELECTRODE_DEPLETED;
    /** Pour stream length onto a basin one block below the spout (BlockEntityMachineArcFurnace#tickServer: at least 1). */
    private static final float POUR_LEN = 1.0F;

    private static void electrodes(SceneBuilder scene, BlockPos furnace, byte a, byte b, byte c) {
        scene.world().modifyBlockEntity(furnace, BlockEntityMachineArcFurnace.class, be -> {
            be.electrodes[0] = a;
            be.electrodes[1] = b;
            be.electrodes[2] = c;
        });
    }

    /**
     * Moves the lid in small steps. lid and prevLid stay equal, so ArcFurnaceSound#tick never starts its
     * looping door sound (it runs while lid != prevLid); the renderer lerps between them.
     */
    private static void moveLid(SceneBuilder scene, BlockPos furnace, float from, float to) {
        int steps = 10;
        for (int i = 1; i <= steps; i++) {
            float v = from + (to - from) * i / steps;
            scene.world().modifyBlockEntity(furnace, BlockEntityMachineArcFurnace.class, be -> {
                be.prevLid = v;
                be.lid = v;
            });
            scene.idle(2);
        }
    }

    private static void contents(SceneBuilder scene, BlockPos furnace, boolean material, int liquidIron) {
        scene.world().modifyBlockEntity(furnace, BlockEntityMachineArcFurnace.class, be -> {
            be.hasMaterial = material;
            be.liquids.clear();
            if (liquidIron > 0) be.liquids.add(new Mats.MaterialStack(Mats.MAT_IRON, liquidIron));
        });
    }

    /** Pour streams fade after 20 ticks (RenderArcFurnace), so they are renewed while pouring. */
    private static void pour(SceneBuilder scene, BlockPos furnace, int ticks) {
        for (int t = 0; t < ticks; t += 10) {
            scene.world().modifyBlockEntity(furnace, BlockEntityMachineArcFurnace.class, be -> be.streams.add(
                    new BlockEntityCrucible.PourStream(Mats.MAT_IRON.moltenColor, false, POUR_LEN, be.getLevel().getGameTime())));
            scene.idle(10);
        }
    }

    public static void arcFurnace(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title("arc_furnace", "Smelting Batches in the Electric Arc Furnace");
        scene.configureBasePlate(0, 0, 7);
        scene.scaleSceneView(0.55f);
        scene.setSceneOffsetY(-1f);
        scene.showBasePlate();
        scene.idle(10);
        BlockPos furnace = util.grid().at(3, 1, 4);
        BlockPos cable = util.grid().at(0, 1, 3);
        BlockPos basin = util.grid().at(3, 1, 1);
        // footprint x 1..5, y 1..5, z 2..6; the front (facing north) is the z = 2 face
        Vec3 front = util.vector().of(3.5, 3.0, 2.0);
        Vec3 top = util.vector().of(3.5, 6.0, 4.5);
        BlockPos[] ports = {
                util.grid().at(2, 1, 2), util.grid().at(4, 1, 2),
                util.grid().at(1, 1, 3), util.grid().at(1, 1, 5),
                util.grid().at(5, 1, 3), util.grid().at(5, 1, 5)
        };
        rewire(scene, cable, "cable", Direction.EAST, Direction.WEST); // east arm: the west port (1,1,3)

        scene.world().showSection(util.select().position(furnace), Direction.DOWN);
        scene.idle(20);
        scene.overlay().showText(90)
                .text("The Electric Arc Furnace runs on electricity and smelts or melts a whole batch of items at once.")
                .pointAt(front)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(100);

        for (BlockPos port : ports)
            scene.overlay().chaseBoundingBoxOutline(PonderPalette.GREEN, port, new AABB(port), 110);
        scene.world().showSection(util.select().position(cable), Direction.EAST);
        scene.idle(15);
        scene.overlay().showText(100)
                .text("It draws 1000 HE per tick while working and stores up to 2.5 MHE. Cables connect to six ports on the bottom layer: two on the front and two on each side.")
                .pointAt(util.vector().centerOf(cable))
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(55);
        scene.rotateCameraY(90); // the east side ports
        scene.idle(55);
        scene.rotateCameraY(-90);
        scene.idle(20);

        scene.overlay().showControls(top, Pointing.DOWN, 60).rightClick().withItem(item("arc_electrode_graphite"));
        scene.idle(10);
        electrodes(scene, furnace, FRESH, FRESH, FRESH);
        scene.overlay().showText(110)
                .text("It needs an electrode in each of its three electrode slots. Graphite electrodes last 10 batches, Lanthanium 100, Desh 500 and Saturnite 1500.")
                .pointAt(top)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(120);

        electrodes(scene, furnace, USED, DEPLETED, USED);
        scene.overlay().showText(100)
                .colored(PonderPalette.RED)
                .text("Every batch wears all three electrodes by one use. A used-up electrode turns into a Molten Electrode, and the furnace stops until it is replaced.")
                .pointAt(top)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(110);
        electrodes(scene, furnace, FRESH, FRESH, FRESH);
        scene.idle(10);

        moveLid(scene, furnace, 0f, 1f);
        contents(scene, furnace, true, 0);
        scene.idle(10);
        scene.overlay().showText(110)
                .text("When it has power but no work, it lifts its lid. Items to smelt go into the 20 grid slots, only 1 item per slot without upgrades. Hoppers fill a queue that is loaded into the grid while the lid is up.")
                .pointAt(front)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(120);

        moveLid(scene, furnace, 1f, 0f);
        electrodes(scene, furnace, USED, USED, USED);
        scene.idle(10);
        scene.overlay().showText(110)
                .colored(PonderPalette.GREEN)
                .text("With material, electrodes and power, the lid closes and the whole batch is processed at once in 20 seconds. The products stay in the grid; take them out when the lid opens again.")
                .pointAt(front)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(120);

        scene.world().showSection(util.select().position(basin), Direction.DOWN);
        scene.idle(10);
        contents(scene, furnace, false, BlockEntityMachineArcFurnace.MAX_LIQUID / 2);
        moveLid(scene, furnace, 0f, 1f);
        scene.overlay().showText(120)
                .text("A button in its GUI switches to liquid mode: the batch melts into liquid metal instead, up to 128 blocks' worth. While the lid is up, it pours out of the front spout into foundry blocks below. A new batch starts only once it is empty.")
                .pointAt(util.vector().topOf(basin))
                .placeNearTarget()
                .attachKeyFrame();
        pour(scene, furnace, 130);

        scene.overlay().showControls(top, Pointing.DOWN, 50).rightClick().withItem(new ItemStack(Items.IRON_SHOVEL));
        scene.idle(10);
        contents(scene, furnace, false, 0);
        scene.overlay().showText(80)
                .text("Right-click it with a shovel to scoop the liquid metal out as scraps.")
                .pointAt(top)
                .placeNearTarget();
        scene.idle(90);

        scene.overlay().showControls(top, Pointing.DOWN, 70).withItem(item("upgrade_speed_1"));
        scene.idle(10);
        scene.overlay().showText(120)
                .colored(PonderPalette.BLUE)
                .text("Its upgrade slot takes Speed upgrades up to level 3: batches run 3, 5 or 7 times as fast and each grid slot holds 4, 8 or 16 items, but the power draw grows 5 times per level.")
                .pointAt(front)
                .placeNearTarget()
                .attachKeyFrame();
        scene.idle(130);
        scene.markAsFinished();
    }
}
