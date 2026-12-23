package com.temog.notminelegacy.ohnomoremeteors;

import net.minecraftforge.common.ForgeConfigSpec;

/**
 * COMMON config for Oh No, More Meteors! (file: ohnomoremeteors-common.toml).
 *
 * Every key for every work package is declared here up front, so no package has to edit this file.
 * Read a value with {@code Config.SOME_KEY.get()} at the point of use (never cache it in a static
 * field: the value is only valid after the config has loaded, and can change on reload).
 *
 * Sections and owners (who reads the key):
 *  - variants     : WP-METEOR (the join-time roll)
 *  - temperature  : temperature.ThermalReader (bands) + WP-METEOR (biome-weighted roll), pass 2
 *  - crater       : WP-METEOR (crater fill + after-crater)
 *  - trail        : WP-METEOR (fall particle trail)
 *  - cindrite     : WP-BLOCKS (cindrite block behaviour)
 *  - rimerite     : WP-BLOCKS (rimerite block behaviour; the snow/freeze keys also used by WP-METEOR after-crater)
 *  - meteoricRock : WP-BUGS (Oh My, Meteors! meteoric rock water quench mixin), pass 2
 *  - ommFixes     : WP-BUGS (patches for Oh My, Meteors! 1.5.0 - 1.6.2 bugs), pass 2
 *  - komitKitty   : meteor.kitty (the Komit Kitty shower)
 *  - imprint      : imprint.* (meteoric imprint on materials, its glint and tooltip, recipe carry-through), 2026-11-28
 *  - magnetism    : gear.MagnetismEnchantment + magnet.* (Meteoric gear Pull/Push and the Magnetism enchantment)
 *  - veyriteGear  : gear.VeyriteGear + veyrite.* (tools / weapons / armour abilities of the Veyrite gear)
 *
 * Temperatures are in TU, the Not Mine Legacy thermal unit: a biome-like index where plains are about 0.8,
 * deserts about 2.0 and snowy biomes about 0.0 or below. Block heat sources (lava, fire, magma) are signed
 * TU deltas added on top (lava +3.0, fire +2.5, magma +1.5, ice -0.8, blue ice -1.6).
 */
public final class Config {

    public static final ForgeConfigSpec SPEC;

    // ---- variants ----
    public static final ForgeConfigSpec.BooleanValue CINDRITE_ENABLED;
    public static final ForgeConfigSpec.BooleanValue RIMERITE_ENABLED;
    public static final ForgeConfigSpec.DoubleValue CINDRITE_CHANCE;
    public static final ForgeConfigSpec.DoubleValue RIMERITE_CHANCE;
    public static final ForgeConfigSpec.BooleanValue VEYRITE_ENABLED;
    public static final ForgeConfigSpec.DoubleValue VEYRITE_CHANCE;

    // ---- gear abilities ----
    public static final ForgeConfigSpec.BooleanValue RIMERITE_ABILITIES;
    public static final ForgeConfigSpec.BooleanValue RADIATION_GEAR_RESISTANCE;
    public static final ForgeConfigSpec.DoubleValue RIMERITE_SNOWBALL_CHANCE;
    public static final ForgeConfigSpec.BooleanValue CINDRITE_ABILITIES;
    public static final ForgeConfigSpec.DoubleValue CINDRITE_ORE_SMELT_CHANCE;
    public static final ForgeConfigSpec.DoubleValue CINDRITE_SMELT_CHANCE;
    public static final ForgeConfigSpec.DoubleValue CINDRITE_FIRE_CHARGE_CHANCE;
    public static final ForgeConfigSpec.BooleanValue CINDRITE_FURNACE_REPAIR;
    public static final ForgeConfigSpec.BooleanValue CINDRITE_HEAT_FUELS;
    public static final ForgeConfigSpec.BooleanValue RIMERITE_FROSTERY_REPAIR;

    // ---- veyrite block ----
    public static final ForgeConfigSpec.DoubleValue VEYRITE_DISCHARGE_CHANCE;
    public static final ForgeConfigSpec.BooleanValue VEYRITE_POISON_ENABLED;
    public static final ForgeConfigSpec.IntValue VEYRITE_POISON_DELAY_TICKS;
    public static final ForgeConfigSpec.IntValue VEYRITE_POISON_MAX_TICKS;
    public static final ForgeConfigSpec.IntValue MIN_METEOR_SIZE;

    // ---- variants.cindrite (per-variant meteor tuning) ----
    public static final ForgeConfigSpec.DoubleValue CINDRITE_V_TRAVEL_SPEED_MULT;
    public static final ForgeConfigSpec.DoubleValue CINDRITE_V_SIZE_MULT;
    public static final ForgeConfigSpec.DoubleValue CINDRITE_V_BLAST_POWER_MULT;
    public static final ForgeConfigSpec.DoubleValue CINDRITE_V_CRATER_HALF_WIDTH_MULT;
    public static final ForgeConfigSpec.DoubleValue CINDRITE_V_ENTITY_DAMAGE_MULT;
    public static final ForgeConfigSpec.BooleanValue CINDRITE_V_TRAIL_ENABLED;
    public static final ForgeConfigSpec.DoubleValue CINDRITE_V_TRAIL_DENSITY;
    public static final ForgeConfigSpec.BooleanValue CINDRITE_V_IMPACT_BURST_ENABLED;
    public static final ForgeConfigSpec.DoubleValue CINDRITE_V_IMPACT_BURST_DENSITY;
    public static final ForgeConfigSpec.IntValue CINDRITE_V_BLAST_FIRE_SECONDS;

    // ---- variants.rimerite (per-variant meteor tuning) ----
    public static final ForgeConfigSpec.DoubleValue RIMERITE_V_TRAVEL_SPEED_MULT;
    public static final ForgeConfigSpec.DoubleValue RIMERITE_V_SIZE_MULT;
    public static final ForgeConfigSpec.DoubleValue RIMERITE_V_BLAST_POWER_MULT;
    public static final ForgeConfigSpec.DoubleValue RIMERITE_V_CRATER_HALF_WIDTH_MULT;
    public static final ForgeConfigSpec.DoubleValue RIMERITE_V_ENTITY_DAMAGE_MULT;
    public static final ForgeConfigSpec.BooleanValue RIMERITE_V_TRAIL_ENABLED;
    public static final ForgeConfigSpec.DoubleValue RIMERITE_V_TRAIL_DENSITY;
    public static final ForgeConfigSpec.BooleanValue RIMERITE_V_IMPACT_BURST_ENABLED;
    public static final ForgeConfigSpec.DoubleValue RIMERITE_V_IMPACT_BURST_DENSITY;
    public static final ForgeConfigSpec.IntValue RIMERITE_V_BLAST_FREEZE_TICKS;
    public static final ForgeConfigSpec.DoubleValue RIMERITE_V_IMPACT_SNOW_MULT;

    // ---- variants.veyrite (per-variant meteor tuning) ----
    public static final ForgeConfigSpec.DoubleValue VEYRITE_V_TRAVEL_SPEED_MULT;
    public static final ForgeConfigSpec.DoubleValue VEYRITE_V_SIZE_MULT;
    public static final ForgeConfigSpec.DoubleValue VEYRITE_V_BLAST_POWER_MULT;
    public static final ForgeConfigSpec.DoubleValue VEYRITE_V_CRATER_HALF_WIDTH_MULT;
    public static final ForgeConfigSpec.DoubleValue VEYRITE_V_ENTITY_DAMAGE_MULT;
    public static final ForgeConfigSpec.BooleanValue VEYRITE_V_TRAIL_ENABLED;
    public static final ForgeConfigSpec.DoubleValue VEYRITE_V_TRAIL_DENSITY;
    public static final ForgeConfigSpec.BooleanValue VEYRITE_V_IMPACT_BURST_ENABLED;
    public static final ForgeConfigSpec.DoubleValue VEYRITE_V_IMPACT_BURST_DENSITY;

    // ---- temperature (pass 2) ----
    public static final ForgeConfigSpec.DoubleValue COLD_BELOW;
    public static final ForgeConfigSpec.DoubleValue WARM_ABOVE;
    public static final ForgeConfigSpec.DoubleValue HOT_ABOVE;
    public static final ForgeConfigSpec.DoubleValue RAIN_DELTA;
    public static final ForgeConfigSpec.DoubleValue SNOW_DELTA;
    public static final ForgeConfigSpec.BooleanValue BIOME_WEIGHTED_VARIANTS;
    public static final ForgeConfigSpec.DoubleValue HOT_CINDRITE_WEIGHT;
    public static final ForgeConfigSpec.DoubleValue HOT_RIMERITE_WEIGHT;
    public static final ForgeConfigSpec.DoubleValue COLD_RIMERITE_WEIGHT;
    public static final ForgeConfigSpec.DoubleValue COLD_CINDRITE_WEIGHT;

    // ---- crater ----
    public static final ForgeConfigSpec.DoubleValue CRATER_SPREAD_PER_SIZE;
    public static final ForgeConfigSpec.IntValue CRATER_MAX_HALF_WIDTH;
    public static final ForgeConfigSpec.DoubleValue CRATER_FILL_CHANCE;
    public static final ForgeConfigSpec.IntValue CRATER_RARE_BLOCK_ONE_IN;
    public static final ForgeConfigSpec.IntValue CRATER_MAX_BLOCK_WRITES;
    public static final ForgeConfigSpec.DoubleValue RIMERITE_IMPACT_SNOW_CHANCE;
    public static final ForgeConfigSpec.DoubleValue RIMERITE_IMPACT_MELT_HOT;

    // ---- trail ----
    public static final ForgeConfigSpec.BooleanValue TRAIL_ENABLED;
    public static final ForgeConfigSpec.IntValue TRAIL_RANGE;

    // ---- impact formula + meteor randomness (2026-11-19) ----
    /** How a fire/ice/space meteor leaves its material: CORE = a compact meteorite lump (OMM style), LINED = the old Falling Meteors lined crater. */
    public enum CraterStyle { CORE, LINED }
    public static final ForgeConfigSpec.BooleanValue RANDOMIZE_METEORS;
    public static final ForgeConfigSpec.DoubleValue RANDOM_SIZE_SPREAD;
    public static final ForgeConfigSpec.DoubleValue RANDOM_SPEED_MIN;
    public static final ForgeConfigSpec.DoubleValue RANDOM_SPEED_MAX;
    public static final ForgeConfigSpec.IntValue COMMAND_RANDOM_SIZE_MIN;
    public static final ForgeConfigSpec.IntValue COMMAND_RANDOM_SIZE_MAX;
    public static final ForgeConfigSpec.EnumValue<CraterStyle> CRATER_STYLE;
    public static final ForgeConfigSpec.DoubleValue RESOURCES_PER_ENERGY;
    public static final ForgeConfigSpec.IntValue MAX_RESOURCES_PER_IMPACT;
    public static final ForgeConfigSpec.DoubleValue LUMP_BLOCKS_PER_ENERGY;
    public static final ForgeConfigSpec.IntValue MAX_LUMP_BLOCKS;
    public static final ForgeConfigSpec.DoubleValue HEARING_RANGE_PER_ENERGY;
    public static final ForgeConfigSpec.DoubleValue LOUDNESS_BASE;
    public static final ForgeConfigSpec.DoubleValue LOUDNESS_PER_ENERGY;
    public static final ForgeConfigSpec.DoubleValue LOUDNESS_CAP;
    public static final ForgeConfigSpec.BooleanValue LOG_IMPACTS;
    public static final ForgeConfigSpec.DoubleValue CINDRITE_LAVA_POCKET_CHANCE;
    public static final ForgeConfigSpec.IntValue CINDRITE_LAVA_POCKET_MAX;
    public static final ForgeConfigSpec.BooleanValue PLAIN_METEORS_NO_ICE_OR_LAVA;
    public static final ForgeConfigSpec.ConfigValue<java.util.List<? extends String>> PLAIN_METEOR_STRIPPED_BLOCKS;

    // ---- contact hazards (2026-11-19) ----
    public static final ForgeConfigSpec.BooleanValue CINDRITE_HOT_CONTACT_IGNITES;
    public static final ForgeConfigSpec.IntValue CINDRITE_HOT_CONTACT_TICKS;
    public static final ForgeConfigSpec.IntValue CINDRITE_HOT_CONTACT_FIRE_SECONDS;
    public static final ForgeConfigSpec.BooleanValue RIMERITE_COLD_CONTACT_FREEZES;
    public static final ForgeConfigSpec.IntValue RIMERITE_COLD_CONTACT_TICKS;

    // ---- distant impact broadcast ----
    public static final ForgeConfigSpec.BooleanValue DISTANT_IMPACT_ENABLED;
    public static final ForgeConfigSpec.IntValue DISTANT_IMPACT_MIN_DISTANCE;
    public static final ForgeConfigSpec.IntValue DISTANT_IMPACT_VERY_FAR_DISTANCE;
    public static final ForgeConfigSpec.IntValue DISTANT_IMPACT_MAX_DISTANCE;
    public static final ForgeConfigSpec.IntValue DISTANT_IMPACT_COOLDOWN_TICKS;
    public static final ForgeConfigSpec.DoubleValue DISTANT_IMPACT_VOLUME;

    // ---- cindrite block ----
    public static final ForgeConfigSpec.DoubleValue CINDRITE_COOL_STEP_CHANCE;
    public static final ForgeConfigSpec.DoubleValue CINDRITE_COOL_TO_BLACKSTONE_CHANCE;
    public static final ForgeConfigSpec.BooleanValue CINDRITE_QUENCHES_IN_WATER;
    public static final ForgeConfigSpec.BooleanValue CINDRITE_DAMAGES_ENTITIES;
    public static final ForgeConfigSpec.DoubleValue CINDRITE_COOL_MULT_COLD;
    public static final ForgeConfigSpec.DoubleValue CINDRITE_COOL_MULT_NEUTRAL;
    public static final ForgeConfigSpec.DoubleValue CINDRITE_COOL_MULT_WARM;
    public static final ForgeConfigSpec.DoubleValue CINDRITE_COOL_MULT_HOT;
    public static final ForgeConfigSpec.DoubleValue CINDRITE_REHEAT_ABOVE;
    public static final ForgeConfigSpec.DoubleValue CINDRITE_REHEAT_CHANCE;
    public static final ForgeConfigSpec.IntValue CINDRITE_NETHER_MIN_HEAT;
    public static final ForgeConfigSpec.BooleanValue CINDRITE_COLD_QUENCH;

