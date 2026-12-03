// SPDX-FileCopyrightText: HbmMods (The Bobcat)
// SPDX-FileCopyrightText: 2026 SecretAgent12
// SPDX-License-Identifier: LGPL-3.0-only

package com.hbm.items.weapon.sedna.factory;

import com.hbm.config.ConfigEntry;
import com.hbm.config.ConfigEntry.Domain;
import com.hbm.config.NeoForgeHbmConfig;
import java.util.List;
import java.util.Locale;

/**
 * Gun, turret and power armor damage values, editable in game with /ntmserver. Upstream keeps them
 * in its server config (one ConfigWrapper per factory); here they live in their own file,
 * hbm-guns.toml (Domain.GUNS), under the upstream key names in lower case.
 */
public class GunValues {

    public static final ConfigEntry<Double> GUN_DOUBLE_BARREL_DAMAGE =
            gun("GUN_DOUBLE_BARREL_DAMAGE", 30D);
    public static final ConfigEntry<Double> GUN_SACRED_DRAGON_DAMAGE =
            gun("GUN_SACRED_DRAGON_DAMAGE", 45D);
    public static final ConfigEntry<Double> GUN_HERETIC_DAMAGE = gun("GUN_HERETIC_DAMAGE", 100D);

    public static final ConfigEntry<Double> GUN_MARES_LEG_DAMAGE = gun("GUN_MARES_LEG_DAMAGE", 16D);
    public static final ConfigEntry<Double> GUN_MARES_LEG_AKIMBO_LEFT_DAMAGE =
            gun("GUN_MARES_LEG_AKIMBO_LEFT_DAMAGE", 16D);
    public static final ConfigEntry<Double> GUN_MARES_LEG_AKIMBO_RIGHT_DAMAGE =
            gun("GUN_MARES_LEG_AKIMBO_RIGHT_DAMAGE", 16D);
    public static final ConfigEntry<Double> GUN_BROKEN_DAMAGE = gun("GUN_BROKEN_DAMAGE", 48D);
    public static final ConfigEntry<Double> GUN_LIBERATOR_DAMAGE = gun("GUN_LIBERATOR_DAMAGE", 16D);
    public static final ConfigEntry<Double> GUN_SPAS_DAMAGE = gun("GUN_SPAS_DAMAGE", 32D);
    public static final ConfigEntry<Double> GUN_AUTOSHOTGUN_DAMAGE =
            gun("GUN_AUTOSHOTGUN_DAMAGE", 48D);
    public static final ConfigEntry<Double> GUN_SHREDDER_DAMAGE = gun("GUN_SHREDDER_DAMAGE", 50D);
    public static final ConfigEntry<Double> GUN_SEXY_DAMAGE = gun("GUN_SEXY_DAMAGE", 64D);

    public static final ConfigEntry<Double> GUN_AM180_DAMAGE = gun("GUN_AM180_DAMAGE", 2D);
    public static final ConfigEntry<Double> GUN_STARF_DAMAGE = gun("GUN_STARF_DAMAGE", 12.5D);
    public static final ConfigEntry<Double> GUN_STARF_AKIMBO_LEFT_DAMAGE =
            gun("GUN_STARF_AKIMBO_LEFT_DAMAGE", 12.5D);
    public static final ConfigEntry<Double> GUN_STARF_AKIMBO_RIGHT_DAMAGE =
            gun("GUN_STARF_AKIMBO_RIGHT_DAMAGE", 12.5D);

    public static final ConfigEntry<Double> GUN_LIGHT_REVOLVER_DAMAGE =
            gun("GUN_LIGHT_REVOLVER_DAMAGE", 7.5D);
    public static final ConfigEntry<Double> GUN_ATLAS_DAMAGE = gun("GUN_ATLAS_DAMAGE", 12.5D);
    public static final ConfigEntry<Double> GUN_DANI_CELESTIAL_DAMAGE =
            gun("GUN_DANI_CELESTIAL_DAMAGE", 15D);
    public static final ConfigEntry<Double> GUN_DANI_LUNAR_DAMAGE =
            gun("GUN_DANI_LUNAR_DAMAGE", 15D);

