// SPDX-FileCopyrightText: 2026 SecretAgent12
// SPDX-License-Identifier: LGPL-3.0-only
// Additional terms under GPL-3.0 section 7 apply: see NOTICE.md

package com.hbm.integration.ponder;

import com.hbm.lib.Library;
import net.createmod.ponder.api.registration.PonderPlugin;
import net.createmod.ponder.api.registration.PonderSceneRegistrationHelper;
import net.createmod.ponder.api.registration.PonderTagRegistrationHelper;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.ModList;

/** backport: NTM's Ponder scenes. Schematics: assets/hbm/ponder/*.nbt, texts: hbm.ponder.* keys. */
public final class NTMPonderPlugin implements PonderPlugin {

    @Override
    public String getModId() {
        return "hbm";
    }

    @Override
    public void registerScenes(PonderSceneRegistrationHelper<ResourceLocation> helper) {
        // the boiler's own scene first, then firebox_boiler; the steam cycle overview comes last
        PonderBoilerScenes.register(helper); // boiler, condensers and cooling towers
        ResourceLocation firebox = Library.id("heater_firebox");
        ResourceLocation boiler = Library.id("machine_boiler");
        ResourceLocation furnace = Library.id("furnace_steel");

        helper.forComponents(firebox, boiler)
                .addStoryBoard("firebox_boiler", NTMPonderScenes::fireboxBoiler);
        helper.forComponents(firebox, furnace)
                .addStoryBoard("firebox_furnace", NTMPonderScenes::fireboxFurnace);
        PonderFluidScenes.register(helper); // fluid ducts, duct types, valves
        PonderMachineScenes.register(helper); // Stirling, FEnSU, gas centrifuge, assembly machine
        PonderFoundryScenes.register(helper); // crucible, foundry channel, mustard willow
        PonderPowerScenes.register(helper); // SILEX + FEL, power grid
        PonderSteamScenes.register(helper); // turbines, then the steam cycle overview (last at every participant)
        PonderOilScenes.register(helper); // oil derrick, pumpjack, refinery, fractioning tower, flare stack
        PonderProcessingScenes.register(helper); // burner and electric press, shredder, centrifuge, chemical plant, arc furnace
        PonderGeneratorScenes.register(helper); // wood burner, diesel generator, combustion engine, solar tower boiler
        PonderLogisticsScenes.register(helper); // tank, conveyors, autocrafter, large mining drill, mining laser
        // backport: Create electric motors, only with Create (their blocks exist only then)
        if (ModList.get().isLoaded("create"))
            com.hbm.integration.create.motor.CreateMotorScenes.registerScenes(helper);
    }

    @Override
    public void registerTags(PonderTagRegistrationHelper<ResourceLocation> helper) {
        PonderSteamScenes.registerTags(helper); // tag "steam": every block of the steam cycle
        if (ModList.get().isLoaded("create"))
            com.hbm.integration.create.motor.CreateMotorScenes.registerTags(helper);
    }
}