    // ---- rimerite block ----
    public static final ForgeConfigSpec.DoubleValue RIMERITE_FREEZE_WATER_CHANCE;
    public static final ForgeConfigSpec.DoubleValue RIMERITE_SNOW_CHANCE;
    public static final ForgeConfigSpec.BooleanValue RIMERITE_MELTING;
    public static final ForgeConfigSpec.DoubleValue RIMERITE_MELT_CHANCE_WARM;
    public static final ForgeConfigSpec.DoubleValue RIMERITE_MELT_CHANCE_HOT;
    public static final ForgeConfigSpec.DoubleValue RIMERITE_HEAT_MELT_ABOVE;
    public static final ForgeConfigSpec.DoubleValue RIMERITE_MELT_CHANCE_HEAT;
    public static final ForgeConfigSpec.DoubleValue RIMERITE_SNOW_BELOW;
    public static final ForgeConfigSpec.DoubleValue RIMERITE_COLD_EFFECT_MULT;
    public static final ForgeConfigSpec.DoubleValue RIMERITE_FROST_DECAY_CHANCE;
    public static final ForgeConfigSpec.DoubleValue RIMERITE_FROST_DECAY_MULT_COLD;
    public static final ForgeConfigSpec.DoubleValue RIMERITE_FROST_DECAY_MULT_NEUTRAL;
    public static final ForgeConfigSpec.DoubleValue RIMERITE_FROST_DECAY_MULT_WARM;
    public static final ForgeConfigSpec.DoubleValue RIMERITE_FROST_DECAY_MULT_HOT;
    public static final ForgeConfigSpec.DoubleValue RIMERITE_FROST_REFREEZE_CHANCE;
    public static final ForgeConfigSpec.DoubleValue RIMERITE_THAW_TO_RIME_WORN_CHANCE;

    // ---- OMM meteoric rock (pass 2) ----
    public static final ForgeConfigSpec.BooleanValue METEORIC_ROCK_WATER_QUENCH;
    public static final ForgeConfigSpec.BooleanValue METEORIC_ROCK_SOUNDS;
    /** What flint and steel / a fire charge do to unpreserved meteoric rock (2026-11-28, imprint S2). */
    public enum ReheatMode { DISABLED, COST, VANILLA }
    public static final ForgeConfigSpec.EnumValue<ReheatMode> METEORIC_ROCK_REHEAT;
    public static final ForgeConfigSpec.IntValue METEORIC_ROCK_REHEAT_DURABILITY_COST;
    public static final ForgeConfigSpec.BooleanValue METEORIC_ROCK_PLACED_COLD;

    // ---- imprint / magnetism / Veyrite gear (2026-11-28) ----
    public static final ForgeConfigSpec.BooleanValue IMPRINT_ENABLED;
    public static final ForgeConfigSpec.BooleanValue IMPRINT_GLINT;
    public static final ForgeConfigSpec.IntValue IMPRINT_TICKS;
    public static final ForgeConfigSpec.BooleanValue IMPRINT_BOOKS;
    public static final ForgeConfigSpec.IntValue IMPRINT_BOOK_LEVEL;
    public static final ForgeConfigSpec.IntValue IMPRINT_MAX_TRACKED_PER_LEVEL;
    public static final ForgeConfigSpec.BooleanValue IMPRINT_CARRY_CRAFTING;
    public static final ForgeConfigSpec.BooleanValue IMPRINT_CARRY_FURNACE;
    public static final ForgeConfigSpec.BooleanValue IMPRINT_CARRY_SMITHING;
    public static final ForgeConfigSpec.BooleanValue IMPRINT_GRINDSTONE_XP;
    public static final ForgeConfigSpec.BooleanValue IMPRINT_ANVIL_PROMOTION;
    public static final ForgeConfigSpec.BooleanValue MAGNETISM_ENABLED;
    public static final ForgeConfigSpec.DoubleValue MAGNET_TOOL_RANGE;
    public static final ForgeConfigSpec.DoubleValue MAGNET_ARMOUR_RANGE_PER_PIECE;
    public static final ForgeConfigSpec.DoubleValue MAGNET_MAX_RANGE;
    public static final ForgeConfigSpec.DoubleValue MAGNET_ARMOUR_MAX_RANGE;
    public static final ForgeConfigSpec.DoubleValue MAGNET_ENCHANT_STRENGTH;
    public static final ForgeConfigSpec.DoubleValue MAGNET_ENCHANT_BASE_RANGE;
    public static final ForgeConfigSpec.IntValue MAGNET_MAX_ITEMS_PER_TICK;
    public static final ForgeConfigSpec.DoubleValue MAGNET_ARMOUR_FIELD_CAP;
    public static final ForgeConfigSpec.BooleanValue MAGNET_AFFECTS_MOBS;
    public static final ForgeConfigSpec.BooleanValue MAGNET_AFFECTS_PLAYERS;
    public static final ForgeConfigSpec.BooleanValue MAGNET_LIGHTNING_IN_STORM;
    public static final ForgeConfigSpec.IntValue MAGNET_LIGHTNING_ONE_IN;
    public static final ForgeConfigSpec.BooleanValue MAGNET_PULSE_PARTICLES;
    public static final ForgeConfigSpec.BooleanValue MAGNET_BLOCK_ENABLED;
    public static final ForgeConfigSpec.DoubleValue MAGNET_BLOCK_RANGE;
    public static final ForgeConfigSpec.DoubleValue MAGNET_BLOCK_STRENGTH;
    public static final ForgeConfigSpec.BooleanValue MAGNET_BLOCK_AFFECTS_MOBS;
    public static final ForgeConfigSpec.BooleanValue MAGNET_BLOCK_AFFECTS_PLAYERS;
    public static final ForgeConfigSpec.IntValue MAGNET_BLOCK_PLAYER_RANGE;
    public static final ForgeConfigSpec.IntValue MAGNET_BLOCK_SERVER_BUDGET;
    public static final ForgeConfigSpec.IntValue MAGNET_BLOCK_MOB_HOLD_TICKS;
    public static final ForgeConfigSpec.BooleanValue MAGNET_BLOCK_METEOR_ENABLED;
    public static final ForgeConfigSpec.IntValue MAGNET_BLOCK_METEOR_CHARGE_TICKS;
    public static final ForgeConfigSpec.IntValue MAGNET_BLOCK_PULL_METEOR_RANGE;
    public static final ForgeConfigSpec.DoubleValue MAGNET_BLOCK_PULL_METEOR_RATE;
    public static final ForgeConfigSpec.IntValue MAGNET_BLOCK_PULL_METEOR_ACCURACY;
    public static final ForgeConfigSpec.IntValue MAGNET_BLOCK_PULL_METEOR_MIN_GAP;
    public static final ForgeConfigSpec.IntValue MAGNET_BLOCK_PUSH_METEOR_RADIUS;
    public static final ForgeConfigSpec.BooleanValue VEYRITE_TOOL_ABILITIES;
    public static final ForgeConfigSpec.IntValue DECAY_MAX_BLOCKS;
    public static final ForgeConfigSpec.IntValue DECAY_BASE_TICKS;
    public static final ForgeConfigSpec.IntValue DECAY_SIZE_SLOWDOWN;
    public static final ForgeConfigSpec.IntValue DECAY_CONCURRENT;
    public static final ForgeConfigSpec.IntValue DECAY_CLOUD_DELAY_TICKS;
    public static final ForgeConfigSpec.IntValue DECAY_MAX_CLOUDS_PER_ZONE;
    public static final ForgeConfigSpec.IntValue DECAY_MAX_OWNER_DISTANCE;
    public static final ForgeConfigSpec.IntValue DECAY_MAX_ZONES_PER_LEVEL;
    public static final ForgeConfigSpec.IntValue DECAY_MAX_ZONES_PER_PLAYER;
    public static final ForgeConfigSpec.IntValue DECAY_CORNER_TIMEOUT_TICKS;
    public static final ForgeConfigSpec.IntValue DECAY_PAUSED_TIMEOUT_TICKS;
    public static final ForgeConfigSpec.IntValue RESONANCE_MAX_STREAK;
    public static final ForgeConfigSpec.DoubleValue RESONANCE_PER_STEP;
    public static final ForgeConfigSpec.IntValue RESONANCE_IDLE_TICKS;
    public static final ForgeConfigSpec.IntValue DECAY_PARTICLES_PER_SECOND;
    public static final ForgeConfigSpec.BooleanValue VEYRITE_WEAPON_ABILITIES;
    public static final ForgeConfigSpec.IntValue RADIATION_MAX_STACKS;
    public static final ForgeConfigSpec.IntValue RADIATION_DECAY_TICKS;
    public static final ForgeConfigSpec.DoubleValue MUTAGEN_BASE_CHANCE;
    public static final ForgeConfigSpec.DoubleValue MUTAGEN_PER_STACK;
    public static final ForgeConfigSpec.BooleanValue IRRADIATED_DEATH_CLOUD;
    public static final ForgeConfigSpec.DoubleValue IRRADIATED_DEATH_SPACING;
    public static final ForgeConfigSpec.IntValue IRRADIATED_DEATH_COOLDOWN_TICKS;
    public static final ForgeConfigSpec.BooleanValue VEYRITE_ARMOUR_ABILITIES;
    public static final ForgeConfigSpec.IntValue RADIATION_SHELL_THRESHOLD_FEW;
    public static final ForgeConfigSpec.IntValue RADIATION_SHELL_THRESHOLD_MANY;
    public static final ForgeConfigSpec.DoubleValue RADIATION_SHELL_CHANCE_PER_WEIGHT;
    public static final ForgeConfigSpec.DoubleValue RADIATION_SHELL_FULL_SET_MULTIPLIER;
    public static final ForgeConfigSpec.DoubleValue RADIATION_SHELL_PIECE_WEIGHT;
    public static final ForgeConfigSpec.DoubleValue RADIATION_SHELL_CHEST_WEIGHT;
    public static final ForgeConfigSpec.DoubleValue RADIATION_SHELL_EXTRA_PIECE_BONUS;
    public static final ForgeConfigSpec.IntValue RADIATION_SHELL_CHARGE_TICKS;
    public static final ForgeConfigSpec.BooleanValue VEYRITE_FULL_SET_POISON_IMMUNITY;

    // ---- OMM bug fixes (pass 2) ----
    public static final ForgeConfigSpec.BooleanValue FIX_BASIC_LASER_RADIUS;
    public static final ForgeConfigSpec.BooleanValue FIX_SPECIAL_ONLY_HANG;
    public static final ForgeConfigSpec.BooleanValue FIX_ENTITY_HIT_CLAIM_CHECK;
    public static final ForgeConfigSpec.BooleanValue FIX_STALE_STRUCTURE_LIST;
    public static final ForgeConfigSpec.BooleanValue FIX_THIN_TERRAIN;
    public static final ForgeConfigSpec.BooleanValue FIX_STRUCTURE_DEPTH;
    public static final ForgeConfigSpec.BooleanValue FIX_EXPOSE_CLUSTER;
    public static final ForgeConfigSpec.BooleanValue EXPOSE_LOG;
    public static final ForgeConfigSpec.IntValue STRUCTURE_MAX_DEPTH;

    // ---- fluid landings (2026-11-21) ----
    public static final ForgeConfigSpec.BooleanValue FL_ENABLED;
    public static final ForgeConfigSpec.DoubleValue FL_WATER_SLOW;
    public static final ForgeConfigSpec.DoubleValue FL_LAVA_SLOW;
    public static final ForgeConfigSpec.DoubleValue FL_ICE_SLOW;
    public static final ForgeConfigSpec.DoubleValue FL_THRESHOLD;
    public static final ForgeConfigSpec.DoubleValue FL_ICE_SHATTER_SCALE;
    public static final ForgeConfigSpec.IntValue FL_ICE_MAX_THICKNESS;
    public static final ForgeConfigSpec.IntValue FL_MAX_SCAN;
    public static final ForgeConfigSpec.DoubleValue FL_WET_FLUID_RESISTANCE;
    public static final ForgeConfigSpec.BooleanValue FL_FILL_EXPOSED_FLUID;

    // ---- Komit Kitty shower (2026-11-20) ----
    public static final ForgeConfigSpec.BooleanValue KITTY_ENABLED;
    public static final ForgeConfigSpec.DoubleValue KITTY_NATURAL_CHANCE;
    public static final ForgeConfigSpec.IntValue KITTY_COOLDOWN_TICKS;
    public static final ForgeConfigSpec.IntValue KITTY_WARNING_TICKS;
    public static final ForgeConfigSpec.IntValue KITTY_EARLY_WARNING_TICKS;
    public static final ForgeConfigSpec.BooleanValue KITTY_BROADCAST_SOUNDS;
    public static final ForgeConfigSpec.DoubleValue KITTY_BROADCAST_VOLUME;
    public static final ForgeConfigSpec.DoubleValue KITTY_EARLY_WARNING_VOLUME;
    public static final ForgeConfigSpec.BooleanValue KITTY_SKY_SHIFT;
    public static final ForgeConfigSpec.BooleanValue SKY_GLOW_ENABLED;
    public static final ForgeConfigSpec.BooleanValue SKY_GLOW_REPLACE_OMM;
    public static final ForgeConfigSpec.DoubleValue SKY_GLOW_STRENGTH;
    public static final ForgeConfigSpec.ConfigValue<java.util.List<? extends String>> SKY_GLOW_COLOURS;

    // ---- foreignVariants (other mods' meteor variant looks, meteor.ForeignVariantLooks) ----
    public static final ForgeConfigSpec.BooleanValue FOREIGN_LOOKS_ENABLED;

