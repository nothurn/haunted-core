package com.horrortricks.hauntedcore.client.menu;

import com.electronwill.nightconfig.core.UnmodifiableConfig;
import java.util.ArrayList;
import java.util.List;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.config.ModConfigs;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.ModConfigSpec.ConfigValue;
import org.jetbrains.annotations.Nullable;

/** One value in the config of any mod. Only this class knows how the loader keeps them. */
record MenuSetting(ModConfigSpec file, ConfigValue<Object> value, String name, boolean ofTheServer) {
   /** Everything a mod lets the player change right now. Settings that belong to a world are missing without one. */
   static List<MenuSetting> of(String modId) {
      List<MenuSetting> found = new ArrayList<>();
      for (ModConfig config : filesOf(modId)) {
         if (config.getSpec() instanceof ModConfigSpec spec && spec.isLoaded()) {
            collect(spec, spec.getValues(), config.getType() != ModConfig.Type.CLIENT, found);
         }
      }
      return found;
   }

   private static List<ModConfig> filesOf(String modId) {
      return ModConfigs.getModConfigs(modId);
   }

   static boolean needsWorld(String modId) {
      return filesOf(modId).stream().anyMatch(config -> config.getSpec() instanceof ModConfigSpec spec && !spec.isLoaded());
   }

   @Nullable
   static MenuSetting find(List<MenuSetting> settings, String name) {
      return settings.stream().filter(setting -> setting.name.equals(name)).findFirst().orElse(null);
   }

   @SuppressWarnings("unchecked")
   private static void collect(ModConfigSpec spec, UnmodifiableConfig level, boolean ofTheServer, List<MenuSetting> found) {
      for (Object entry : level.valueMap().values()) {
         if (entry instanceof ConfigValue<?> value) {
            String name = value.getPath().get(value.getPath().size() - 1);
            // The version number of the file is nothing to play with.
            if (!name.replace("_", "").equalsIgnoreCase("configSchemaVersion")) {
               found.add(new MenuSetting(spec, (ConfigValue<Object>)value, name, ofTheServer && !MenuCatalog.YOURS_ANYWHERE.contains(name)));
            }
         } else if (entry instanceof UnmodifiableConfig section) {
            collect(spec, section, ofTheServer, found);
         }
      }
   }

   private ModConfigSpec.ValueSpec rule() {
      return this.value.getSpec();
   }

   Object get() {
      return this.value.get();
   }

   Object standard() {
      return this.value.getDefault();
   }

   double number() {
      return this.get() instanceof Number number ? number.doubleValue() : 0.0;
   }

   double standardNumber() {
      return this.standard() instanceof Number number ? number.doubleValue() : 0.0;
   }

   boolean accepts(Object wanted) {
      return this.rule().test(wanted);
   }

   /** Returns false and changes nothing if the mod does not allow this value. */
   boolean set(Object wanted) {
      if (!this.accepts(wanted)) {
         return false;
      }
      this.value.set(wanted);
      return true;
   }

   @Nullable
   String comment() {
      return this.rule().getComment();
   }

   /** 1 for a chance from 0 to 1, 100 for one in percent, 0 if it is something else. */
   double chanceOf() {
      ModConfigSpec.Range<?> range = this.rule().getRange();
      if (range == null || !(range.getMin() instanceof Number min) || !(range.getMax() instanceof Number max) || min.doubleValue() != 0.0) {
         return 0.0;
      }
      boolean percent = this.standard() instanceof Integer && max.intValue() == 100;
      // Below one percent the slider would only ever show zero.
      return percent ? 100.0 : max.doubleValue() == 1.0 && this.standard() instanceof Double && this.standardNumber() >= 0.01 ? 1.0 : 0.0;
   }
}