    public static final ConfigEntry<Double> GUN_ABERRATOR_DAMAGE =
            gun("GUN_ABERRATOR_DAMAGE", 100D);
    public static final ConfigEntry<Double> GUN_EOTT_LEFT_DAMAGE =
            gun("GUN_EOTT_LEFT_DAMAGE", 100D);
    public static final ConfigEntry<Double> GUN_EOTT_RIGHT_DAMAGE =
            gun("GUN_EOTT_RIGHT_DAMAGE", 100D);

    public static final ConfigEntry<Double> GUN_FLARE_DAMAGE = gun("GUN_FLARE_DAMAGE", 15D);
    public static final ConfigEntry<Double> GUN_CONGO_LAKE_DAMAGE =
            gun("GUN_CONGO_LAKE_DAMAGE", 20D);
    public static final ConfigEntry<Double> GUN_MK108_DAMAGE = gun("GUN_MK108_DAMAGE", 25D);

    public static final ConfigEntry<Double> GUN_HENRY_DAMAGE = gun("GUN_HENRY_DAMAGE", 10D);
    public static final ConfigEntry<Double> GUN_LINCOLN_DAMAGE = gun("GUN_LINCOLN_DAMAGE", 20D);
    public static final ConfigEntry<Double> GUN_COUNTER_DAMAGE = gun("GUN_COUNTER_DAMAGE", 50D);
    public static final ConfigEntry<Double> GUN_HEAVY_REVOLVER_DAMAGE =
            gun("GUN_HEAVY_REVOLVER_DAMAGE", 15D);
    public static final ConfigEntry<Double> GUN_LILMAC_DAMAGE = gun("GUN_LILMAC_DAMAGE", 30D);
    public static final ConfigEntry<Double> GUN_PROTEGE_DAMAGE = gun("GUN_PROTEGE_DAMAGE", 30D);
    public static final ConfigEntry<Double> GUN_HANGMAN_DAMAGE = gun("GUN_HANGMAN_DAMAGE", 25D);
    public static final ConfigEntry<Double> GUN_HANGMAN_SMACK_DAMAGE =
            gun("GUN_HANGMAN_SMACK_DAMAGE", 10D);

    public static final ConfigEntry<Double> GUN_ANTI_MATERIEL_DAMAGE =
            gun("GUN_ANTI_MATERIEL_DAMAGE", 30D);
    public static final ConfigEntry<Double> GUN_SUBTLETY_DAMAGE = gun("GUN_SUBTLETY_DAMAGE", 50D);
    public static final ConfigEntry<Double> GUN_PENANCE_DAMAGE = gun("GUN_PENANCE_DAMAGE", 45D);
    public static final ConfigEntry<Double> GUN_M2_DAMAGE = gun("GUN_M2_DAMAGE", 7.5D);

    // backport-fix: BF-149 upstream registers this key but the G3 keeps a hardcoded .dmg(5F); here it drives the G3
    public static final ConfigEntry<Double> GUN_ASSAULT_RIFLE_DAMAGE =
            gun("GUN_ASSAULT_RIFLE_DAMAGE", 5D);
    public static final ConfigEntry<Double> GUN_ZEBRA_DAMAGE = gun("GUN_ZEBRA_DAMAGE", 7.5D);
    public static final ConfigEntry<Double> GUN_STG77_DAMAGE = gun("GUN_STG77_DAMAGE", 10D);

    public static final ConfigEntry<Double> GUN_BOLTER_DAMAGE = gun("GUN_BOLTER_DAMAGE", 15D);