    // ---- craterExtras (other mods' blocks in the stone crater filler, meteor.CraterExtras) ----
    public static final ForgeConfigSpec.DoubleValue CRATER_EXTRAS_CINDRITE_CHANCE;
    public static final ForgeConfigSpec.DoubleValue CRATER_EXTRAS_RIMERITE_CHANCE;
    public static final ForgeConfigSpec.DoubleValue CRATER_EXTRAS_VEYRITE_CHANCE;
    public static final ForgeConfigSpec.DoubleValue KITTY_SKY_STRENGTH;
    public static final ForgeConfigSpec.IntValue KITTY_MESSAGE_RADIUS;
    public static final ForgeConfigSpec.BooleanValue KITTY_ANNOUNCE_END;
    public static final ForgeConfigSpec.IntValue KITTY_MIN_COUNT;
    public static final ForgeConfigSpec.IntValue KITTY_MAX_COUNT;
    public static final ForgeConfigSpec.IntValue KITTY_DURATION_TICKS;
    public static final ForgeConfigSpec.IntValue KITTY_MAX_ALIVE;
    public static final ForgeConfigSpec.IntValue KITTY_MAX_DROPS_PER_TICK;
    public static final ForgeConfigSpec.IntValue KITTY_SPREAD_RADIUS;
    public static final ForgeConfigSpec.IntValue KITTY_BASIC_LASER_RADIUS;
    public static final ForgeConfigSpec.IntValue KITTY_ADVANCED_LASER_RADIUS;
    public static final ForgeConfigSpec.IntValue KITTY_SIZE_MIN;
    public static final ForgeConfigSpec.IntValue KITTY_SIZE_MAX;
    public static final ForgeConfigSpec.DoubleValue KITTY_START_SPEED;
    public static final ForgeConfigSpec.DoubleValue KITTY_ACCELERATION;
    public static final ForgeConfigSpec.DoubleValue KITTY_MAX_ENTRY_ANGLE;
    public static final ForgeConfigSpec.DoubleValue KITTY_BLAST_POWER;
    public static final ForgeConfigSpec.BooleanValue KITTY_BLAST_FIRE;
    public static final ForgeConfigSpec.DoubleValue KITTY_BLAST_FIRE_CHANCE;
    public static final ForgeConfigSpec.DoubleValue KITTY_BLAST_DROP_SHARE;
    public static final ForgeConfigSpec.DoubleValue KITTY_TUNNEL_BORE_RADIUS;
    public static final ForgeConfigSpec.BooleanValue KITTY_CAPSULE_OUTER_SHELL;
    public static final ForgeConfigSpec.DoubleValue KITTY_BLAST_BLOCK_DAMAGE_SCALE;
    public static final ForgeConfigSpec.DoubleValue KITTY_TUNNEL_BUDGET;
    public static final ForgeConfigSpec.DoubleValue KITTY_TUNNEL_COST_BASE;
    public static final ForgeConfigSpec.DoubleValue KITTY_TUNNEL_FLUID_COST;
    public static final ForgeConfigSpec.IntValue KITTY_TUNNEL_MAX_LENGTH;
    public static final ForgeConfigSpec.ConfigValue<java.util.List<? extends String>> KITTY_TUNNEL_COST_OVERRIDES;
    public static final ForgeConfigSpec.BooleanValue KITTY_CAPSULE_ENABLED;
    public static final ForgeConfigSpec.IntValue KITTY_CAPSULE_MIN_VEYRITE;
    public static final ForgeConfigSpec.IntValue KITTY_CAPSULE_MAX_VEYRITE;
    public static final ForgeConfigSpec.DoubleValue KITTY_CAT_CHANCE;
    public static final ForgeConfigSpec.IntValue KITTY_MAX_CATS_PER_SHOWER;
    public static final ForgeConfigSpec.IntValue KITTY_CAT_DESPAWN_TICKS;
    public static final ForgeConfigSpec.IntValue KITTY_CAT_PLAYER_RANGE;
    public static final ForgeConfigSpec.BooleanValue KITTY_LASERS_ENABLED;
    public static final ForgeConfigSpec.DoubleValue KITTY_BASIC_LASER_PASS;
    public static final ForgeConfigSpec.DoubleValue KITTY_ADVANCED_LASER_PASS;
    public static final ForgeConfigSpec.IntValue KITTY_LASER_MIN_ALTITUDE;
    public static final ForgeConfigSpec.IntValue KITTY_LASER_REFRESH_TICKS;
    public static final ForgeConfigSpec.IntValue KITTY_MAX_BEAMS_PER_TICK;
    public static final ForgeConfigSpec.IntValue KITTY_LASER_SOUND_INTERVAL;
    public static final ForgeConfigSpec.IntValue KITTY_TRAIL_RANGE;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();

        b.comment("Which meteors become fire or ice meteors. The roll happens once, when a meteor enters the world.").push("variants");
        CINDRITE_ENABLED = b.comment("Allow fire (Cindrite) meteors.")
                .define("cindriteEnabled", true);
        RIMERITE_ENABLED = b.comment("Allow ice (Rimerite) meteors.")
                .define("rimeriteEnabled", true);
        CINDRITE_CHANCE = b.comment("Chance (0.0 - 1.0) that a new meteor is a Cindrite (fire) meteor.")
                .defineInRange("cindriteChance", 0.06D, 0.0D, 1.0D);
        RIMERITE_CHANCE = b.comment("Chance (0.0 - 1.0) that a new meteor is a Rimerite (ice) meteor. Rolled after Cindrite misses.")
                .defineInRange("rimeriteChance", 0.10D, 0.0D, 1.0D);
        VEYRITE_ENABLED = b.comment("Allow space (Veyrite) meteors.")
                .define("veyriteEnabled", true);
        VEYRITE_CHANCE = b.comment("Chance (0.0 - 1.0) that a new meteor is a Veyrite (space) meteor. Rolled after Cindrite and Rimerite miss. Not weighted by biome.")
                .defineInRange("veyriteChance", 0.05D, 0.0D, 1.0D);
        MIN_METEOR_SIZE = b.comment("Smallest Oh My, Meteors! size that can become a fire or ice meteor. Scatter meteors never do.")
                .defineInRange("minMeteorSize", 2, 1, 100);

        b.comment("How Cindrite (fire) meteors fall, hit and look. Multipliers on top of Oh My, Meteors! and the global crater / trail settings; 1.0 = unchanged.").push("cindrite");
        CINDRITE_V_TRAVEL_SPEED_MULT = b.comment("Fall speed multiplier (0.25 - 4.0). Multiplies how much speed the meteor gains every tick (OMM accelerationPower, normally 0.1).")
                .defineInRange("travelSpeedMult", 1.5D, 0.25D, 4.0D);
        CINDRITE_V_SIZE_MULT = b.comment("Size multiplier (0.25 - 4.0), applied once when the meteor becomes this variant. The result is rounded and kept within OMM's 1 - 100.")
                .defineInRange("sizeMult", 1.0D, 0.25D, 4.0D);
        CINDRITE_V_BLAST_POWER_MULT = b.comment("Impact explosion power multiplier (0.0 - 4.0).")
                .defineInRange("blastPowerMult", 1.25D, 0.0D, 4.0D);
        CINDRITE_V_CRATER_HALF_WIDTH_MULT = b.comment("Crater width multiplier (0.0 - 4.0) on top of crater.craterSpreadPerSize. crater.craterMaxHalfWidth still caps it.")
                .defineInRange("craterHalfWidthMult", 1.0D, 0.0D, 4.0D);
        CINDRITE_V_ENTITY_DAMAGE_MULT = b.comment("Multiplier (0.0 - 10.0) for the blast damage this meteor deals to living things (players included).")
                .defineInRange("entityDamageMult", 1.25D, 0.0D, 10.0D);
        CINDRITE_V_TRAIL_ENABLED = b.comment("Show this variant's fall trail. trail.trailEnabled must also be on.")
                .define("trailEnabled", true);
        CINDRITE_V_TRAIL_DENSITY = b.comment("Fall trail particle amount multiplier (0.0 - 4.0). 0 shows none.")
                .defineInRange("trailDensity", 0.8D, 0.0D, 4.0D);
        CINDRITE_V_IMPACT_BURST_ENABLED = b.comment("Show the burst of particles when this meteor lands.")
                .define("impactBurstEnabled", true);
        CINDRITE_V_IMPACT_BURST_DENSITY = b.comment("Impact burst particle amount multiplier (0.0 - 4.0). 0 shows none.")
                .defineInRange("impactBurstDensity", 0.8D, 0.0D, 4.0D);
        CINDRITE_V_BLAST_FIRE_SECONDS = b.comment("Living things inside the blast are set on fire for this many seconds (0 - 60, 0 = off). Fire-immune mobs are skipped.")
                .defineInRange("blastFireSeconds", 6, 0, 60);
        b.pop();

        b.comment("How Rimerite (ice) meteors fall, hit and look. Multipliers on top of Oh My, Meteors! and the global crater / trail settings; 1.0 = unchanged.").push("rimerite");
        RIMERITE_V_TRAVEL_SPEED_MULT = b.comment("Fall speed multiplier (0.25 - 4.0). Multiplies how much speed the meteor gains every tick (OMM accelerationPower, normally 0.1).")
                .defineInRange("travelSpeedMult", 0.75D, 0.25D, 4.0D);
        RIMERITE_V_SIZE_MULT = b.comment("Size multiplier (0.25 - 4.0), applied once when the meteor becomes this variant. The result is rounded and kept within OMM's 1 - 100.")
                .defineInRange("sizeMult", 1.25D, 0.25D, 4.0D);
        RIMERITE_V_BLAST_POWER_MULT = b.comment("Impact explosion power multiplier (0.0 - 4.0).")
                .defineInRange("blastPowerMult", 0.9D, 0.0D, 4.0D);
        RIMERITE_V_CRATER_HALF_WIDTH_MULT = b.comment("Crater width multiplier (0.0 - 4.0) on top of crater.craterSpreadPerSize. crater.craterMaxHalfWidth still caps it.")
                .defineInRange("craterHalfWidthMult", 1.25D, 0.0D, 4.0D);
        RIMERITE_V_ENTITY_DAMAGE_MULT = b.comment("Multiplier (0.0 - 10.0) for the blast damage this meteor deals to living things (players included).")
                .defineInRange("entityDamageMult", 0.8D, 0.0D, 10.0D);
        RIMERITE_V_TRAIL_ENABLED = b.comment("Show this variant's fall trail. trail.trailEnabled must also be on.")
                .define("trailEnabled", true);
        RIMERITE_V_TRAIL_DENSITY = b.comment("Fall trail particle amount multiplier (0.0 - 4.0). 0 shows none.")
                .defineInRange("trailDensity", 0.8D, 0.0D, 4.0D);
        RIMERITE_V_IMPACT_BURST_ENABLED = b.comment("Show the burst of particles when this meteor lands.")
                .define("impactBurstEnabled", true);
        RIMERITE_V_IMPACT_BURST_DENSITY = b.comment("Impact burst particle amount multiplier (0.0 - 4.0). 0 shows none.")
                .defineInRange("impactBurstDensity", 0.8D, 0.0D, 4.0D);
        RIMERITE_V_BLAST_FREEZE_TICKS = b.comment("Living things inside the blast get this many freeze ticks, like powder snow (0 - 600, 0 = off; 140 = fully frozen).")
                .defineInRange("blastFreezeTicks", 200, 0, 600);
        RIMERITE_V_IMPACT_SNOW_MULT = b.comment("Multiplier (0.0 - 4.0) on crater.rimeriteImpactSnowChance: how much snow the impact spreads.")
                .defineInRange("impactSnowMult", 1.0D, 0.0D, 4.0D);
        b.pop();

        b.comment("How Veyrite (space) meteors fall, hit and look. Multipliers on top of Oh My, Meteors! and the global crater / trail settings; 1.0 = unchanged.").push("veyrite");
        VEYRITE_V_TRAVEL_SPEED_MULT = b.comment("Fall speed multiplier (0.25 - 4.0). Multiplies how much speed the meteor gains every tick (OMM accelerationPower, normally 0.1).")
                .defineInRange("travelSpeedMult", 0.5D, 0.25D, 4.0D);
        VEYRITE_V_SIZE_MULT = b.comment("Size multiplier (0.25 - 4.0), applied once when the meteor becomes this variant. The result is rounded and kept within OMM's 1 - 100.")
                .defineInRange("sizeMult", 1.0D, 0.25D, 4.0D);
        VEYRITE_V_BLAST_POWER_MULT = b.comment("Impact explosion power multiplier (0.0 - 4.0).")
                .defineInRange("blastPowerMult", 1.0D, 0.0D, 4.0D);
        VEYRITE_V_CRATER_HALF_WIDTH_MULT = b.comment("Crater width multiplier (0.0 - 4.0) on top of crater.craterSpreadPerSize. crater.craterMaxHalfWidth still caps it.")
                .defineInRange("craterHalfWidthMult", 1.0D, 0.0D, 4.0D);
        VEYRITE_V_ENTITY_DAMAGE_MULT = b.comment("Multiplier (0.0 - 10.0) for the blast damage this meteor deals to living things (players included).")
                .defineInRange("entityDamageMult", 1.0D, 0.0D, 10.0D);
        VEYRITE_V_TRAIL_ENABLED = b.comment("Show this variant's fall trail. trail.trailEnabled must also be on.")
                .define("trailEnabled", true);
        VEYRITE_V_TRAIL_DENSITY = b.comment("Fall trail particle amount multiplier (0.0 - 4.0). 0 shows none.")
                .defineInRange("trailDensity", 0.8D, 0.0D, 4.0D);
        VEYRITE_V_IMPACT_BURST_ENABLED = b.comment("Show the burst of particles when this meteor lands.")
                .define("impactBurstEnabled", true);
        VEYRITE_V_IMPACT_BURST_DENSITY = b.comment("Impact burst particle amount multiplier (0.0 - 4.0). 0 shows none.")
                .defineInRange("impactBurstDensity", 0.8D, 0.0D, 4.0D);
        b.pop();
        b.pop();

