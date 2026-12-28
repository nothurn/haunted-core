package com.horrortricks.hauntedcore;

import com.mojang.logging.LogUtils;
import java.util.ArrayList;
import java.util.List;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.ModConfigSpec.BooleanValue;
import net.neoforged.neoforge.common.ModConfigSpec.Builder;
import net.neoforged.neoforge.common.ModConfigSpec.ConfigValue;
import net.neoforged.neoforge.common.ModConfigSpec.DoubleValue;
import net.neoforged.neoforge.common.ModConfigSpec.IntValue;

public final class HauntedCoreConfig {
   private static final Builder BUILDER = new Builder();

   public static final IntValue CONFIG_SCHEMA_VERSION = BUILDER.comment(
         "Internal config schema version for one-time safe default migrations (do not lower)."
      )
      .defineInRange("configSchemaVersion", 1, 1, 100);

   public static final BooleanValue MASTER_ENABLED = BUILDER.comment(
         new String[]{
            "Master kill switch for the whole HorrorTricks family's shared behavior (fake presence,",
            "family-wide event spacing). Individual mods still have their own enabled switch too - this",
            "one gates the shared core underneath all of them."
         }
      )
      .define("masterEnabled", true);

   public static final DoubleValue GLOBAL_INTENSITY = BUILDER.comment(
         new String[]{
            "Multiplier consumer mods read to scale their own event frequency up or down.",
            "1.0 is unchanged, 0.0 pauses automatic frequency-based events, 2.0 doubles them.",
            "Each consumer mod applies this via HauntedCoreConfig.scaleIntervalTicks / getGlobalIntensity."
         }
      )
      .defineInRange("globalIntensity", 1.0, 0.0, 2.0);

   public static final IntValue GLOBAL_COOLDOWN_SECONDS = BUILDER.comment(
         new String[]{
            "Minimum seconds between two events of the mods that share this timer: Uninvited and Haunted Chat.",
            "Default is 45. The other Haunted mods only use their own intervals."
         }
      )
      .defineInRange("globalCooldownSeconds", 45, 0, Integer.MAX_VALUE);

   public static final IntValue MIN_PRESENCE_DURATION_TICKS = BUILDER.comment(
         new String[]{
            "Minimum ticks (20 ticks/second) the shared fake player identity stays \"present\" once a",
            "presence window begins. Default of 12000 is 10 minutes."
         }
      )
      .defineInRange("minPresenceDurationTicks", 12000, 20, Integer.MAX_VALUE);

   public static final IntValue MAX_PRESENCE_DURATION_TICKS = BUILDER.comment(
         new String[]{
            "Maximum ticks (20 ticks/second) the shared fake player identity stays \"present\" once a",
            "presence window begins. Default of 48000 is 40 minutes."
         }
      )
      .defineInRange("maxPresenceDurationTicks", 48000, 20, Integer.MAX_VALUE);

   public static final ConfigValue<List<? extends String>> CUSTOM_FAKE_NAMES = BUILDER.comment(
         new String[]{
            "Optional list of custom fake player names to mix into the HorrorTricks identity pool.",
            "Example: [\"Herobrine_\", \"Null0\", \"Guest_404\"]. Leave empty to use built-in names."
         }
      )
      .defineListAllowEmpty("customFakeNames", List.of(), () -> "", entry -> entry instanceof String s && !s.isBlank() && s.trim().length() <= 32);

   public static final BooleanValue USE_ONLY_CUSTOM_FAKE_NAMES = BUILDER.comment(
         new String[]{
            "If true and customFakeNames is non-empty, only names from customFakeNames are picked",
            "(falling back to built-in names only if every custom name collides with an online player)."
         }
      )
      .define("useOnlyCustomFakeNames", false);

   public static final ModConfigSpec SPEC = BUILDER.build();

   private HauntedCoreConfig() {
   }

   /**
    * One-time gentle migration for worlds upgrading from 1.0.3 (only updates exact untouched legacy defaults).
    */
   public static void migrateLegacyDefaultsIfNeeded() {
      if (!SPEC.isLoaded()) {
         return;
      }
      int schema = CONFIG_SCHEMA_VERSION.get();
      if (schema < 2) {
         if (GLOBAL_COOLDOWN_SECONDS.get() == 90) {
            GLOBAL_COOLDOWN_SECONDS.set(45);
         }
         CONFIG_SCHEMA_VERSION.set(2);
         save();
      }
   }

