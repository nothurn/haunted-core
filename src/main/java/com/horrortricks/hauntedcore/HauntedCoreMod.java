package com.horrortricks.hauntedcore;

import com.mojang.logging.LogUtils;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig.Type;
import net.neoforged.fml.event.config.ModConfigEvent;
import org.slf4j.Logger;

@Mod("hauntedcore")
public class HauntedCoreMod {
   public static final String MOD_ID = "hauntedcore";
   private static final Logger LOGGER = LogUtils.getLogger();

   public HauntedCoreMod(IEventBus modEventBus, ModContainer modContainer) {
      modEventBus.addListener(HauntedCoreNetworking::onRegisterPayloadHandlers);
      modEventBus.addListener(HauntedCoreMod::onConfigLoad);
      modContainer.registerConfig(Type.COMMON, HauntedCoreConfig.SPEC);
      LOGGER.info("Haunted Core initialized.");
   }

   private static void onConfigLoad(ModConfigEvent.Loading event) {
      if (event.getConfig().getSpec() == HauntedCoreConfig.SPEC) {
         HauntedCoreConfig.migrateLegacyDefaultsIfNeeded();
      }
   }
}