        b.comment("Temperature bands and the biome-weighted meteor roll. Temperatures come from Not Mine Legacy, in TU",
                        "(thermal units: plains 0.8, forests about 0.7, desert 2.0, snowy biomes 0.0 or below).",
                        "Below coldBelow is COLD; at or above hotAbove is HOT; otherwise at or above warmAbove is WARM;",
                        "everything else (plains, forests) is NEUTRAL. Keep coldBelow < warmAbove <= hotAbove.")
                .push("temperature");
        COLD_BELOW = b.comment("Below this temperature (TU) a place counts as COLD.")
                .defineInRange("coldBelow", 0.15D, -10.0D, 10.0D);
        WARM_ABOVE = b.comment("At or above this temperature (TU) a place counts as WARM (unless it is HOT).")
                .defineInRange("warmAbove", 1.0D, -10.0D, 10.0D);
        HOT_ABOVE = b.comment("At or above this temperature (TU) a place counts as HOT.")
                .defineInRange("hotAbove", 1.5D, -10.0D, 10.0D);
        RAIN_DELTA = b.comment("Felt-temperature change (TU) for a Cindrite or Rimerite block that rain falls on (open to the sky, rain falling at its spot).",
                        "Added on top of the ambient and neighbour heat. Negative = cooler. 0 = rain makes no difference. Not applied in the Nether and other ultra-warm dimensions.")
                .defineInRange("rainDelta", -0.6D, -10.0D, 10.0D);
        SNOW_DELTA = b.comment("Felt-temperature change (TU) for a block that snow falls on (open to the sky, snowing at its spot).",
                        "Added on top of the ambient and neighbour heat. Negative = colder. Not applied in the Nether and other ultra-warm dimensions.")
                .defineInRange("snowDelta", -1.0D, -10.0D, 10.0D);
        BIOME_WEIGHTED_VARIANTS = b.comment("Weight the fire / ice meteor roll by the biome under the meteor (hot biomes get more fire meteors, cold biomes more ice meteors).")
                .define("biomeWeightedVariants", true);
        HOT_CINDRITE_WEIGHT = b.comment("In a HOT biome, the Cindrite (fire) meteor chance is multiplied by this.")
                .defineInRange("hotCindriteWeight", 2.0D, 0.0D, 10.0D);
        HOT_RIMERITE_WEIGHT = b.comment("In a HOT biome, the Rimerite (ice) meteor chance is multiplied by this.")
                .defineInRange("hotRimeriteWeight", 0.25D, 0.0D, 10.0D);
        COLD_RIMERITE_WEIGHT = b.comment("In a COLD biome, the Rimerite (ice) meteor chance is multiplied by this.")
                .defineInRange("coldRimeriteWeight", 2.0D, 0.0D, 10.0D);
        COLD_CINDRITE_WEIGHT = b.comment("In a COLD biome, the Cindrite (fire) meteor chance is multiplied by this.")
                .defineInRange("coldCindriteWeight", 0.25D, 0.0D, 10.0D);
        b.pop();

        b.comment("The crater of Cindrite / Rimerite blocks a fire or ice meteor leaves behind.").push("crater");
        CRATER_SPREAD_PER_SIZE = b.comment("Crater half-width = round(meteor size * this value), capped by craterMaxHalfWidth.")
                .defineInRange("craterSpreadPerSize", 1.0D, 0.0D, 4.0D);
        CRATER_MAX_HALF_WIDTH = b.comment("Hard cap on the crater half-width, in blocks.")
                .defineInRange("craterMaxHalfWidth", 12, 1, 24);
        CRATER_FILL_CHANCE = b.comment("Chance that an eligible block next to the blast hollow becomes crater material (the floor of the hollow, two blocks deep, always does).")
                .defineInRange("craterFillChance", 0.30D, 0.0D, 1.0D);
        CRATER_RARE_BLOCK_ONE_IN = b.comment("One in this many crater blocks is the rare block instead (magma block for Cindrite, blue ice for Rimerite). 0 disables.")
                .defineInRange("craterRareBlockOneIn", 45, 0, 10000);
        CRATER_MAX_BLOCK_WRITES = b.comment("Hard cap on blocks written per impact, so a huge meteor cannot stall a tick.")
                .defineInRange("craterMaxBlockWrites", 4000, 1, 20000);
        RIMERITE_IMPACT_SNOW_CHANCE = b.comment("After a Rimerite impact: chance that an exposed top surface of the blast hollow gets a snow layer.")
                .defineInRange("rimeriteImpactSnowChance", 0.5D, 0.0D, 1.0D);
        RIMERITE_IMPACT_MELT_HOT = b.comment("A Rimerite crater in a HOT biome: chance that each Rimerite block is placed as water instead (air in the Nether and other ultra-warm dimensions).")
                .defineInRange("rimeriteImpactMeltHot", 0.3D, 0.0D, 1.0D);
        b.pop();

        b.comment("Particles shown while a fire or ice meteor falls. Server side only, restrained counts.").push("trail");
        TRAIL_ENABLED = b.comment("Show the fall trail.")
                .define("trailEnabled", true);
        TRAIL_RANGE = b.comment("Only players within this many blocks of the meteor see the trail.")
                .defineInRange("trailRange", 128, 16, 512);
        b.pop();

        b.comment("Meteor randomness and the impact formula. Every impact works out one 'energy' value:",
                "  energy = meteor size x sqrt(speed roll)   (size after randomness and the variant sizeMult; speed roll = the meteor's random fall speed factor, 1.0 when randomness is off)",
                "and everything an impact does scales from it: blast power and crater area, how much ore and rock it leaves, and how far / how loud the distant crash is.")
                .push("impactFormula");
        RANDOMIZE_METEORS = b.comment("Give every Oh My, Meteors! meteor (plain ones too, and command-summoned ones without an explicit size) a random size and fall speed.",
                        "Turn off for strict meteors: sizes then come only from Oh My, Meteors! and the variant sizeMult, speeds only from the variant travelSpeedMult.")
                .define("randomizeMeteors", true);
        RANDOM_SIZE_SPREAD = b.comment("Random size change, as a fraction: 0.25 = each meteor is 75% - 125% of its rolled size.")
                .defineInRange("randomSizeSpread", 0.25D, 0.0D, 0.9D);
        RANDOM_SPEED_MIN = b.comment("Lowest random fall speed factor (multiplies the meteor's acceleration).")
                .defineInRange("randomSpeedMin", 0.7D, 0.2D, 3.0D);
        RANDOM_SPEED_MAX = b.comment("Highest random fall speed factor. If lower than randomSpeedMin the two are swapped.")
                .defineInRange("randomSpeedMax", 1.5D, 0.2D, 3.0D);
        COMMAND_RANDOM_SIZE_MIN = b.comment("/ohnomoremeteors meteor without a size: smallest random size.")
                .defineInRange("commandRandomSizeMin", 4, 1, 100);
        COMMAND_RANDOM_SIZE_MAX = b.comment("/ohnomoremeteors meteor without a size: largest random size.")
                .defineInRange("commandRandomSizeMax", 16, 1, 100);
        CRATER_STYLE = b.comment("CORE: a compact meteorite lump in the crater, close to an Oh My, Meteors! meteor (default).",
                        "LINED: the old Falling Meteors style crater lined with ore (uses the [crater] fill settings; much more material).")
                .defineEnum("craterStyle", CraterStyle.CORE);
        RESOURCES_PER_ENERGY = b.comment("Ore blocks (Cindrite / Rimerite / Veyrite) in the lump = round(energy x this). A plain size-10 Oh My, Meteors! meteor leaves about 5 meteoric rock.")
                .defineInRange("resourcesPerEnergy", 0.45D, 0.0D, 5.0D);
        MAX_RESOURCES_PER_IMPACT = b.comment("Most ore blocks one impact can leave.")
                .defineInRange("maxResourcesPerImpact", 40, 1, 256);
        LUMP_BLOCKS_PER_ENERGY = b.comment("Total blocks in the meteorite lump (ore + rock filler) = round(energy x this); never fewer than the ore blocks.")
                .defineInRange("lumpBlocksPerEnergy", 4.5D, 0.0D, 40.0D);
        MAX_LUMP_BLOCKS = b.comment("Most blocks in one meteorite lump.")
                .defineInRange("maxLumpBlocks", 360, 1, 2000);
        HEARING_RANGE_PER_ENERGY = b.comment("Distant crash hearing range = distantImpactMinDistance + energy x this, capped by distantImpactMaxDistance.")
                .defineInRange("hearingRangePerEnergy", 60.0D, 0.0D, 500.0D);
        LOUDNESS_BASE = b.comment("Distant crash loudness = loudnessBase + energy x loudnessPerEnergy, capped by loudnessCap, then faded with distance.")
                .defineInRange("loudnessBase", 0.30D, 0.0D, 1.0D);
        LOUDNESS_PER_ENERGY = b.comment("See loudnessBase.")
                .defineInRange("loudnessPerEnergy", 0.02D, 0.0D, 0.2D);
        LOUDNESS_CAP = b.comment("Loudest the distant crash can ever be (1.0 = full volume). Keeps huge meteors from being deafening.")
                .defineInRange("loudnessCap", 0.8D, 0.05D, 1.0D);
        LOG_IMPACTS = b.comment("Log the worked-out numbers (energy, blast, ore, hearing range) for every fire / ice / space impact.")
                .define("logImpacts", true);
        CINDRITE_LAVA_POCKET_CHANCE = b.comment("Chance that a Cindrite meteorite lump holds a small sealed lava pocket (lava only where it cannot flow out).")
                .defineInRange("cindriteLavaPocketChance", 0.2D, 0.0D, 1.0D);
        CINDRITE_LAVA_POCKET_MAX = b.comment("Most lava source blocks in one Cindrite lava pocket (1 to this many).")
                .defineInRange("cindriteLavaPocketMax", 2, 1, 8);
        PLAIN_METEORS_NO_ICE_OR_LAVA = b.comment("Plain Oh My, Meteors! meteors stay plain rock: OMM's icy structures and its special (easter egg) structures are never picked,",
                        "and every block in plainMeteorStrippedBlocks that the impact itself places is swapped (fluids / snow -> air, the rest -> blackstone / smooth basalt).",
                        "Ice and fire belong to this add-on's Rimerite and Cindrite meteors. Ice or lakes already there are never touched; meteors claimed by other add-ons are left alone.")
                .define("plainMeteorsNoIceOrLava", true);
        PLAIN_METEOR_STRIPPED_BLOCKS = b.comment("Blocks a plain meteor's impact may not leave (see plainMeteorsNoIceOrLava). Default: ice of every kind, snow, water, lava,",
                        "and free loot (netherite / coal / raw iron blocks, diamond / iron / lapis ores, gilded blackstone). Magma is allowed.")
                .defineListAllowEmpty(java.util.List.of("plainMeteorStrippedBlocks"),
                        () -> com.temog.notminelegacy.ohnomoremeteors.meteor.PlainMeteorCleanup.DEFAULT_STRIPPED,
                        o -> o instanceof String str && net.minecraft.resources.ResourceLocation.tryParse(str) != null);
        b.pop();

        b.comment("Distant impact sound: players far from any meteor landing hear a subtitled crash from its direction.").push("distantImpact");
        DISTANT_IMPACT_ENABLED = b.comment("Play the distant impact sound for every Oh My, Meteors! landing (plain, fire and ice meteors).")
                .define("distantImpactEnabled", true);
        DISTANT_IMPACT_MIN_DISTANCE = b.comment("Players closer than this hear the normal explosion instead.")
                .defineInRange("distantImpactMinDistance", 64, 16, 1024);
        DISTANT_IMPACT_VERY_FAR_DISTANCE = b.comment("From this distance the softer 'very far' rumble plays instead of the 'far' one.")
                .defineInRange("distantImpactVeryFarDistance", 512, 16, 100000);
        DISTANT_IMPACT_MAX_DISTANCE = b.comment("Players farther than this hear nothing.")
                .defineInRange("distantImpactMaxDistance", 4096, 64, 100000);
        DISTANT_IMPACT_COOLDOWN_TICKS = b.comment("A player hears at most one distant impact per this many ticks (meteor showers).")
                .defineInRange("distantImpactCooldownTicks", 60, 0, 6000);
        DISTANT_IMPACT_VOLUME = b.comment("Overall loudness multiplier of the distant impact sound.")
                .defineInRange("distantImpactVolume", 1.0D, 0.0D, 2.0D);
        b.pop();

        b.comment("Cindrite block behaviour.").push("cindrite");
        CINDRITE_HOT_CONTACT_IGNITES = b.comment("Anything touching the top of Cindrite at full heat (3) (mobs, players, dropped items...) catches fire after cindriteHotContactTicks.",
                        "Fire-immune entities, fire-resistant items, creative players and wearers of the full Cindrite set are spared.")
                .define("cindriteHotContactIgnites", true);
        CINDRITE_HOT_CONTACT_TICKS = b.comment("Ticks of contact before catching fire (30 = 1.5 s). Short hops do not reset it.")
                .defineInRange("cindriteHotContactTicks", 30, 1, 400);
        CINDRITE_HOT_CONTACT_FIRE_SECONDS = b.comment("Seconds of burning when it catches; refreshed while contact lasts.")
                .defineInRange("cindriteHotContactFireSeconds", 4, 1, 30);
        CINDRITE_COOL_STEP_CHANCE = b.comment("Base chance per random tick that a hot Cindrite block cools down one heat step.",
                        "Multiplied by the cindriteCoolMult* value of the band of the felt temperature (ambient + neighbour heat + rain/snow delta).")
                .defineInRange("cindriteCoolStepChance", 0.5D, 0.0D, 1.0D);
        CINDRITE_COOL_TO_BLACKSTONE_CHANCE = b.comment("When the heat runs out by normal cooling, chance that the block becomes blackstone instead of cooled Cindrite.",
                        "Touching water or cold blocks still makes obsidian, not blackstone.")
                .defineInRange("cindriteCoolToBlackstoneChance", 0.25D, 0.0D, 1.0D);
        CINDRITE_QUENCHES_IN_WATER = b.comment("A hot Cindrite block touching water turns into obsidian.")
                .define("cindriteQuenchesInWater", true);
        CINDRITE_DAMAGES_ENTITIES = b.comment("While hot, Cindrite hurts entities that walk on it (like a magma block).")
                .define("cindriteDamagesEntities", true);
        CINDRITE_COOL_MULT_COLD = b.comment("Cooling speed multiplier in a COLD place (cools faster).")
                .defineInRange("cindriteCoolMultCold", 2.0D, 0.0D, 10.0D);
        CINDRITE_COOL_MULT_NEUTRAL = b.comment("Cooling speed multiplier in a NEUTRAL place (plains, forests).")
                .defineInRange("cindriteCoolMultNeutral", 1.0D, 0.0D, 10.0D);
        CINDRITE_COOL_MULT_WARM = b.comment("Cooling speed multiplier in a WARM place (cools slower).")
                .defineInRange("cindriteCoolMultWarm", 0.6D, 0.0D, 10.0D);
        CINDRITE_COOL_MULT_HOT = b.comment("Cooling speed multiplier in a HOT place such as a desert (cools much slower).")
                .defineInRange("cindriteCoolMultHot", 0.35D, 0.0D, 10.0D);
        CINDRITE_REHEAT_ABOVE = b.comment("If the heat from the six neighbouring blocks plus the rain/snow delta adds up to at least this (TU; lava +3.0, fire +2.5, magma +1.5; rain -0.6),",
                        "hot Cindrite stops cooling and may gain heat back. The biome temperature is not part of this sum, so a desert alone never holds it hot. Default 1.6 sits just above one magma block, so crater magma alone",
                        "does not keep Cindrite hot forever; lava and fire still do. Must be above 0, or hot Cindrite would never cool.")
                .defineInRange("cindriteReheatAbove", 1.6D, 0.01D, 16.0D);
        CINDRITE_REHEAT_CHANCE = b.comment("Chance per random tick that Cindrite next to strong heat gains one heat step (up to the maximum of 3).")
                .defineInRange("cindriteReheatChance", 0.25D, 0.0D, 1.0D);
        CINDRITE_NETHER_MIN_HEAT = b.comment("In the Nether and other ultra-warm dimensions, Cindrite never cools below this heat step (0 - 3).")
                .defineInRange("cindriteNetherMinHeat", 1, 0, 3);
        CINDRITE_COLD_QUENCH = b.comment("Hot Cindrite next to ice, snow or powder snow melts that block and loses one heat step (hiss and steam).",
                        "The cold block set is the block tag ohnomoremeteors:quenches_cindrite.")
                .define("cindriteColdQuench", true);
        b.pop();