    public static final ConfigEntry<Double> GUN_CARBINE_DAMAGE = gun("GUN_CARBINE_DAMAGE", 15D);
    public static final ConfigEntry<Double> GUN_CARBINE_BAYONET_DAMAGE =
            gun("GUN_CARBINE_BAYONET_DAMAGE", 15D);
    public static final ConfigEntry<Double> GUN_MINIGUN_DAMAGE = gun("GUN_MINIGUN_DAMAGE", 6D);
    public static final ConfigEntry<Double> GUN_LACUNAE_DAMAGE = gun("GUN_LACUNAE_DAMAGE", 12D);
    public static final ConfigEntry<Double> GUN_MINIGUN_DUAL_LEFT_DAMAGE =
            gun("GUN_MINIGUN_DUAL_LEFT_DAMAGE", 6D);
    public static final ConfigEntry<Double> GUN_MINIGUN_DUAL_RIGHT_DAMAGE =
            gun("GUN_MINIGUN_DUAL_RIGHT_DAMAGE", 6D);
    public static final ConfigEntry<Double> GUN_MINIGUN_HELL_DAMAGE =
            gun("GUN_MINIGUN_HELL_DAMAGE", 25D);
    public static final ConfigEntry<Double> GUN_SOUTH_STAR_DAMAGE =
            gun("GUN_SOUTH_STAR_DAMAGE", 30D);
    public static final ConfigEntry<Double> GUN_SOUTH_STAR_BAYONET_DAMAGE =
            gun("GUN_SOUTH_STAR_BAYONET_DAMAGE", 15D);

    public static final ConfigEntry<Double> GUN_GREASEGUN_DAMAGE = gun("GUN_GREASEGUN_DAMAGE", 3D);
    public static final ConfigEntry<Double> GUN_LONG_PISTOL_DAMAGE =
            gun("GUN_LONG_PISTOL_DAMAGE", 25D);
    public static final ConfigEntry<Double> GUN_UZI_DAMAGE = gun("GUN_UZI_DAMAGE", 3D);
    public static final ConfigEntry<Double> GUN_UZI_AKIMBO_LEFT_DAMAGE =
            gun("GUN_UZI_AKIMBO_LEFT_DAMAGE", 3D);
    public static final ConfigEntry<Double> GUN_UZI_AKIMBO_RIGHT_DAMAGE =
            gun("GUN_UZI_AKIMBO_RIGHT_DAMAGE", 3D);

    public static final ConfigEntry<Double> GUN_TAU_CANNON_DAMAGE =
            gun("GUN_TAU_CANNON_DAMAGE", 25D);
    public static final ConfigEntry<Double> GUN_TAU_CANNON_CHARGE_DAMAGE =
            gun(
                    "GUN_TAU_CANNON_CHARGE_DAMAGE",
                    5D,
                    "Damage of the tau cannon's charged shot per charge unit (times the wear damage factor).");
    public static final ConfigEntry<Double> GUN_COILGUN_DAMAGE = gun("GUN_COILGUN_DAMAGE", 35D);
    public static final ConfigEntry<Double> GUN_NI4NI_DAMAGE = gun("GUN_NI4NI_DAMAGE", 35D);

    public static final ConfigEntry<Double> GUN_PEPPERBOX_DAMAGE = gun("GUN_PEPPERBOX_DAMAGE", 5D);

    public static final ConfigEntry<Double> GUN_FATMAN_DAMAGE = gun("GUN_FATMAN_DAMAGE", 100D);

    public static final ConfigEntry<Double> GUN_DRILL_DAMAGE = gun("GUN_DRILL_DAMAGE", 10D);

    public static final ConfigEntry<Double> GUN_TESLA_CANNON_DAMAGE =
            gun("GUN_TESLA_CANNON_DAMAGE", 35D);
    public static final ConfigEntry<Double> GUN_LASER_PISTOL_DAMAGE =
            gun("GUN_LASER_PISTOL_DAMAGE", 25D);
    public static final ConfigEntry<Double> GUN_PEW_PEW_DAMAGE = gun("GUN_PEW_PEW_DAMAGE", 30D);
    public static final ConfigEntry<Double> GUN_MORNING_GLORY_DAMAGE =
            gun("GUN_MORNING_GLORY_DAMAGE", 30D);
    public static final ConfigEntry<Double> GUN_LASER_RIFLE_DAMAGE =
            gun("GUN_LASER_RIFLE_DAMAGE", 50D);

