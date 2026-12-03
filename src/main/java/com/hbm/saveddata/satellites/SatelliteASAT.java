// SPDX-FileCopyrightText: HbmMods (The Bobcat)
// SPDX-FileCopyrightText: 2026 SecretAgent12
// SPDX-License-Identifier: LGPL-3.0-only

package com.hbm.saveddata.satellites;

import com.hbm.items.ModItems;
import com.hbm.particle.helper.ASATCreator;
import com.hbm.saveddata.SatelliteSavedData;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;

public class SatelliteASAT extends Satellite {

    public static final String CMD_GETMISSILECOUNT = "getmissilecount";
    public static final String CMD_FIRE = "fire";

    public static final MapCodec<SatelliteASAT> CODEC =
            RecordCodecBuilder.mapCodec(
                    i ->
                            i.group(
                                            Codec.INT
                                                    .optionalFieldOf("missilesLoaded", 0)
                                                    .forGetter(sat -> sat.missilesLoaded))
                                    .apply(i, SatelliteASAT::new));

    public int missilesLoaded = 0;

    public SatelliteASAT() {}

    private SatelliteASAT(int missilesLoaded) {
        this.missilesLoaded = missilesLoaded;
    }

    @Override
    public SatelliteType type() {
        return SatelliteType.ASAT;
    }

    @Override
    public List<Component> getInfo(ServerLevel level) {
        return List.of(
                Component.translatable(type().stationNameKey()),
                Component.translatable("satellite.missilesLoaded", missilesLoaded));
    }

    @Override
    public void onPartDelivered(ServerLevel level, ItemStack part) {
        if (part.is(ModItems.SATELLITE_ASAT_AMMO.get())) {
            this.missilesLoaded = Mth.clamp(this.missilesLoaded + 2, 0, 4);
        }
        SatelliteSavedData.get(level).setDirty();
    }

    @Override
    protected void onCommandImpl(ServerLevel level, String... cmd) {
        if (cmd.length <= 0) return;

        if (cmd[0].equals(CMD_GETMISSILECOUNT)) {
            this.tx = "" + this.missilesLoaded;
            return;
        }

        if (cmd[0].equals(CMD_FIRE) && cmd.length == 2) {

            if (this.missilesLoaded <= 0) {
                this.tx = "NO AMMO";
                return;
            }

            String target = cmd[1];
            SatelliteSavedData data = SatelliteSavedData.get(level);
            int freq = data.getFreqFromTargetId(target);

            if (data.isFreqTaken(freq)
                    && (rand.nextBoolean() || target.equals(this.getPositionData()))) {
                data.descend(freq);
                ASATCreator.composeEffect(level);
                this.tx = "TARGET DESTROYED";
            } else {
                this.tx = "TARGET MISSED";
            }

            this.missilesLoaded--;
            data.setDirty();
        }
    }
}