        b.comment("Rimerite block behaviour.").push("rimerite");
        RIMERITE_COLD_CONTACT_FREEZES = b.comment("A living entity standing on Rimerite at full frost (3) starts freezing like in powder snow, after rimeriteColdContactTicks of contact.",
                        "Leather armour, creative mode and freeze-immune mobs are spared, as with powder snow.")
                .define("rimeriteColdContactFreezes", true);
        RIMERITE_COLD_CONTACT_TICKS = b.comment("Ticks of contact before the freezing starts (30 = 1.5 s). Short hops do not reset it.")
                .defineInRange("rimeriteColdContactTicks", 30, 1, 400);
        RIMERITE_FREEZE_WATER_CHANCE = b.comment("Chance per random tick that Rimerite freezes one adjacent water source block into ice. Only below warmAbove.")
                .defineInRange("rimeriteFreezeWaterChance", 0.25D, 0.0D, 1.0D);
        RIMERITE_SNOW_CHANCE = b.comment("Chance per random tick that Rimerite puts a snow layer on the air block above it. Only below rimeriteSnowBelow.")
                .defineInRange("rimeriteSnowChance", 0.15D, 0.0D, 1.0D);
        RIMERITE_MELTING = b.comment("Rimerite melts into water in warm and hot places and next to strong heat (air in the Nether and other ultra-warm dimensions).",
                        "Cold and neutral places never melt it on their own.",
                        "Turning it off also stops strong heat (lava, fire) stripping frost, so frost can come back even next to heat.")
                .define("rimeriteMelting", true);
        RIMERITE_MELT_CHANCE_WARM = b.comment("Chance per random tick that Rimerite in a WARM place melts.")
                .defineInRange("rimeriteMeltChanceWarm", 0.02D, 0.0D, 1.0D);
        RIMERITE_MELT_CHANCE_HOT = b.comment("Chance per random tick that Rimerite in a HOT place melts.")
                .defineInRange("rimeriteMeltChanceHot", 0.08D, 0.0D, 1.0D);
        RIMERITE_HEAT_MELT_ABOVE = b.comment("If the heat from the six neighbouring blocks adds up to at least this (TU; lava +3.0, fire +2.5, magma +1.5, lit campfire +1.5),",
                        "Rimerite melts with chance rimeriteMeltChanceHeat whatever the biome. Must be above 0, or Rimerite would melt everywhere.")
                .defineInRange("rimeriteHeatMeltAbove", 1.0D, 0.01D, 16.0D);
        RIMERITE_MELT_CHANCE_HEAT = b.comment("Chance per random tick that Rimerite next to strong heat melts.")
                .defineInRange("rimeriteMeltChanceHeat", 0.25D, 0.0D, 1.0D);
        RIMERITE_SNOW_BELOW = b.comment("Rimerite only lays snow when the temperature (TU) is below this (default 0.75: plains no, cold biomes yes).",
                        "Water and ice next to the block are left out of the temperature used for Rimerite's own snow, water freezing and frost hold.")
                .defineInRange("rimeriteSnowBelow", 0.75D, -10.0D, 10.0D);
        RIMERITE_COLD_EFFECT_MULT = b.comment("In a COLD place the freeze-water and snow chances are multiplied by this.")
                .defineInRange("rimeriteColdEffectMult", 1.5D, 0.0D, 10.0D);
        RIMERITE_FROST_DECAY_CHANCE = b.comment("Rimerite frost (0 - 3; crater blocks start at 3). Base chance per random tick that a frosted block loses one frost step (0.0 - 1.0).",
                        "It is multiplied by the climate multiplier below for the block's place.")
                .defineInRange("rimeriteFrostDecayChance", 0.3D, 0.0D, 1.0D);
        RIMERITE_FROST_DECAY_MULT_COLD = b.comment("Frost decay multiplier in a COLD place (0.0 - 10.0). 0 means frost never fades there.")
                .defineInRange("rimeriteFrostDecayMultCold", 0.0D, 0.0D, 10.0D);
        RIMERITE_FROST_DECAY_MULT_NEUTRAL = b.comment("Frost decay multiplier in a NEUTRAL place (0.0 - 10.0).")
                .defineInRange("rimeriteFrostDecayMultNeutral", 0.5D, 0.0D, 10.0D);
        RIMERITE_FROST_DECAY_MULT_WARM = b.comment("Frost decay multiplier in a WARM place (0.0 - 10.0).")
                .defineInRange("rimeriteFrostDecayMultWarm", 1.0D, 0.0D, 10.0D);
        RIMERITE_FROST_DECAY_MULT_HOT = b.comment("Frost decay multiplier in a HOT place and in ultra-warm dimensions such as the Nether (0.0 - 10.0).")
                .defineInRange("rimeriteFrostDecayMultHot", 2.0D, 0.0D, 10.0D);
        RIMERITE_FROST_REFREEZE_CHANCE = b.comment("Chance per random tick (0.0 - 1.0) that a frosted block regains one frost step, in a COLD place or next to ice, snow or powder snow.",
                        "Strong heat next to the block always strips frost first (rimeriteMeltChanceHeat chance), then melts it at frost 0.")
                .defineInRange("rimeriteFrostRefreezeChance", 0.2D, 0.0D, 1.0D);
        RIMERITE_THAW_TO_RIME_WORN_CHANCE = b.comment("When the last frost step (1 to 0) fades by normal thawing, chance that the block becomes Rime-worn Stone instead of bare Rimerite.",
                        "Melting into water and strong-heat stripping are not affected.")
                .defineInRange("rimeriteThawToRimeWornChance", 0.25D, 0.0D, 1.0D);
        b.pop();

        b.comment("Abilities of the meteor gear. Meteoric gear's magnetism (Pull / Push) is set in the [magnetism] section.").push("gear");
        RADIATION_GEAR_RESISTANCE = b.comment("Rimerite, Meteoric and Cindrite armour adjust the Create Nuclear radiation resistance attribute (createnuclear:generic.irradiated_resistance):",
                        "Rimerite +0.02/+0.05/+0.04/+0.01 (full set +0.12), Meteoric +0.04/+0.07/+0.06/+0.03 (full +0.20), Cindrite -0.04 per piece (full -0.16), as helmet/chestplate/leggings/boots.",
                        "Nothing happens without Create Nuclear. Veyrite armour has no modifier.",
                        "Changing this applies to armour when it is next put on; worn armour keeps its old value until re-equipped or the world is reloaded.")
                .define("radiationGearResistance", true);
        RIMERITE_ABILITIES = b.comment("Rimerite 'cool' abilities: pickaxe turns magma blocks into obsidian (not with Silk Touch) and keeps ice, shovel finds snowballs in sand and an extra one in snow layers,",
                        "hoe finds snowballs in leaves and grass, sword/axe chill targets and hit fire mobs harder, full armour chills melee attackers.",
                        "No snowball or magma bonus with Silk Touch.")
                .define("rimeriteAbilities", true);
        RIMERITE_SNOWBALL_CHANCE = b.comment("Chance that a Rimerite shovel finds 1-2 snowballs in sand (the hoe uses half of it on leaves and grass).")
                .defineInRange("rimeriteSnowballChance", 0.15D, 0.0D, 1.0D);
        CINDRITE_ABILITIES = b.comment("Cindrite 'heat' abilities: tools sometimes smelt what they mine, the pickaxe finds fire charges in coal ore, basalt and tuff,",
                        "sword/axe set targets on fire, the full armour set ignores fire and lava (each 10 seconds spent burning or in lava, added up, costs every piece 1 durability; the fire goes out once the wearer leaves fire and lava).")
                .define("cindriteAbilities", true);
        CINDRITE_ORE_SMELT_CHANCE = b.comment("Chance per drop that a Cindrite pickaxe smelts what an ore drops (raw iron to an iron ingot...).")
                .defineInRange("cindriteOreSmeltChance", 0.25D, 0.0D, 1.0D);
        CINDRITE_SMELT_CHANCE = b.comment("Chance per drop that a Cindrite shovel, axe or hoe smelts what it mines (sand to glass, logs to charcoal...).")
                .defineInRange("cindriteSmeltChance", 0.15D, 0.0D, 1.0D);
        CINDRITE_FIRE_CHARGE_CHANCE = b.comment("Chance that a Cindrite pickaxe also gets a fire charge from coal ore, basalt or tuff.")
                .defineInRange("cindriteFireChargeChance", 0.02D, 0.0D, 1.0D);
        CINDRITE_FURNACE_REPAIR = b.comment("Damaged Cindrite gear in a furnace's input slot is repaired by the heat fuel it burns (lava bucket a lot, magma block a little).",
                        "A repair uses up the rest of that fuel item's burn time.")
                .define("cindriteFurnaceRepair", true);
        CINDRITE_HEAT_FUELS = b.comment("Magma blocks, magma cream, blaze powder and fire charges count as furnace fuel (needed to repair with them; applies to all furnaces).",
                        "Also read on each client from its own config file: keep it the same on the server and all clients.")
                .define("cindriteHeatFuels", true);
        RIMERITE_FROSTERY_REPAIR = b.comment("Damaged Rimerite gear in a Frostery's input slot is repaired by the cold fuel it uses (blue ice a lot, a snowball a little).",
                        "A repair uses up the rest of that fuel item's burn time.",
                        "Also read on each client from its own config file: keep it the same on the server and all clients.")
                .define("rimeriteFrosteryRepair", true);
        b.pop();

        b.comment("Veyrite block behaviour.").push("veyrite");
        VEYRITE_DISCHARGE_CHANCE = b.comment("Chance per random tick that charged Veyrite loses one charge step (3 heated, 2-1 warm, 0 cool).")
                .defineInRange("veyriteDischargeChance", 0.2D, 0.0D, 1.0D);
        VEYRITE_POISON_ENABLED = b.comment("Players standing on charged Veyrite are poisoned: warm (charge 1-2) Poison I, heated (charge 3) Poison II. Cool Veyrite is harmless.")
                .define("veyritePoisonEnabled", true);
        VEYRITE_POISON_DELAY_TICKS = b.comment("Ticks a player can stand on charged Veyrite before the poison starts (20 ticks = 1 second).")
                .defineInRange("veyritePoisonDelayTicks", 40, 0, 1200);
        VEYRITE_POISON_MAX_TICKS = b.comment("The poison lasts as long as the player has stood on charged Veyrite, up to this many ticks.")
                .defineInRange("veyritePoisonMaxTicks", 600, 20, 12000);
        b.pop();

        b.comment("Oh My, Meteors! meteoric rock.").push("meteoricRock");
        METEORIC_ROCK_WATER_QUENCH = b.comment("Hot or mid (warm) meteoric rock that is not preserved and touches water drops straight to normal, with a hiss and steam.")
                .define("meteoricRockWaterQuench", true);
        METEORIC_ROCK_SOUNDS = b.comment("Meteoric rock plays this add-on's own break/step/place/hit/fall sounds instead of vanilla stone.",
                        "Also read on each client from its own config file: keep it the same on the server and all clients.")
                .define("meteoricRockSounds", true);
        METEORIC_ROCK_REHEAT = b.comment("What flint and steel or a fire charge does to meteoric rock that is not preserved.",
                        "DISABLED (default): nothing; the rock only gets hot in a meteor landing, so imprints stay limited to landings.",
                        "COST: Oh My, Meteors! reheating (normal -> mid -> hot), but each step costs durability or one fire charge.",
                        "VANILLA: Oh My, Meteors! free reheating. Note: COST and VANILLA let players make hot rock again and again,",
                        "which reopens unlimited imprint farms.")
                .defineEnum("meteoricRockReheat", ReheatMode.DISABLED);
        METEORIC_ROCK_REHEAT_DURABILITY_COST = b.comment("COST only: flint and steel durability spent per reheat step (a fire charge is always used up). Creative players pay nothing.")
                .defineInRange("meteoricRockReheatDurabilityCost", 8, 0, 64);
        METEORIC_ROCK_PLACED_COLD = b.comment("Meteoric rock placed from its item (by a player, a dispenser or any other automation) starts normal (cold) instead of hot.",
                        "Without this, silk-touching hot rock and placing it again gives fresh hot rock every time (an unlimited imprint farm).",
                        "Rock left by a meteor landing is not affected.")
                .define("meteoricRockPlacedCold", true);
        b.pop();

