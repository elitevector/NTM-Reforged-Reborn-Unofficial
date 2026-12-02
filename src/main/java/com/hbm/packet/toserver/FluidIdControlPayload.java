// SPDX-FileCopyrightText: 2026 movblock <admin@movblock.mov>
// SPDX-License-Identifier: LGPL-3.0-only

package com.hbm.packet.toserver;

import com.hbm.items.ModDataComponents;
import com.hbm.items.machine.FluidIdentifierData;
import com.hbm.items.machine.FluidIdentifierItem;
import com.hbm.lib.Library;
import com.hbm.packet.IPayloadHandlerContext;
import com.hbm.packet.threading.ThreadedPayload;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;
import org.jetbrains.annotations.NotNull;
import org.jspecify.annotations.Nullable;

public final class FluidIdControlPayload extends ThreadedPayload {

    public static final Type<FluidIdControlPayload> TYPE =
            new Type<>(Library.id("fluid_id_control"));
    public static final StreamCodec<ByteBuf, FluidIdControlPayload> STREAM_CODEC =
            streamCodec(FluidIdControlPayload::decode);

    private static final StreamCodec<ByteBuf, List<String>> BOOKMARK_CODEC =
            ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list(FluidIdentifierData.MAX_BOOKMARKS));

    private final boolean primary;
    private final String fluidId;
    // orig-update [022]: null for a primary/secondary pick, else the full bookmark list
    private final @Nullable List<String> bookmarks;

    public FluidIdControlPayload(boolean primary, String fluidId) {
        this(primary, fluidId, null);
    }

    private FluidIdControlPayload(boolean primary, String fluidId, @Nullable List<String> bookmarks) {
        this.primary = primary;
        this.fluidId = fluidId;
        this.bookmarks = bookmarks;
    }

    /** 1.7.10 GUIScreenFluid.onGuiClosed: the "bookmarks" int array sent back to the held item. */
    public static FluidIdControlPayload bookmarks(List<String> fluidIds) {
        return new FluidIdControlPayload(false, "", List.copyOf(fluidIds));
    }

    private static FluidIdControlPayload decode(ByteBuf buf) {
        boolean primary = ByteBufCodecs.BOOL.decode(buf);
        String fluidId = ByteBufCodecs.STRING_UTF8.decode(buf);
        List<String> bookmarks = buf.readBoolean() ? BOOKMARK_CODEC.decode(buf) : null;
        return new FluidIdControlPayload(primary, fluidId, bookmarks);
    }

    public static void handleServer(FluidIdControlPayload payload, IPayloadHandlerContext ctx) {
        if (!(ctx.player() instanceof ServerPlayer sp)) return;
        ItemStack stack = sp.getMainHandItem();
        if (payload.bookmarks != null) {
            if (!(stack.getItem() instanceof FluidIdentifierItem)) return;
            List<Fluid> fluids = new ArrayList<>();
            for (String id : payload.bookmarks) {
                ResourceLocation key = ResourceLocation.tryParse(id);
                if (key == null || !BuiltInRegistries.FLUID.containsKey(key)) continue;
                Fluid bookmarked = BuiltInRegistries.FLUID.get(key);
                if (!fluids.contains(bookmarked)) fluids.add(bookmarked);
            }
            FluidIdentifierData data =
                    stack.getOrDefault(
                            ModDataComponents.FLUID_IDENTIFIER.get(), FluidIdentifierData.EMPTY);
            stack.set(ModDataComponents.FLUID_IDENTIFIER.get(), data.withBookmarks(fluids));
            return;
        }
        Fluid fluid = BuiltInRegistries.FLUID.get(ResourceLocation.parse(payload.fluidId));
        if (stack.getItem() instanceof FluidIdentifierItem) {
            FluidIdentifierData data =
                    stack.getOrDefault(
                            ModDataComponents.FLUID_IDENTIFIER.get(), FluidIdentifierData.EMPTY);
            stack.set(
                    ModDataComponents.FLUID_IDENTIFIER.get(),
                    payload.primary ? data.withPrimary(fluid) : data.withSecondary(fluid));
        }
    }

    @Override
    public void toBytes(ByteBuf buf) {
        ByteBufCodecs.BOOL.encode(buf, primary);
        ByteBufCodecs.STRING_UTF8.encode(buf, fluidId);
        buf.writeBoolean(bookmarks != null);
        if (bookmarks != null) BOOKMARK_CODEC.encode(buf, bookmarks);
    }

    @Override
    public @NotNull Type<FluidIdControlPayload> type() {
        return TYPE;
    }
}