    public static final ConfigEntry<Double> GUN_FLAMER_DAMAGE = gun("GUN_FLAMER_DAMAGE", 1D);
    public static final ConfigEntry<Double> GUN_TOPAZ_DAMAGE = gun("GUN_TOPAZ_DAMAGE", 1.5D);
    public static final ConfigEntry<Double> GUN_DAYBREAKER_DAMAGE =
            gun("GUN_DAYBREAKER_DAMAGE", 25D);

    // backport-fix: BF-149 upstream declares this key but leaves it out of its config map; here it is editable
    public static final ConfigEntry<Double> GUN_FOLLY_DAMAGE = gun("GUN_FOLLY_DAMAGE", 1000D);

    public static final ConfigEntry<Double> MELEE_RPA_SWINGS_DAMAGE =
            powerArmor("MELEE_RPA_SWINGS_DAMAGE", 15D);
    public static final ConfigEntry<Double> MELEE_RPA_SLAP_DAMAGE =
            powerArmor("MELEE_RPA_SLAP_DAMAGE", 35D);
    public static final ConfigEntry<Double> MELEE_RPA_LARGE_MULT =
            powerArmor(
                    "MELEE_RPA_LARGE_MULT",
                    2.5D,
                    "Damage multiplier against targets with 100 or more max health.");
    public static final ConfigEntry<Double> MELEE_NCRPA_SWINGS_DAMAGE =
            powerArmor("MELEE_NCRPA_SWINGS_DAMAGE", 15D);
    public static final ConfigEntry<Double> MELEE_NCRPA_SWEEP_DAMAGE =
            powerArmor("MELEE_NCRPA_SWEEP_DAMAGE", 35D);
    public static final ConfigEntry<Double> MELEE_NCRPA_LARGE_MULT =
            powerArmor(
                    "MELEE_NCRPA_LARGE_MULT",
                    2.5D,
                    "Damage multiplier against targets with 100 or more max health.");
    public static final ConfigEntry<Double> RANGED_NCRPA_DAMAGE =
            powerArmor("RANGED_NCRPA_DAMAGE", 25D);

    public static final ConfigEntry<Double> GUN_PANZERSCHRECK_DAMAGE =
            gun("GUN_PANZERSCHRECK_DAMAGE", 25D);
    public static final ConfigEntry<Double> GUN_STINGER_DAMAGE = gun("GUN_STINGER_DAMAGE", 35D);
    public static final ConfigEntry<Double> GUN_QUADRO_DAMAGE = gun("GUN_QUADRO_DAMAGE", 40D);
    public static final ConfigEntry<Double> GUN_FLIEGERFAUST_DAMAGE =
            gun("GUN_FLIEGERFAUST_DAMAGE", 15D);
    public static final ConfigEntry<Double> GUN_MISSILE_LAUNCHER_DAMAGE =
            gun("GUN_MISSILE_LAUNCHER_DAMAGE", 50D);
    public static final ConfigEntry<Double> GUN_LASER_DAMAGE = gun("GUN_LASER_DAMAGE", 75D);

    public static final ConfigEntry<Double> GUN_EXTINGUISHER_DAMAGE =
            gun("GUN_EXTINGUISHER_DAMAGE", 0D);
    public static final ConfigEntry<Double> GUN_CHARGE_THROWER_DAMAGE =
            gun("GUN_CHARGE_THROWER_DAMAGE", 10D);

