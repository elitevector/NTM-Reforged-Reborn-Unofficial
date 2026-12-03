// SPDX-FileCopyrightText: HbmMods (The Bobcat)
// SPDX-FileCopyrightText: 2026 SecretAgent12
// SPDX-License-Identifier: LGPL-3.0-only

package com.hbm.handler;

import java.io.File;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;
import java.util.Random;
import net.minecraft.util.Mth;

public class Identity {

    public static int value = -1;
    public static final int FALLBACK = 666;
    public static final int MIN = 0;
    public static final int MAX = 65_535;
    public static final String FILE_NAME = "identity";

    public static void init(File dir) {

        File idFile = new File(dir, FILE_NAME);

        if (idFile.exists() && idFile.isFile()) {
            try {
                List<String> lines = Files.readAllLines(idFile.toPath(), StandardCharsets.US_ASCII);
                String line = lines.isEmpty() ? null : lines.get(0);
                value = Mth.clamp(Integer.parseInt(line), MIN, MAX);
            } catch (Throwable e) {
            }
        }

        if (value == -1) {
            try {
                PrintWriter printer = new PrintWriter(idFile, StandardCharsets.US_ASCII.name());
                int newValue = new Random().nextInt(MAX + 1);
                // Bob's quirk: writes the old value (-1), next start reads it as 0
                printer.write(value + "");
                printer.close();
                value = newValue;
            } catch (Throwable e) {
            }
        }

        if (value == -1) value = FALLBACK;
    }
}