        b.comment("Meteoric imprint: a material resting on HOT meteoric rock is imprinted, and carries the imprint into equipment",
                        "it is crafted into (as the Magnetism enchantment).",
                        "JEI info pages (with JEI installed) are written from each client's own copy of this section, on world join.")
                .push("imprint");
        IMPRINT_ENABLED = b.comment("Master switch for imprinting and its carry-through. Off: nothing new is imprinted, imprints are not carried,",
                        "and the imprint tooltip is hidden. Already imprinted items keep their data (they still do not stack with plain ones).",
                        "Also read on each client from its own config file (tooltip, JEI page): keep it the same on the server and all clients.")
                .define("imprintEnabled", true);
        IMPRINT_GLINT = b.comment("Imprinted materials show the enchantment glint.",
                        "Also read on each client from its own config file: keep it the same on the server and all clients.")
                .define("imprintGlint", true);
        IMPRINT_TICKS = b.comment("Ticks (20 = 1 second) an item must rest on hot meteoric rock before it is imprinted. Checked once a second,",
                        "so the real wait can be up to 20 ticks longer.")
                .defineInRange("imprintTicks", 100, 20, 1200);
        IMPRINT_BOOKS = b.comment("A plain book resting on hot meteoric rock becomes an enchanted book of Magnetism.")
                .define("imprintBooks", true);
        IMPRINT_BOOK_LEVEL = b.comment("Magnetism level of the enchanted book a book on hot rock becomes (1 - 3).")
                .defineInRange("imprintBookLevel", 1, 1, 3);
        IMPRINT_MAX_TRACKED_PER_LEVEL = b.comment("Lag guard: at most this many loose items per dimension are watched for imprinting at once.",
                        "Only items that could be imprinted (and plain books) are watched; items beyond the cap are never imprinted.")
                .defineInRange("imprintMaxTrackedPerLevel", 512, 16, 8192);
        IMPRINT_CARRY_CRAFTING = b.comment("Crafting (crafting table and the 2x2 inventory grid) carries imprints. Equipment gets Magnetism by the share of",
                        "imprinted ingredients (all = III, half or more = II, less = I; recipe filler such as string, leather and templates",
                        "is left out); a material (nuggets to an ingot) stays imprinted only when every ingredient is; anything else, and any",
                        "recipe that gives more items than imprinted ingredients (block to 9 ingots), comes out plain.")
                .define("carryCrafting", true);
        IMPRINT_CARRY_FURNACE = b.comment("The furnace, blast furnace and smoker carry an imprint from the input to the result (raw ore to ingot).",
                        "Imprinted and plain results never mix in the output slot (the furnace waits until it is emptied); that guard stays on",
                        "even when this is off. The Frostery never carries.")
                .define("carryFurnace", true);
        IMPRINT_CARRY_SMITHING = b.comment("Smithing upgrades (such as netherite) carry an imprint from the addition: the base counts as one plain",
                        "ingredient, so an imprinted addition gives at least Magnetism II; a higher Magnetism already on the base is kept.",
                        "Armour trims never carry. Also read on each client from its own config file.")
                .define("carrySmithing", true);
        IMPRINT_GRINDSTONE_XP = b.comment("Grinding Magnetism off gear or a book gives experience like other enchantments. Off (default): Magnetism gives",
                        "no experience. An imprinted material put alone in a grindstone always comes out plain with no experience.")
                .define("grindstoneXp", false);
        IMPRINT_ANVIL_PROMOTION = b.comment("Combining two items or books with the same Magnetism level in an anvil raises it by one (vanilla rule).",
                        "Off (default): the result keeps the higher of the two levels, so Magnetism only comes from imprints.",
                        "Also read on each client from its own config file.")
                .define("anvilPromotion", false);
        b.pop();

        b.comment("Magnetism: the Pull / Push of Meteoric gear and the (lighter) Magnetism enchantment.",
                        "JEI info pages (with JEI installed) are written from each client's own copy of this section, on world join.").push("magnetism");
        MAGNETISM_ENABLED = b.comment("Master switch. Off: Meteoric gear and the Magnetism enchantment do nothing (the enchantment stays registered,",
                        "so items keep it). Sneak + right-click in the air with a tool or weapon cycles Off / Pull / Push; armour",
                        "modes are set in the picker (key G by default). Also read on each client from its own config file.")
                .define("magnetismEnabled", true);
        MAGNET_TOOL_RANGE = b.comment("Blocks: how far a held Meteoric tool pulls or pushes metal items (before the armour bonus).")
                .defineInRange("magnetToolRange", 4.0D, 1.0D, 16.0D);
        MAGNET_ARMOUR_RANGE_PER_PIECE = b.comment("Blocks: each worn Meteoric armour piece (any mode) adds this to a held Meteoric tool's range.",
                        "The armour field itself reaches this far per active Meteoric piece (half of it per Magnetism-only piece).")
                .defineInRange("magnetArmourRangePerPiece", 2.0D, 0.0D, 8.0D);
        MAGNET_MAX_RANGE = b.comment("Blocks: the longest range a held tool or enchanted item reaches (with the armour bonus). It caps held tools and enchant range only; armour uses magnetArmourMaxRange.")
                .defineInRange("magnetMaxRange", 12.0D, 1.0D, 32.0D);
        MAGNET_ARMOUR_MAX_RANGE = b.comment("Blocks: the longest range of the armour field.")
                .defineInRange("magnetArmourMaxRange", 8.0D, 1.0D, 32.0D);
        MAGNET_ENCHANT_STRENGTH = b.comment("Strength per Magnetism level on gear that is not Meteoric (a Meteoric piece is 1.0; Magnetism III = 3 x this).")
                .defineInRange("magnetismEnchantStrength", 0.25D, 0.0D, 1.0D);
        MAGNET_ENCHANT_BASE_RANGE = b.comment("Blocks: range of a held Magnetism tool that is not Meteoric = this + its Magnetism level (no armour bonus),",
                        "never more than magnetToolRange (Magnetism is the lighter magnet). Default 1.0: I = 2, II = 3, III = 4 blocks.")
                .defineInRange("magnetEnchantBaseRange", 1.0D, 0.0D, 16.0D);
        MAGNET_MAX_ITEMS_PER_TICK = b.comment("Lag guard: at most this many item entities (the nearest) are moved per player per magnet update.")
                .defineInRange("magnetMaxItemsPerTick", 16, 1, 128);
        MAGNET_ARMOUR_FIELD_CAP = b.comment("The armour field is the sum of the worn pieces (Pull +, Push -), capped to this size either way",
                        "(a Meteoric piece counts 1.0, so 2.0 = two pieces in the same mode).")
                .defineInRange("magnetArmourFieldCap", 2.0D, 0.25D, 8.0D);
        MAGNET_AFFECTS_MOBS = b.comment("Weapon hits and the armour field move metallic mobs (iron golems, mobs wearing or holding metal).")
                .define("magnetAffectsMobs", true);
        MAGNET_AFFECTS_PLAYERS = b.comment("Weapon hits and the armour field also move other players wearing or holding metal.",
                        "Only when the server has PvP on and the players are not on the same team.")
                .define("magnetAffectsPlayers", false);
        MAGNET_LIGHTNING_IN_STORM = b.comment("In a thunderstorm, a player under open sky with two or more armour pieces in Pull may be struck by lightning.",
                        "Note: that lightning can also charge creepers or change mobs nearby, like any lightning.")
                .define("magnetLightningInStorm", false);
        MAGNET_LIGHTNING_ONE_IN = b.comment("Lightning chance: 1 in this many per armour update (every 4 ticks), so 12000 is about once per 40 minutes of storm.")
                .defineInRange("magnetLightningOneIn", 12000, 100, 1000000);
        MAGNET_PULSE_PARTICLES = b.comment("Show the pulse rings around players whose magnet gear is on (hand rings for tools, chest rings for armour).",
                        "Also read on each client from its own config file (each player can turn it off; the 'minimal' particle setting hides them too).")
                .define("magnetPulseParticles", true);
        b.comment("The Meteoric Magnet block (placed; Off / Pull / Push by right-click, off with a redstone signal).").push("block");
        MAGNET_BLOCK_ENABLED = b.comment("The Meteoric Magnet block works (it also needs magnetismEnabled).")
                .define("magnetBlockEnabled", true);
        MAGNET_BLOCK_RANGE = b.comment("Blocks: field radius of the Meteoric Magnet block. Larger than the armour field on purpose: the block is a fixed installation.")
                .defineInRange("magnetBlockRange", 8.0D, 1.0D, 16.0D);
        MAGNET_BLOCK_STRENGTH = b.comment("Field size of the block (1.0 = one Meteoric armour piece). Never more than magnetArmourFieldCap (checked when read).")
                .defineInRange("magnetBlockStrength", 1.0D, 0.25D, 2.0D);
        MAGNET_BLOCK_AFFECTS_MOBS = b.comment("The block moves metal-clad mobs (it also needs magnetAffectsMobs). Bosses, pets and mounts are never moved.")
                .define("magnetBlockAffectsMobs", true);
        MAGNET_BLOCK_AFFECTS_PLAYERS = b.comment("The block moves players wearing or holding metal. Also needs magnetAffectsPlayers and server PvP.")
                .define("magnetBlockAffectsPlayers", false);
        MAGNET_BLOCK_PLAYER_RANGE = b.comment("The block only works while a non-spectator player is within this many blocks (no unattended magnets).")
                .defineInRange("magnetBlockPlayerRange", 32, 8, 128);
        MAGNET_BLOCK_SERVER_BUDGET = b.comment("Lag guard: the most entities all Meteoric Magnet blocks together may move per server tick.")
                .defineInRange("magnetBlockServerBudget", 256, 16, 4096);
        MAGNET_BLOCK_MOB_HOLD_TICKS = b.comment("A mob moved continuously by a block for about this many ticks is left alone for half as long (no pinning).")
                .defineInRange("magnetBlockMobHoldTicks", 200, 20, 6000);
        MAGNET_BLOCK_METEOR_ENABLED = b.comment("A block left on (Pull or Push, no redstone signal) for magnetBlockMeteorChargeTicks charges up and bends meteor paths:",
                        "Pull draws more meteors and steers them onto itself, Push makes meteors about to land nearby rebound softly and land further out.")
                .define("magnetBlockMeteorEnabled", true);
        MAGNET_BLOCK_METEOR_CHARGE_TICKS = b.comment("Ticks of continuous Pull or Push (no redstone signal, a player within magnetBlockPlayerRange) before the block affects meteors.",
                        "Switching the mode, a redstone signal or breaking the block starts the count again. 6000 = 5 minutes.")
                .defineInRange("magnetBlockMeteorChargeTicks", 6000, 200, 72000);
        MAGNET_BLOCK_PULL_METEOR_RANGE = b.comment("Blocks: horizontal radius in which a charged Pull block steers falling meteors onto itself.")
                .defineInRange("magnetBlockPullMeteorRange", 96, 16, 192);
        MAGNET_BLOCK_PULL_METEOR_RATE = b.comment("Extra meteor rolls per tick for each charged Pull block, at Oh My Meteors' own spawn chance (1.0 = about twice the meteors nearby, 0 = none).")
                .defineInRange("magnetBlockPullMeteorRate", 1.0D, 0.0D, 4.0D);
        MAGNET_BLOCK_PULL_METEOR_ACCURACY = b.comment("Blocks: meteors steered by a charged Pull block land within this distance of it.")
                .defineInRange("magnetBlockPullMeteorAccuracy", 6, 1, 16);
        MAGNET_BLOCK_PULL_METEOR_MIN_GAP = b.comment("Ticks: fewest ticks between two extra meteors called down by the same Pull block.")
                .defineInRange("magnetBlockPullMeteorMinGap", 600, 20, 72000);
        MAGNET_BLOCK_PUSH_METEOR_RADIUS = b.comment("Blocks: a meteor about to land within this distance of a charged Push block rebounds softly and lands outside it.")
                .defineInRange("magnetBlockPushMeteorRadius", 48, 8, 128);
        b.pop();
        b.pop();