    public static final ConfigEntry<Double> TURRET_CHEKHOV_DAMAGE =
            turret("TURRET_CHEKHOV_DAMAGE", 10D);
    public static final ConfigEntry<Double> TURRET_FRIENDLY_DAMAGE =
            turret("TURRET_FRIENDLY_DAMAGE", 5D);
    public static final ConfigEntry<Double> TURRET_FRITZ_DAMAGE =
            turret(
                    "TURRET_FRITZ_DAMAGE",
                    1D,
                    "Multiplier on the flamethrower damage, which depends on the fuel's heat energy (max 20).");
    public static final ConfigEntry<Double> TURRET_HOWARD_DAMAGE =
            turret("TURRET_HOWARD_DAMAGE", 2D, "Damage per hit, plus a random 0-1.");
    public static final ConfigEntry<Double> TURRET_METHUSALEM_DAMAGE =
            turret("TURRET_METHUSALEM_DAMAGE", 2D, "Damage per hit, plus a random 0-1.");
    public static final ConfigEntry<Double> TURRET_JEREMY_DAMAGE =
            turret("TURRET_JEREMY_DAMAGE", 50D);
    public static final ConfigEntry<Double> TURRET_MAXWELL_DAMAGE =
            turret(
                    "TURRET_MAXWELL_DAMAGE",
                    0.25D,
                    "Multiplier on the microwave damage of (black upgrades * 10 + red upgrades + 1).");
    public static final ConfigEntry<Double> TURRET_RICHARD_DAMAGE =
            turret("TURRET_RICHARD_DAMAGE", 30D);
    public static final ConfigEntry<Double> TURRET_BROWN_DAMAGE = turret("TURRET_BROWN_DAMAGE", 5D);
    public static final ConfigEntry<Double> TURRET_EDWIN_DAMAGE = turret("TURRET_EDWIN_DAMAGE", 5D);
    public static final ConfigEntry<Double> TURRET_TAUON_DAMAGE =
            turret("TURRET_TAUON_DAMAGE", 30D, "Damage per shot, times a random 1-1.33.");

