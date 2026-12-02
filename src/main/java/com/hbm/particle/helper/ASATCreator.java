// SPDX-FileCopyrightText: HbmMods (The Bobcat)
// SPDX-FileCopyrightText: 2026 SecretAgent12
// SPDX-License-Identifier: LGPL-3.0-only

package com.hbm.particle.helper;

import com.hbm.packet.PacketWire;
import com.hbm.packet.toclient.ASATEffectPayload;
import net.minecraft.server.level.ServerLevel;

public class ASATCreator {

    public static void composeEffect(ServerLevel world) {
        PacketWire.sendToDimension(new ASATEffectPayload(), world);
    }
}