        b.comment("Abilities of the Veyrite gear (green and purple, alien radiation). Each part can be turned off on its own.",
                        "JEI info pages (with JEI installed) are written from each client's own copy of this section, on world join.")
                .push("veyriteGear");
        b.comment("Veyrite pickaxe, axe, shovel and hoe: Decay Resonance.").push("tools");
        VEYRITE_TOOL_ABILITIES = b.comment("Sneak + right-click two corners to mark a zone whose blocks slowly decay and drop to you; mining the same block",
                        "type in a row builds speed (resonance). Also read on each client from its own config file (tooltips, JEI page).")
                .define("veyriteToolAbilities", true);
        DECAY_MAX_BLOCKS = b.comment("Largest decay zone, counted as the whole box between the two corners (4 x 4 x 4 = 64). A bigger box is refused.")
                .defineInRange("decayMaxBlocks", 64, 1, 256);
        DECAY_BASE_TICKS = b.comment("Ticks one stone-hard block takes to decay (20 ticks = 1 second). Harder blocks take longer (up to 4x), softer ones",
                        "down to half; bigger zones are slower per block (see decaySizeSlowdown) and resonance speeds it up.")
                .defineInRange("decayBaseTicks", 40, 5, 1200);
        DECAY_SIZE_SLOWDOWN = b.comment("Blocks: each block of decay takes (1 + selected blocks / this) times longer, so big zones are slower per block.")
                .defineInRange("decaySizeSlowdown", 32, 1, 1024);
        DECAY_CONCURRENT = b.comment("How many blocks of one zone decay at the same time.")
                .defineInRange("decayConcurrent", 2, 1, 8);
        DECAY_CLOUD_DELAY_TICKS = b.comment("Ticks after a block decays before its small poison cloud appears.")
                .defineInRange("decayCloudDelayTicks", 10, 0, 200);
        DECAY_MAX_CLOUDS_PER_ZONE = b.comment("Most small poison clouds one zone has at the same time. 0 = no clouds.")
                .defineInRange("decayMaxCloudsPerZone", 3, 0, 16);
        DECAY_MAX_OWNER_DISTANCE = b.comment("Blocks: a zone pauses while its owner is further than this from its centre, and goes on when they come back.")
                .defineInRange("decayMaxOwnerDistance", 24, 4, 128);
        DECAY_MAX_ZONES_PER_LEVEL = b.comment("Lag guard: most decay zones alive in one dimension at the same time.")
                .defineInRange("decayMaxZonesPerLevel", 64, 1, 1024);
        DECAY_MAX_ZONES_PER_PLAYER = b.comment("Most decay zones one player runs at the same time (each tool runs at most one).")
                .defineInRange("decayMaxZonesPerPlayer", 2, 1, 16);
        DECAY_CORNER_TIMEOUT_TICKS = b.comment("Ticks the first corner waits for the second click before it is forgotten (600 = 30 seconds).")
                .defineInRange("decayCornerTimeoutTicks", 600, 20, 12000);
        DECAY_PAUSED_TIMEOUT_TICKS = b.comment("Total ticks a decay zone may stay paused (owner too far, or a chunk not loaded) before it stops (6000 = 5 minutes).",
                        "The time adds up over every pause of the zone. 0 = a zone waits for ever.")
                .defineInRange("decayPausedTimeoutTicks", 6000, 0, 72000);
        RESONANCE_MAX_STREAK = b.comment("Resonance: breaking the same block type in a row (by hand with a Veyrite tool, or in a zone) builds a streak up to",
                        "this. 0 = no resonance.")
                .defineInRange("resonanceMaxStreak", 10, 0, 50);
        RESONANCE_PER_STEP = b.comment("Resonance speed bonus per streak step (0.08 = +8% mining and decay speed per step, on the streak's block type only).")
                .defineInRange("resonancePerStep", 0.08D, 0.0D, 0.5D);
        RESONANCE_IDLE_TICKS = b.comment("Ticks without a same-type break before the streak is lost (200 = 10 seconds).")
                .defineInRange("resonanceIdleTicks", 200, 20, 6000);
        DECAY_PARTICLES_PER_SECOND = b.comment("Veyrite tears dripping from each decaying zone per second (only its owner sees the zone outline and the tears).",
                        "0 = none. Also read on each client from its own config file.")
                .defineInRange("decayParticlesPerSecond", 4, 0, 40);
        b.pop();
        b.comment("Veyrite sword and axe: Radiant Wound and Mutagen.").push("weapons");
        VEYRITE_WEAPON_ABILITIES = b.comment("Hits stack radiation on the target and may add a random debuff; a target that dies irradiated leaves a poison cloud.",
                        "Also read on each client from its own config file (tooltips, JEI page).")
                .define("veyriteWeaponAbilities", true);
        RADIATION_MAX_STACKS = b.comment("Radiation stacks one target can carry. Each full-strength melee hit (attack bar 90% or more for players) adds one.")
                .defineInRange("radiationMaxStacks", 5, 1, 20);
        RADIATION_DECAY_TICKS = b.comment("Ticks without a Veyrite hit before a target's radiation is gone (200 = 10 seconds). Every hit restarts it.")
                .defineInRange("radiationDecayTicks", 200, 20, 6000);
        MUTAGEN_BASE_CHANCE = b.comment("Mutagen: base chance (0.0 - 1.0) that a hit adds one random debuff (Slowness, Weakness, Nausea, Hunger; mobs",
                        "get Slowness or Weakness only). The chance is mutagenBaseChance + mutagenPerStack x stacks after the hit, at most 1.")
                .defineInRange("mutagenBaseChance", 0.10D, 0.0D, 1.0D);
        MUTAGEN_PER_STACK = b.comment("Mutagen: extra debuff chance per radiation stack (0.08 = +8% per stack).")
                .defineInRange("mutagenPerStack", 0.08D, 0.0D, 1.0D);
        IRRADIATED_DEATH_CLOUD = b.comment("A target that dies while irradiated bursts green and leaves a lingering poison cloud (radius 2, 5 seconds,",
                        "Poison I). The cloud starts after 1 second, so the killer can step back; the full Veyrite set is immune.")
                .define("irradiatedDeathCloud", true);
        IRRADIATED_DEATH_SPACING = b.comment("Lag guard for mob farms (blocks): no burst and no cloud within this distance of another irradiated death",
                        "burst younger than irradiatedDeathCooldownTicks.")
                .defineInRange("irradiatedDeathSpacing", 4.0D, 0.0D, 64.0D);
        IRRADIATED_DEATH_COOLDOWN_TICKS = b.comment("Lag guard for mob farms (ticks): see irradiatedDeathSpacing. 0 = no guard.")
                .defineInRange("irradiatedDeathCooldownTicks", 40, 0, 1200);
        b.pop();
        b.comment("Veyrite armour: Radiation Shell.").push("armour");
        VEYRITE_ARMOUR_ABILITIES = b.comment("After a few hits from the same attacker, its melee hits may poison it; the full set also makes the wearer immune to poison.",
                        "Also read on each client from its own config file (tooltips, JEI page).")
                .define("veyriteArmourAbilities", true);
        RADIATION_SHELL_THRESHOLD_FEW = b.comment("Melee hits from one attacker that only build the shell's charge while 1 or 2 Veyrite pieces are worn.",
                        "From the next hit on, that attacker's hits can poison it.")
                .defineInRange("radiationShellThresholdFew", 3, 0, 20);
        RADIATION_SHELL_THRESHOLD_MANY = b.comment("The same, while 3 or 4 Veyrite pieces are worn.")
                .defineInRange("radiationShellThresholdMany", 2, 0, 20);
        RADIATION_SHELL_CHANCE_PER_WEIGHT = b.comment("Chance per point of shell strength that a charged attacker's hit poisons it (0.12 = 12%). Shell strength =",
                        "sum of the piece weights x (1 + radiationShellExtraPieceBonus x (pieces - 1)). Poison II from strength 4; the",
                        "poison lasts 40 + 15 x strength ticks. Undead, spiders and other poison-immune attackers are not affected.")
                .defineInRange("radiationShellChancePerWeight", 0.12D, 0.0D, 1.0D);
        RADIATION_SHELL_FULL_SET_MULTIPLIER = b.comment("With all four Veyrite pieces, the shell's chance and poison duration are multiplied by this.")
                .defineInRange("radiationShellFullSetMultiplier", 1.5D, 1.0D, 4.0D);
        RADIATION_SHELL_PIECE_WEIGHT = b.comment("Shell weight of a Veyrite helmet, leggings or boots.")
                .defineInRange("radiationShellPieceWeight", 1.0D, 0.0D, 4.0D);
        RADIATION_SHELL_CHEST_WEIGHT = b.comment("Shell weight of a Veyrite chestplate.")
                .defineInRange("radiationShellChestWeight", 1.5D, 0.0D, 4.0D);
        RADIATION_SHELL_EXTRA_PIECE_BONUS = b.comment("Each Veyrite piece after the first makes the whole shell this much stronger (0.15 = +15% per extra piece).")
                .defineInRange("radiationShellExtraPieceBonus", 0.15D, 0.0D, 1.0D);
        RADIATION_SHELL_CHARGE_TICKS = b.comment("Ticks an attacker's shell charge lasts after its last hit on the wearer (200 = 10 seconds).")
                .defineInRange("radiationShellChargeTicks", 200, 20, 6000);
        VEYRITE_FULL_SET_POISON_IMMUNITY = b.comment("The full Veyrite set makes the wearer immune to Poison (charged Veyrite floors, potions, poison clouds).",
                        "Only Poison: Wither and Instant Damage still work. veyriteArmourAbilities must also be on.",
                        "Also read on each client from its own config file (armour tooltip, JEI page).")
                .define("veyriteFullSetPoisonImmunity", true);
        b.pop();
        b.pop();

        b.comment("Patches for bugs in Oh My, Meteors! 1.5.0. Each one can be turned off on its own. The active ones are listed in the log at server start.")
                .push("ommFixes");
        FIX_BASIC_LASER_RADIUS = b.comment("The Basic Meteor Laser uses its configured area radius (OMM basic_laser_area_radius, default 32) instead of its height (default 64).",
                        "Note: at OMM defaults this halves the real coverage of the basic laser, to what the OMM config says it is.")
                .define("fixBasicLaserRadius", true);
        FIX_SPECIAL_ONLY_HANG = b.comment("Stops the server hanging when a meteor size class only has special structures (an endless re-roll loop in OMM).")
                .define("fixSpecialOnlyHang", true);
        FIX_ENTITY_HIT_CLAIM_CHECK = b.comment("A meteor that hits an entity is removed only inside protected claims (Flan / YAWP), not outside them (OMM has the check the wrong way round).",
                        "Only matters with OMM explode_on_entity_collision=true.")
                .define("fixEntityHitClaimCheck", true);
        FIX_STALE_STRUCTURE_LIST = b.comment("Clears the cached OMM meteor structure list when a server stops, so opening another world does not reuse the old world's list.")
                .define("fixStaleStructureList", true);
        FIX_THIN_TERRAIN = b.comment("A meteor that passes through ground thinner than its dig-in depth (superflat, End islands, thin cave roofs) explodes at its first contact point instead of falling into the void.",
                        "Also removes a meteor that never hit anything once it is 64 blocks below the world.")
                .define("fixThinTerrain", true);
        FIX_STRUCTURE_DEPTH = b.comment("Oh My, Meteors! blasts its crater first and then builds its structure on the crater FLOOR, so a big meteor leaves a deep hole with the structure at the bottom.",
                        "On: the blast is capped to a shallow bowl like this add-on's own meteors (structureMaxDepth deep at most), so the structure sits on or at the original surface.",
                        "Off: vanilla Oh My, Meteors! (deep crater). Applies to plain meteors, showers and scatter meteors; this add-on's own variants and Building Bridges' Sky Stone meteors are not changed.")
                .define("fixStructureDepth", true);
        FIX_EXPOSE_CLUSTER = b.comment("After Oh My, Meteors! has built its structure (the meteor cluster), digs a crater bowl down to the top of the cluster so it sits exposed in a visible crater.",
                        "OMM's blast alone leaves patchy holes and, with fixStructureDepth, a shallow floor, so the cluster could end up buried with no crater above it. Only blocks that are not protected by a claim,",
                        "not bedrock-hard and not fluids are removed, and the cluster itself is never touched. When no cluster is found a plain crater is carved at the impact instead. Applies to the same meteors as fixStructureDepth.")
                .define("exposeCluster", true);
        EXPOSE_LOG = b.comment("exposeCluster: write one INFO line per Oh My, Meteors! impact (size, position, ground, cluster found or not and its top, bowl size, blocks carved) so a wrong-looking crater can be explained from the server log.")
                .define("exposeLog", true);
        STRUCTURE_MAX_DEPTH = b.comment("fixStructureDepth: deepest the crater bowl may be at its centre, in blocks below the original ground (2 and up; the bowl is also at most a quarter of the meteor size, rounded up).")
                .defineInRange("structureMaxDepth", 4, 2, 12);
        b.pop();

