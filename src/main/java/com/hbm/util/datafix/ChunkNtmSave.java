// SPDX-FileCopyrightText: 2026 SecretAgent12
// SPDX-License-Identifier: LGPL-3.0-only
// Additional terms under GPL-3.0 section 7 apply: see NOTICE.md

package com.hbm.util.datafix;

import com.hbm.blocks.multiblock.MultiblockCoreIndex;
import com.hbm.entity.item.PendingFallers;
import com.hbm.interfaces.injected.IChunkExtension;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.Arrays;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.ChunkDataEvent;

/**
 * The NTM part of a saved chunk: multiblock core index, pending fallers, duct fluids and the data
 * version stamp. Written by MixinSerializableChunkData at the end of ChunkSerializer.write.
 *
 * <p>backport-fix: BF-142 — a player's region came without any NTM data in any chunk, while the
 * data other mods add on NeoForge's ChunkDataEvent.Save was there: on that server the chunk tag
 * reached the disk without passing our ChunkSerializer.write hook. The same data is now also
 * written from ChunkDataEvent.Save (fired by ChunkMap.save right after ChunkSerializer.write)
 * when the tag doesn't carry it yet; on a normal server the stamp is already there and nothing
 * happens.
 */
public final class ChunkNtmSave {

    private ChunkNtmSave() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(
                (ChunkDataEvent.Save event) -> {
                    if (!(event.getLevel() instanceof ServerLevel)) return;
                    CompoundTag tag = event.getData();
                    if (tag == null || tag.contains(HbmDataFixers.VERSION_KEY)) return;
                    write(event.getChunk(), tag);
                });
    }

    public static void write(ChunkAccess chunk, CompoundTag tag) {
        HbmDataFixers.stamp(tag);
        long[] entries = MultiblockCoreIndex.copyForSave(chunk);
        if (entries != null && entries.length != 0x0)
            tag.putLongArray(
                    IChunkExtension.CORE_INDEX_NBT_KEY, Arrays.copyOf(entries, entries.length));
        int fallers = chunk.hbm$pendingFallerSize();
        if (0 != fallers) {
            tag.put(
                    IChunkExtension.PENDING_FALLERS_NBT_KEY,
                    PendingFallers.save(
                            chunk.hbm$pendingFallerPositions(),
                            chunk.hbm$pendingFallerStates(),
                            fallers));
        }
        // 26.x copyOf only carries a non-empty map over to write
        Long2ObjectOpenHashMap<String> fluids = chunk.hbm$ductFluids();
        if (fluids != null && fluids.size() > 0) {
            long[] positions = new long[fluids.size()];
            ListTag ids = new ListTag();
            int i = 0;
            for (var entry : fluids.long2ObjectEntrySet()) {
                positions[i++] = entry.getLongKey();
                ids.add(StringTag.valueOf(entry.getValue()));
            }
            CompoundTag out = new CompoundTag();
            out.putLongArray("pos", positions);
            out.put("fluid", ids);
            tag.put(IChunkExtension.DUCT_FLUIDS_NBT_KEY, out);
        }
    }
}