   private static void save() {
      try {
         SPEC.save();
      } catch (RuntimeException e) {
         // A write-protected file must not stop the game. The new values apply anyway.
         LogUtils.getLogger().warn("Could not save the settings of Haunted Core", e);
      }
   }

   public static boolean isMasterEnabled() {
      return SPEC.isLoaded() ? MASTER_ENABLED.get() : true;
   }

   public static double getGlobalIntensity() {
      return SPEC.isLoaded() ? GLOBAL_INTENSITY.get() : 1.0;
   }

   public static boolean isAutoTriggerAllowed() {
      return isMasterEnabled() && getGlobalIntensity() > 0.0;
   }

   public static int getGlobalCooldownSeconds() {
      return SPEC.isLoaded() ? GLOBAL_COOLDOWN_SECONDS.get() : 45;
   }

   public static int getMinPresenceDurationTicks() {
      return SPEC.isLoaded() ? MIN_PRESENCE_DURATION_TICKS.get() : 12000;
   }

   public static int getMaxPresenceDurationTicks() {
      int min = getMinPresenceDurationTicks();
      int max = SPEC.isLoaded() ? MAX_PRESENCE_DURATION_TICKS.get() : 48000;
      return Math.max(min, max);
   }

   public static List<String> getCustomFakeNames() {
      if (!SPEC.isLoaded()) {
         return List.of();
      }
      List<? extends String> raw = CUSTOM_FAKE_NAMES.get();
      if (raw == null || raw.isEmpty()) {
         return List.of();
      }
      List<String> cleaned = new ArrayList<>();
      for (String s : raw) {
         if (s != null) {
            String trimmed = s.trim();
            if (!trimmed.isEmpty() && trimmed.length() <= 32) {
               cleaned.add(trimmed);
            }
         }
      }
      return cleaned;
   }

   public static boolean isUseOnlyCustomFakeNames() {
      return SPEC.isLoaded() && USE_ONLY_CUSTOM_FAKE_NAMES.get();
   }

   /**
    * Applies one of the built-in pacing presets (calm, standard, relentless) to the live config.
    * Returns true if the preset name was recognized and applied.
    */
   public static boolean applyPreset(String presetName) {
      if (!setPreset(presetName)) {
         return false;
      }
      save();
      return true;
   }

   /** The same without saving, because the menu saves everything together on the way out. */
   public static boolean setPreset(String presetName) {
      if (!SPEC.isLoaded() || presetName == null) {
         return false;
      }
      switch (presetName.trim().toLowerCase(java.util.Locale.ROOT)) {
         case "calm":
            MASTER_ENABLED.set(true);
            GLOBAL_INTENSITY.set(0.6);
            GLOBAL_COOLDOWN_SECONDS.set(90);
            return true;
         case "standard":
            MASTER_ENABLED.set(true);
            GLOBAL_INTENSITY.set(1.0);
            GLOBAL_COOLDOWN_SECONDS.set(45);
            return true;
         case "relentless":
            MASTER_ENABLED.set(true);
            GLOBAL_INTENSITY.set(1.6);
            GLOBAL_COOLDOWN_SECONDS.set(20);
            return true;
         default:
            return false;
      }
   }

   /**
    * Scales a base interval in ticks using globalIntensity.
    * When masterEnabled is false or globalIntensity <= 0, returns Integer.MAX_VALUE to pause auto-triggers.
    */
   public static int scaleIntervalTicks(int baseTicks) {
      return scaleIntervalTicks(baseTicks, isMasterEnabled(), getGlobalIntensity());
   }

   public static int scaleIntervalTicks(int baseTicks, boolean masterEnabled, double intensity) {
      if (!masterEnabled || intensity <= 0.0) {
         return Integer.MAX_VALUE;
      }
      int clampedBase = Math.max(20, baseTicks);
      long scaled = Math.round(clampedBase / intensity);
      return (int) Math.max(20L, Math.min(Integer.MAX_VALUE, scaled));
   }
}