        b.comment("Komit Kitty showers: a very rare swarm of small, fast Veyrite-looking meteors that tunnel in and leave kitty capsules. Meteor lasers can shoot them down.")
                .push("komitKitty");
        KITTY_ENABLED = b.comment("Allow Komit Kitty showers (natural and the /ohnomoremeteors shower command). Off ends a running shower.")
                .define("enabled", true);
        KITTY_NATURAL_CHANCE = b.comment("Chance (0.0 - 1.0) that a natural Oh My, Meteors! meteor becomes a Komit Kitty shower instead. 0 = only the command starts one.")
                .defineInRange("naturalChance", 0.01D, 0.0D, 1.0D);
        KITTY_COOLDOWN_TICKS = b.comment("Ticks after a shower ends (per dimension) before another can start naturally (12000 = 10 minutes). Stops meteor bursts chaining showers.")
                .defineInRange("showerCooldownTicks", 12000, 0, 1728000);
        KITTY_EARLY_WARNING_TICKS = b.comment("Ticks between the EARLY warning (chat + warning sound, the sky starts to shift) and the first kitty, so players can prepare (8400 = 7 minutes).",
                        "0 = no early warning, only the final one.")
                .defineInRange("earlyWarningTicks", 8400, 0, 72000);
        KITTY_WARNING_TICKS = b.comment("Ticks between the FINAL warning (chat + arrival sound; the sky shift is at full strength from here) and the first kitty (200 = 10 seconds).")
                .defineInRange("warningTicks", 200, 0, 1200);
        KITTY_BROADCAST_SOUNDS = b.comment("Players near the shower hear the warning sound at the early warning and a different arrival sound at the final warning, from the shower's direction.")
                .define("broadcastSounds", true);
        KITTY_BROADCAST_VOLUME = b.comment("Volume of the incoming (final warning) and landing sounds (0.0 - 1.0).")
                .defineInRange("broadcastVolume", 1.0D, 0.0D, 1.0D);
        KITTY_EARLY_WARNING_VOLUME = b.comment("Volume of the first (early) warning sound (0.0 - 1.0). Kept low: it is a distant heads-up.")
                .defineInRange("earlyWarningVolume", 0.35D, 0.0D, 1.0D);
        KITTY_SKY_SHIFT = b.comment("The sky (and fog) of players near the shower shifts colour gradually from the early warning, is at full strength from the final warning, and fades back when the shower is over.",
                        "Its colour is the KOMIT_KITTY entry of [skyGlow] colours.")
                .define("skyShift", true);
        KITTY_SKY_STRENGTH = b.comment("How far the sky shifts toward the tint at full strength (0 = not at all, 1 = fully). Kept slight by default.")
                .defineInRange("skyStrength", 0.35D, 0.0D, 1.0D);
        KITTY_MESSAGE_RADIUS = b.comment("Chunks: players in the shower's dimension whose chunk is within this many chunks of the shower centre's chunk",
                        "(square radius, like view distance) hear the warning sounds and get the warning and end messages.")
                .defineInRange("warningChunkRadius", 16, 1, 256);
        KITTY_ANNOUNCE_END = b.comment("Send a short 'the shower is over' chat message with the shot and landed counts.")
                .define("announceEnd", true);
        KITTY_MIN_COUNT = b.comment("Fewest kitties in one shower. If higher than maxKitties the two are swapped.")
                .defineInRange("minKitties", 40, 1, 200);
        KITTY_MAX_COUNT = b.comment("Most kitties in one shower.")
                .defineInRange("maxKitties", 70, 1, 200);
        KITTY_DURATION_TICKS = b.comment("Ticks over which the drops are spread after the warning (400 = 20 seconds).")
                .defineInRange("durationTicks", 400, 20, 6000);
        KITTY_MAX_ALIVE = b.comment("Most kitties falling at the same time. A drop held back by this cap waits, nothing is lost.")
                .defineInRange("maxAlive", 18, 1, 64);
        KITTY_MAX_DROPS_PER_TICK = b.comment("Most kitties that can be spawned in one tick.")
                .defineInRange("maxDropsPerTick", 2, 1, 8);
        KITTY_SPREAD_RADIUS = b.comment("Radius in blocks of the disk the kitties land in, around the shower centre. Falling Meteors used +/-64.")
                .defineInRange("spreadRadius", 40, 0, 128);
        KITTY_BASIC_LASER_RADIUS = b.comment("Half-width in blocks of the square a Basic Meteor Laser guards against kitties only. The laser always reaches at least its normal Oh My, Meteors! radius.")
                .defineInRange("basicLaserKittyRadius", 64, 0, 192);
        KITTY_ADVANCED_LASER_RADIUS = b.comment("Half-width in blocks of the square an Advanced Meteor Laser guards against kitties only. With 80 and spreadRadius 40, a whole shower centred within 40 blocks of the laser is covered. Never less than the normal radius.")
                .defineInRange("advancedLaserKittyRadius", 80, 0, 192);
        KITTY_SIZE_MIN = b.comment("Smallest kitty meteor size (1 - 3). Kitties are always small: sizes above 3 are never used.")
                .defineInRange("sizeMin", 1, 1, 3);
        KITTY_SIZE_MAX = b.comment("Largest kitty meteor size (1 - 3).")
                .defineInRange("sizeMax", 2, 1, 3);
        KITTY_START_SPEED = b.comment("Speed (blocks per tick) a kitty starts with, pointing at its landing spot.")
                .defineInRange("startSpeed", 2.0D, 0.5D, 6.0D);
        KITTY_ACCELERATION = b.comment("Speed a kitty gains every tick (Oh My, Meteors! accelerationPower is normally 0.1, so kitties fall faster).")
                .defineInRange("acceleration", 0.25D, 0.0D, 0.5D);
        KITTY_MAX_ENTRY_ANGLE = b.comment("Most degrees a kitty's fall can lean away from straight down.")
                .defineInRange("maxEntryAngle", 15.0D, 0.0D, 45.0D);
        KITTY_BLAST_POWER = b.comment("Explosion power of a landing kitty (4.0 = TNT). Entity damage and visuals follow this.")
                .defineInRange("blastPower", 4.0D, 0.0D, 8.0D);
        KITTY_BLAST_FIRE = b.comment("A landing kitty can leave a few fires around the blast.")
                .define("blastFire", true);
        KITTY_BLAST_FIRE_CHANCE = b.comment("Chance for each blown cell to catch fire (air with solid ground below). Vanilla fire explosions use about 0.33.")
                .defineInRange("blastFireChance", 0.1D, 0.0D, 1.0D);
        KITTY_BLAST_DROP_SHARE = b.comment("Share of the item drops a kitty blast would normally leave that are kept (1.0 = all, like TNT with the blockExplosionDropDecay rule).",
                        "A shower is dozens of blasts; fewer loose items keeps the entity count, and the lag, down. The capsule is the reward.")
                .defineInRange("blastDropShare", 0.35D, 0.0D, 1.0D);
        KITTY_BLAST_BLOCK_DAMAGE_SCALE = b.comment("Share of the blocks a plain TNT blast would break that a kitty blast breaks. The blast size and entity damage stay TNT.",
                        "1.0 = plain TNT, 0.6 = about 60% of the blocks, 0.2 = about 60% of TNT's radius, 0 = no block damage.")
                .defineInRange("blockDamageScale", 0.6D, 0.0D, 1.0D);
        KITTY_TUNNEL_BUDGET = b.comment("Hardness budget for the tunnel a kitty digs before it blasts. Each solid block costs its hardness + tunnelCostBase.")
                .defineInRange("tunnelBudget", 8.8D, 0.0D, 64.0D);
        KITTY_TUNNEL_COST_BASE = b.comment("Extra cost added to every solid block the tunnel digs, on top of its hardness.")
                .defineInRange("tunnelCostBase", 0.65D, 0.0D, 10.0D);
        KITTY_TUNNEL_FLUID_COST = b.comment("Budget a water or lava cell costs the kitty (it slows it a little). The fluid is not removed.")
                .defineInRange("tunnelFluidCost", 0.5D, 0.0D, 10.0D);
        KITTY_TUNNEL_BORE_RADIUS = b.comment("Radius of the channel the kitty smashes along its path, around each tunnel block (1.25 = a 3-wide channel without corners, 0 = a 1-block hole).",
                        "Only blocks the tunnel could dig are broken; the budget is paid for the centre line only.")
                .defineInRange("tunnelBoreRadius", 1.25D, 0.0D, 2.5D);
        KITTY_TUNNEL_MAX_LENGTH = b.comment("Most blocks (cells) the tunnel can dig below the surface, whatever the budget.")
                .defineInRange("tunnelMaxLength", 16, 0, 32);
        KITTY_TUNNEL_COST_OVERRIDES = b.comment("Hardness the tunnel uses instead of the real one, as 'block_id=value' or '#tag=value'. Default: terracotta counts as 3.0 (deepslate-hard).")
                .defineListAllowEmpty(java.util.List.of("tunnelCostOverrides"),
                        () -> java.util.List.of("#minecraft:terracotta=3.0"),
                        o -> o instanceof String);
        KITTY_CAPSULE_ENABLED = b.comment("A landed kitty builds a small capsule (one air cell, an inner shell and a Veyrite outer shell) at the end of its tunnel.")
                .define("capsuleEnabled", true);
        KITTY_CAPSULE_OUTER_SHELL = b.comment("Wrap the 3x3x3 capsule in a further 5x5x5 layer of Veyrite crater filler (off by default: the capsule is a small 3x3x3 cluster).")
                .define("capsuleOuterShell", false);
        KITTY_CAPSULE_MIN_VEYRITE = b.comment("Fewest Veyrite blocks in the capsule's 3x3x3 shell. They go on the 6 cells touching the cat first; those cells are otherwise crying obsidian, the other 20 crying obsidian or tektite.")
                .defineInRange("capsuleMinVeyrite", 4, 0, 26);
        KITTY_CAPSULE_MAX_VEYRITE = b.comment("Most Veyrite blocks in the capsule's inner shell.")
                .defineInRange("capsuleMaxVeyrite", 6, 0, 26);
        KITTY_CAT_CHANCE = b.comment("Chance that a capsule holds an Oh My, Meteors! Meteor Cat (0 = never, 1 = always). Otherwise the capsule is empty.")
                .defineInRange("catChance", 0.5D, 0.0D, 1.0D);
        KITTY_MAX_CATS_PER_SHOWER = b.comment("Most cats one shower can leave.")
                .defineInRange("maxCatsPerShower", 24, 0, 200);
        KITTY_CAT_DESPAWN_TICKS = b.comment("An untamed, unnamed capsule cat despawns after this many ticks with no player nearby (12000 = 10 minutes, 0 = never). Tamed cats never despawn.")
                .defineInRange("catDespawnTicks", 12000, 0, 1728000);
        KITTY_CAT_PLAYER_RANGE = b.comment("A player within this many blocks keeps a capsule cat from despawning.")
                .defineInRange("catPlayerRange", 32, 8, 128);
        KITTY_LASERS_ENABLED = b.comment("Oh My, Meteors! meteor lasers can shoot Komit Kitties down.")
                .define("lasersStopKitties", true);
        KITTY_BASIC_LASER_PASS = b.comment("Chance that a kitty landing inside a Basic Meteor Laser's area gets past that laser.",
                        "Rolled bit by bit as the kitty falls through the laser's band, with a last roll at impact. 0.10 = 10% get through.")
                .defineInRange("basicLaserPassChance", 0.10D, 0.0D, 1.0D);
        KITTY_ADVANCED_LASER_PASS = b.comment("Same for the Advanced Meteor Laser. 0.0 = it stops every kitty landing inside its area.")
                .defineInRange("advancedLaserPassChance", 0.0D, 0.0D, 1.0D);
        KITTY_LASER_MIN_ALTITUDE = b.comment("A laser only shoots kitties at least this many blocks above itself, so the shots are seen in the sky.")
                .defineInRange("laserMinAltitude", 16, 0, 64);
        KITTY_LASER_REFRESH_TICKS = b.comment("Ticks between looks for lasers in the loaded chunks around a shower (100 = 5 seconds).")
                .defineInRange("laserRefreshTicks", 100, 20, 1200);
        KITTY_MAX_BEAMS_PER_TICK = b.comment("Most laser beams drawn per tick. More shots still pop, they just skip the beam.")
                .defineInRange("maxBeamsPerTick", 4, 0, 32);
        KITTY_LASER_SOUND_INTERVAL = b.comment("A laser plays its shot sound at most once per this many ticks.")
                .defineInRange("laserSoundIntervalTicks", 4, 1, 40);
        KITTY_TRAIL_RANGE = b.comment("Only players within this many blocks see a kitty's trail and laser shots.")
                .defineInRange("trailRange", 160, 16, 512);
        b.pop();

        b.comment("The add-on's own sky glow: falling meteors tint the sky by their look, and the Komit Kitty omen shifts it before a shower.",
                        "It replaces Oh My, Meteors!' skyglow, which flashes much harder.")
                .push("skyGlow");
        SKY_GLOW_ENABLED = b.comment("Falling meteors near you tint the sky in their own colour.")
                .define("enabled", true);
        SKY_GLOW_REPLACE_OMM = b.comment("Switch Oh My, Meteors!' own skyglow off while this one is on (in memory only; its config file is not changed).")
                .define("replaceOmmSkyGlow", true);
        SKY_GLOW_STRENGTH = b.comment("Peak strength of a meteor's glow, right under it (0 - 1). It falls off smoothly with distance.")
                .defineInRange("strength", 0.3D, 0.0D, 1.0D);
        SKY_GLOW_COLOURS = b.comment("Glow colour per kind, as 'KIND=#RRGGBB'. Kinds: PLAIN, CINDRITE, RIMERITE, VEYRITE, KOMIT_KITTY.")
                .defineListAllowEmpty(java.util.List.of("colours"),
                        () -> java.util.List.of("PLAIN=#E8A04A", "CINDRITE=#D9502E", "RIMERITE=#8CC4EE", "VEYRITE=#3CC8A0", "KOMIT_KITTY=#4A3F66"),
                        o -> o instanceof String);
        b.pop();

        b.comment("Other mods' meteor variants: a mod that claims Oh My, Meteors! meteors can register its own look",
                        "(body texture, fall particles, trail, sky glow, distant sound) for this mod to draw.")
                .push("foreignVariants");
        FOREIGN_LOOKS_ENABLED = b.comment("Show the looks other mods register for their meteors. Off = their meteors look plain.",
                        "Their fall speed stays theirs either way.")
                .define("showLooks", true);
        b.pop();

        b.comment("Other mods' blocks in the crater filler: a mod can add blocks to the tags ohnomoremeteors:crater_extras/<variant>",
                        "(shipped empty). Only stone fillers (blackstone, basalt, smooth basalt, rime-worn stone, tektite, deepslate, cobbled deepslate, tuff)",
                        "are replaced, never ice, snow or crying obsidian. With an empty tag nothing changes.")
                .push("craterExtras");
        CRATER_EXTRAS_CINDRITE_CHANCE = b.comment("Chance that a Cindrite crater's stone filler block becomes a crater_extras/cindrite block.")
                .defineInRange("cindriteChance", 0.08D, 0.0D, 1.0D);
        CRATER_EXTRAS_RIMERITE_CHANCE = b.comment("Chance that a Rimerite crater's stone filler block becomes a crater_extras/rimerite block.")
                .defineInRange("rimeriteChance", 0.08D, 0.0D, 1.0D);
        CRATER_EXTRAS_VEYRITE_CHANCE = b.comment("Chance that a Veyrite crater's (or Komit Kitty capsule's) stone filler block becomes a crater_extras/veyrite block.")
                .defineInRange("veyriteChance", 0.08D, 0.0D, 1.0D);
        b.pop();

        b.comment("What happens when a fire, ice or space meteor (or a Building Bridges Sky Stone meteor) lands in water or lava, or on ice over them.",
                        "The meteor shatters an ice disc as big as itself and keeps falling; the water, lava and ice it passes through slow it.",
                        "A meteor slowed below destructionThreshold does no destruction and only settles its cluster on the floor.")
                .push("fluidLandings");
        FL_ENABLED = b.comment("Master switch. Off = the old behaviour (a submerged impact is left to Oh My, Meteors!).")
                .define("enabled", true);
        FL_WATER_SLOW = b.comment("Speed lost per block of water the meteor falls through (a meteor starts at about 0.84 - 1.22).",
                        "Default: an average meteor stops doing destruction after about 24 blocks of open water (user ruling 2026-11-21).")
                .defineInRange("waterSlowPerBlock", 0.027D, 0.0D, 1.0D);
        FL_LAVA_SLOW = b.comment("Speed lost per block of lava the meteor falls through (same as water by default: lava behaves like water).")
                .defineInRange("lavaSlowPerBlock", 0.027D, 0.0D, 1.0D);
        FL_ICE_SLOW = b.comment("Speed lost per layer of ice the meteor shatters on the way down.",
                        "Default: under a one-layer ice cover an average meteor stops doing destruction after about 16 blocks of water.")
                .defineInRange("iceSlowPerLayer", 0.23D, 0.0D, 1.0D);
        FL_THRESHOLD = b.comment("Speed left at the floor below which the meteor does no destruction at all (it only places its cluster).",
                        "At or above it the meteor makes a blast at the floor, weaker the slower it is.")
                .defineInRange("destructionThreshold", 0.35D, 0.0D, 2.0D);
        FL_ICE_SHATTER_SCALE = b.comment("Radius of the shattered ice disc = meteor size / 2 times this.")
                .defineInRange("iceShatterRadiusScale", 1.0D, 0.25D, 4.0D);
        FL_ICE_MAX_THICKNESS = b.comment("Most ice layers shattered above or below the entry layer (a thicker ice sheet over water is left to the normal impact).")
                .defineInRange("iceMaxThickness", 6, 1, 16);
        FL_MAX_SCAN = b.comment("Most blocks scanned up or down a fluid column when working out a landing.")
                .defineInRange("maxScan", 64, 8, 256);
        FL_WET_FLUID_RESISTANCE = b.comment("Blast resistance of water and lava cells in a wet blast (0 = the blast reaches the floor through the fluid). The fluid itself is never removed.")
                .defineInRange("wetFluidResistance", 0.0D, 0.0D, 100.0D);
        FL_FILL_EXPOSED_FLUID = b.comment("A crater whose blast hole opens onto water or lava (a lake edge, a lava crust) also fills those fluid cells with its cluster, so the cluster keeps its shape.",
                        "This is the one setting that also changes some dry-land craters.")
                .define("fillExposedFluid", true);
        b.pop();

        SPEC = b.build();
    }

    private Config() {
    }
}
