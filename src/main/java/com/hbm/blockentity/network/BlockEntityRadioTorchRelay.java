// SPDX-FileCopyrightText: HbmMods (The Bobcat)
// SPDX-FileCopyrightText: 2026 SecretAgent12
// SPDX-License-Identifier: LGPL-3.0-only

package com.hbm.blockentity.network;

import com.hbm.backport.Nbt;
import com.hbm.backport.storage.ValueInput;
import com.hbm.backport.storage.ValueOutput;
import com.hbm.blockentity.network.RTTYSystem.RTTYChannel;
import com.hbm.blocks.ModBlockEntities;
import com.hbm.packet.SyncField;
import com.hbm.util.Calculator;
import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.state.BlockState;

/** Redstone-over-radio calculation relay: evaluates an expression with $channel$ variables. */
public final class BlockEntityRadioTorchRelay extends BlockEntityRadioTorch {

    private static final Codec<Map<String, String>> VARIABLES_CODEC =
            Codec.unboundedMap(Codec.STRING, Codec.STRING);
    private static final int EXPRESSION_UNIT = 4;
    private static final int RESULT_UNIT = 5;

    public boolean forceUpdate = false;

    @SyncField(units = 1L << EXPRESSION_UNIT)
    public String expression = "";

    /** channel name -> last received value */
    public Map<String, String> variables = new LinkedHashMap<>();

    @SyncField(units = 1L << RESULT_UNIT)
    public double result = 0D;

    public BlockEntityRadioTorchRelay(BlockPos pos, BlockState state) {
        super(ModBlockEntities.RTTY_RELAY.get(), pos, state);
    }

    @Override
    public void tickServer() {

        if (!this.expression.isEmpty() && !this.channel.isEmpty()) {

            boolean sendUpdate = false;

            for (Map.Entry<String, String> entry : variables.entrySet()) {

                RTTYChannel chan = RTTYSystem.listen(level, entry.getKey());
                if (chan == null) continue;

                String rec = "" + chan.signal;

                if (this.polling || this.forceUpdate || !rec.equals(entry.getValue())) {
                    if (this.polling && chan.timeStamp < level.getGameTime() - 1) rec = "0";
                    entry.setValue(rec);
                    sendUpdate = true;
                }
            }

            // if at least once value has changed, either through polling or actual state change,
            // caluculate and send the result
            if (sendUpdate) {
                // backport: the original lets a malformed expression throw out of the tick
                // (a crash); here a bad expression just sends nothing, like the AUTOCAL's
                // arithmetic error
                try {
                    this.result = Calculator.evaluateExpression(this.generateExpression());
                    RTTYSystem.broadcast(level, channel, "" + this.result);
                } catch (Exception ignored) {
                }
            }
        }

        super.tickServer();
    }

    @Override
    protected void loadRadio(ValueInput input) {
        polling = input.getBooleanOr("p", false);
        channel = input.getStringOr("c", "");
        expression = input.getStringOr("e", "");
        result = input.getDoubleOr("l", 0D);
        variables = new LinkedHashMap<>(input.read("v", VARIABLES_CODEC).orElse(Map.of()));
    }

    @Override
    protected void saveRadio(ValueOutput output) {
        output.putBoolean("p", polling);
        output.putString("c", channel);
        output.putString("e", expression);
        output.putDouble("l", result);
        output.store("v", VARIABLES_CODEC, variables);
    }

    public void setChannel(String channel) {
        if (this.channel.equals(channel)) return;

        this.channel = channel;
        this.forceUpdate = true;
    }

    public void setExpression(String expression) {
        if (this.expression.equals(expression)) return;

        this.expression = expression;
        this.forceUpdate = true;

        this.variables = new LinkedHashMap<>();

        List<String> vars = getVariablesFromExpression();
        for (String var : vars) this.variables.put(var, "");
    }

    @Override
    protected void receiveRadioControl(CompoundTag data) {
        if (data.contains("p")) this.polling = Nbt.getBooleanOr(data, "p", polling);
        if (data.contains("e")) this.setExpression(Nbt.getStringOr(data, "e", expression));
        if (data.contains("c")) this.setChannel(Nbt.getStringOr(data, "c", channel));
    }

    /** Substitutes all varnames with the actual variable values */
    public String generateExpression() {
        if (!expression.contains("$")) return expression;

        StringBuilder joined = new StringBuilder();
        StringBuilder var = new StringBuilder();
        boolean readingVar = false;

        for (char c : expression.toCharArray()) {

            if (c == '$') {
                if (!readingVar) {
                    readingVar = true;
                } else {
                    String varName = var.toString();
                    String variable = variables.getOrDefault(varName, "");
                    if (variable.isEmpty()) variable = "0";
                    joined.append(variable);
                    var.delete(0, var.length());
                    readingVar = false;
                }
            } else {
                if (readingVar) {
                    var.append(c);
                } else {
                    joined.append(c);
                }
            }
        }

        return joined.toString();
    }

    /** Extracts all the variable names from the current expression */
    public List<String> getVariablesFromExpression() {
        List<String> vars = new ArrayList<>();
        if (!expression.contains("$")) return vars;

        StringBuilder var = new StringBuilder();
        boolean readingVar = false;

        for (char c : expression.toCharArray()) {

            if (c == '$') {
                if (!readingVar) {
                    readingVar = true;
                } else {
                    String varName = var.toString();
                    vars.add(varName);
                    var.delete(0, var.length());
                    readingVar = false;
                }
            } else {
                if (readingVar) {
                    var.append(c);
                }
            }
        }

        return vars;
    }

    @Override
    public long syncUnitMask() {
        return (super.syncUnitMask() | 1L << EXPRESSION_UNIT | 1L << RESULT_UNIT)
                & ~(0xcL | SIGNAL_MASK);
    }

    @Override
    public void writeSyncUnit(int unit, ByteBuf output) {
        switch (unit) {
            case EXPRESSION_UNIT -> writeString(output, expression);
            case RESULT_UNIT -> output.writeDouble(result);
            default -> super.writeSyncUnit(unit, output);
        }
    }

    @Override
    public void readSyncUnit(int unit, ByteBuf input) {
        switch (unit) {
            case EXPRESSION_UNIT -> expression = readString(input);
            case RESULT_UNIT -> result = input.readDouble();
            default -> super.readSyncUnit(unit, input);
        }
    }
}