    public static final List<ConfigEntry<?>> ENTRIES =
            List.of(
                    GUN_DOUBLE_BARREL_DAMAGE,
                    GUN_SACRED_DRAGON_DAMAGE,
                    GUN_HERETIC_DAMAGE,
                    GUN_MARES_LEG_DAMAGE,
                    GUN_MARES_LEG_AKIMBO_LEFT_DAMAGE,
                    GUN_MARES_LEG_AKIMBO_RIGHT_DAMAGE,
                    GUN_BROKEN_DAMAGE,
                    GUN_LIBERATOR_DAMAGE,
                    GUN_SPAS_DAMAGE,
                    GUN_AUTOSHOTGUN_DAMAGE,
                    GUN_SHREDDER_DAMAGE,
                    GUN_SEXY_DAMAGE,
                    GUN_AM180_DAMAGE,
                    GUN_STARF_DAMAGE,
                    GUN_STARF_AKIMBO_LEFT_DAMAGE,
                    GUN_STARF_AKIMBO_RIGHT_DAMAGE,
                    GUN_LIGHT_REVOLVER_DAMAGE,
                    GUN_ATLAS_DAMAGE,
                    GUN_DANI_CELESTIAL_DAMAGE,
                    GUN_DANI_LUNAR_DAMAGE,
                    GUN_ABERRATOR_DAMAGE,
                    GUN_EOTT_LEFT_DAMAGE,
                    GUN_EOTT_RIGHT_DAMAGE,
                    GUN_FLARE_DAMAGE,
                    GUN_CONGO_LAKE_DAMAGE,
                    GUN_MK108_DAMAGE,
                    GUN_HENRY_DAMAGE,
                    GUN_LINCOLN_DAMAGE,
                    GUN_COUNTER_DAMAGE,
                    GUN_HEAVY_REVOLVER_DAMAGE,
                    GUN_LILMAC_DAMAGE,
                    GUN_PROTEGE_DAMAGE,
                    GUN_HANGMAN_DAMAGE,
                    GUN_HANGMAN_SMACK_DAMAGE,
                    GUN_ANTI_MATERIEL_DAMAGE,
                    GUN_SUBTLETY_DAMAGE,
                    GUN_PENANCE_DAMAGE,
                    GUN_M2_DAMAGE,
                    GUN_ASSAULT_RIFLE_DAMAGE,
                    GUN_ZEBRA_DAMAGE,
                    GUN_STG77_DAMAGE,
                    GUN_BOLTER_DAMAGE,
                    GUN_CARBINE_DAMAGE,
                    GUN_CARBINE_BAYONET_DAMAGE,
                    GUN_MINIGUN_DAMAGE,
                    GUN_LACUNAE_DAMAGE,
                    GUN_MINIGUN_DUAL_LEFT_DAMAGE,
                    GUN_MINIGUN_DUAL_RIGHT_DAMAGE,
                    GUN_MINIGUN_HELL_DAMAGE,
                    GUN_SOUTH_STAR_DAMAGE,
                    GUN_SOUTH_STAR_BAYONET_DAMAGE,
                    GUN_GREASEGUN_DAMAGE,
                    GUN_LONG_PISTOL_DAMAGE,
                    GUN_UZI_DAMAGE,
                    GUN_UZI_AKIMBO_LEFT_DAMAGE,
                    GUN_UZI_AKIMBO_RIGHT_DAMAGE,
                    GUN_TAU_CANNON_DAMAGE,
                    GUN_TAU_CANNON_CHARGE_DAMAGE,
                    GUN_COILGUN_DAMAGE,
                    GUN_NI4NI_DAMAGE,
                    GUN_PEPPERBOX_DAMAGE,
                    GUN_FATMAN_DAMAGE,
                    GUN_DRILL_DAMAGE,
                    GUN_TESLA_CANNON_DAMAGE,
                    GUN_LASER_PISTOL_DAMAGE,
                    GUN_PEW_PEW_DAMAGE,
                    GUN_MORNING_GLORY_DAMAGE,
                    GUN_LASER_RIFLE_DAMAGE,
                    GUN_FLAMER_DAMAGE,
                    GUN_TOPAZ_DAMAGE,
                    GUN_DAYBREAKER_DAMAGE,
                    GUN_FOLLY_DAMAGE,
                    MELEE_RPA_SWINGS_DAMAGE,
                    MELEE_RPA_SLAP_DAMAGE,
                    MELEE_RPA_LARGE_MULT,
                    MELEE_NCRPA_SWINGS_DAMAGE,
                    MELEE_NCRPA_SWEEP_DAMAGE,
                    MELEE_NCRPA_LARGE_MULT,
                    RANGED_NCRPA_DAMAGE,
                    GUN_PANZERSCHRECK_DAMAGE,
                    GUN_STINGER_DAMAGE,
                    GUN_QUADRO_DAMAGE,
                    GUN_FLIEGERFAUST_DAMAGE,
                    GUN_MISSILE_LAUNCHER_DAMAGE,
                    GUN_LASER_DAMAGE,
                    GUN_EXTINGUISHER_DAMAGE,
                    GUN_CHARGE_THROWER_DAMAGE,
                    TURRET_CHEKHOV_DAMAGE,
                    TURRET_FRIENDLY_DAMAGE,
                    TURRET_FRITZ_DAMAGE,
                    TURRET_HOWARD_DAMAGE,
                    TURRET_METHUSALEM_DAMAGE,
                    TURRET_JEREMY_DAMAGE,
                    TURRET_MAXWELL_DAMAGE,
                    TURRET_RICHARD_DAMAGE,
                    TURRET_BROWN_DAMAGE,
                    TURRET_EDWIN_DAMAGE,
                    TURRET_TAUON_DAMAGE);

    public static float get(ConfigEntry<Double> entry) {
        return NeoForgeHbmConfig.STORE.get(entry).floatValue();
    }

    private static ConfigEntry<Double> gun(String key, double def) {
        return gun(key, def, "");
    }

    private static ConfigEntry<Double> gun(String key, double def, String comment) {
        return entry("guns", key, def, comment);
    }

    private static ConfigEntry<Double> turret(String key, double def) {
        return turret(key, def, "");
    }

    private static ConfigEntry<Double> turret(String key, double def, String comment) {
        return entry("turrets", key, def, comment);
    }

    private static ConfigEntry<Double> powerArmor(String key, double def) {
        return powerArmor(key, def, "");
    }

    private static ConfigEntry<Double> powerArmor(String key, double def, String comment) {
        return entry("power_armor", key, def, comment);
    }

    private static ConfigEntry<Double> entry(
            String section, String key, double def, String comment) {
        return ConfigEntry.real(
                Domain.GUNS, section, key.toLowerCase(Locale.ROOT), def, 0D, 1_000_000D, comment);
    }
}
