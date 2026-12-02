// SPDX-FileCopyrightText: 2026 SecretAgent12
// SPDX-License-Identifier: LGPL-3.0-only
// Additional terms under GPL-3.0 section 7 apply: see NOTICE.md

package com.hbm.packet.toclient;

import com.hbm.lib.Library;
import com.hbm.packet.IPayloadHandlerContext;
import com.hbm.packet.threading.ThreadedPayload;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import org.jetbrains.annotations.NotNull;

/** Stands in for the original's AuxParticlePacketNT with type "asat": no data, the client rolls the rest. */
public final class ASATEffectPayload extends ThreadedPayload {

    public static final Type<ASATEffectPayload> TYPE = new Type<>(Library.id("asat_effect"));
    public static final StreamCodec<ByteBuf, ASATEffectPayload> STREAM_CODEC =
            streamCodec(buf -> asatFlash());

    public ASATEffectPayload() {}

    private static ASATEffectPayload asatFlash() {
        return new ASATEffectPayload();
    }

    public static void handleClient(ASATEffectPayload payload, IPayloadHandlerContext ctx) {
        {
            ClientParticlePayloadHandlers.handle(payload);
        }
    }

    @Override
    public void toBytes(ByteBuf buf) {}

    @Override
    public @NotNull Type<ASATEffectPayload> type() {
        return TYPE;
    }
}
