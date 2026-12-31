// SPDX-FileCopyrightText: 2026 SecretAgent12
// SPDX-License-Identifier: LGPL-3.0-only
// Additional terms under GPL-3.0 section 7 apply: see NOTICE.md

package com.hbm.compat.opencomputers;

import li.cil.oc.api.Driver;

/**
 * Entry point for the optional OpenComputers: Rebooted integration.
 *
 * This class is called only after the loader confirms that OC:R is present. Keep all OC API references
 * inside this package so a client/server without OC:R never links those classes.
 */
public final class OpenComputersCompat {

    private OpenComputersCompat() {}

    public static void register() {
        Driver.add(new NtmEnergyDriver());
    }
}
