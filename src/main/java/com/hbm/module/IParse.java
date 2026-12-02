// SPDX-FileCopyrightText: 2026 movblock <admin@movblock.mov>
// SPDX-FileCopyrightText: Contributors to Hbm's Nuclear Tech Mod
// SPDX-License-Identifier: LGPL-3.0-only

package com.hbm.module;

import com.hbm.data.MachineData;
import com.mojang.serialization.Codec;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import com.hbm.backport.storage.ValueInput;
import com.hbm.backport.storage.ValueOutput;

public interface IParse {

    EnumStatementReturn eval(ParseContext ctx, String line);

    void generateJumpPoints(ParseContext ctx, String line, int index);

    enum EnumStatementReturn {
        OK(false),
        UNRECOGNIZED_COMMAND(true),
        END_TICK(false),
        SHUTDOWN(false),
        SKIP(false),
        UNDEFINED(true),
        STACK_EXCEEDED(true),
        /** Parameters expected but not supplied */
        PARAMETER_MISSING(true),
        /** Parameters not within expected numeric range */
        PARAMETER_OOB(true),
        /** Parameters not in expected format */
        PARAMETER_PARSE_ERROR(true),
        /** Jump to undefined destination */
        NO_DESTINATION(true),
        /** Calculation has failed, likely to values not being numbers or malformed statements */
        ARITHMETIC_EXCEPTION(true),
        /** Buffer contents are required, but not present */
        BUFFER_EMPTY(true);

        public final boolean error;

        EnumStatementReturn(boolean error) {
            this.error = error;
        }
    }

    final class ParseContext {
        public Level world;
        public CompoundTag variables = new CompoundTag();
        public final HashMap<String, Integer> jmp = new HashMap<>();
        public String splitString = ";";
        public int clockSpeed = 1;
        public int current = 0;
        private String buffer = "";
        private final String[] stack = new String[MachineData.AUTOCAL_MAX_STACK_SIZE.get()];
        private int stackSize = 0;

        public ParseContext() {
            Arrays.fill(stack, "");
        }

        public String readBuffer() {
            return buffer;
        }

        public boolean writeBuffer(String buffer) {
            if (buffer.length() > MachineData.AUTOCAL_MAX_BUFFER_LENGTH.get()) {
                this.buffer = buffer.substring(0, MachineData.AUTOCAL_MAX_BUFFER_LENGTH.get());
                return false;
            }

            this.buffer = buffer;
            return true;
        }

        public boolean push(String line) {
            if (stackSize >= stack.length) return false;
            if (line.length() > MachineData.AUTOCAL_MAX_BUFFER_LENGTH.get())
                line = line.substring(0, MachineData.AUTOCAL_MAX_BUFFER_LENGTH.get());
            stack[stackSize] = line;
            stackSize++;
            return true;
        }

        public String pop() {
            if (stackSize <= 0) return null;
            String ret = stack[stackSize - 1];
            stack[stackSize - 1] = "";
            stackSize--;
            return ret;
        }

        public String peek() {
            if (stackSize <= 0) return null;
            return stack[stackSize - 1];
        }

        public void turnOff() {
            clockSpeed = 1;
            current = 0;
            buffer = "";
            if (!variables.isEmpty()) variables = new CompoundTag();
        }

        public void load(ValueInput input, String[] script, IParse parser) {
            current = input.getIntOr("current", current);
            clockSpeed = input.getIntOr("clockSpeed", clockSpeed);
            buffer = input.getStringOr("buffer", buffer);
            splitString = input.getStringOr("splitString", splitString);
            variables = input.read("variables", CompoundTag.CODEC).orElseGet(CompoundTag::new);

            List<String> saved = input.read("stack", Codec.STRING.listOf()).orElse(List.of());
            stackSize = Math.min(saved.size(), stack.length);
            Arrays.fill(stack, "");
            for (int i = 0; i < stackSize; i++) stack[i] = saved.get(i);
            for (int i = 0; i < script.length; i++) parser.generateJumpPoints(this, script[i], i);
        }

        public void save(ValueOutput output) {
            output.putInt("current", current);
            output.putInt("clockSpeed", clockSpeed);
            output.putString("buffer", buffer);
            output.putString("splitString", splitString);
            output.store("variables", CompoundTag.CODEC, variables);
            output.store(
                    "stack", Codec.STRING.listOf(), Arrays.asList(stack).subList(0, stackSize));
        }
    }
}
