package com.horrortricks.hauntedcore;

import com.horrortricks.hauntedcore.coordinator.EventCoordinator;
import com.horrortricks.hauntedcore.presence.PresenceState;
import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

@EventBusSubscriber(modid = HauntedCoreMod.MOD_ID)
public final class HauntedCoreServerEvents {
   private static final int COMMAND_PERMISSION_LEVEL = 2;

   private HauntedCoreServerEvents() {
   }

   @SubscribeEvent
   public static void onRegisterCommands(RegisterCommandsEvent event) {
      registerCommands(event.getDispatcher());
   }

   private static void registerCommands(CommandDispatcher<CommandSourceStack> dispatcher) {
      dispatcher.register(
         Commands.literal("hauntedcore")
            .requires(source -> source.hasPermission(COMMAND_PERMISSION_LEVEL))
            .then(Commands.literal("status").executes(ctx -> statusCommand(ctx.getSource())))
            .then(
               Commands.literal("preset")
                  .then(Commands.literal("calm").executes(ctx -> presetCommand(ctx.getSource(), "calm")))
                  .then(Commands.literal("standard").executes(ctx -> presetCommand(ctx.getSource(), "standard")))
                  .then(Commands.literal("relentless").executes(ctx -> presetCommand(ctx.getSource(), "relentless")))
            )
      );
   }

   private static int statusCommand(CommandSourceStack source) {
      ServerLevel overworld = source.getServer().overworld();
      long now = overworld != null ? overworld.getGameTime() : 0L;
      boolean enabled = HauntedCoreConfig.isMasterEnabled();
      double intensity = HauntedCoreConfig.getGlobalIntensity();
      int cooldownSec = HauntedCoreConfig.getGlobalCooldownSeconds();
      long remCooldownSec = (EventCoordinator.getServerCooldownRemainingTicks(now) + 19L) / 20L;
      String sharedName = PresenceState.getServerSharedFakeName();
      long sharedRemSec = (PresenceState.getServerSharedRemainingTicks(now) + 19L) / 20L;
      int targeted = PresenceState.getServerTargetedCount();
      int customCount = HauntedCoreConfig.getCustomFakeNames().size();

      String presenceText = sharedName != null
         ? "'" + sharedName + "' (" + sharedRemSec + "s left)"
         : "none";
      String msg = String.format(
         java.util.Locale.ROOT,
         "[HauntedCore] enabled=%s | intensity=%.2fx | globalCooldown=%ds (remaining=%ds) | sharedPresence=%s | targeted=%d | customNames=%d",
         enabled, intensity, cooldownSec, remCooldownSec, presenceText, targeted, customCount
      );
      source.sendSuccess(() -> Component.literal(msg), false);
      return 1;
   }

   private static int presetCommand(CommandSourceStack source, String preset) {
      if (!HauntedCoreConfig.applyPreset(preset)) {
         source.sendFailure(Component.literal("Failed to apply preset '" + preset + "' (config not loaded)."));
         return 0;
      }
      String msg = String.format(
         java.util.Locale.ROOT,
         "[HauntedCore] Applied preset '%s' (intensity=%.2fx, globalCooldown=%ds).",
         preset, HauntedCoreConfig.getGlobalIntensity(), HauntedCoreConfig.getGlobalCooldownSeconds()
      );
      source.sendSuccess(() -> Component.literal(msg), true);
      return 1;
   }

   @SubscribeEvent
   public static void onServerStopped(ServerStoppedEvent event) {
      PresenceState.clearServerPresences();
      EventCoordinator.resetServerSession();
   }

   @SubscribeEvent
   public static void onPlayerLoggedIn(PlayerLoggedInEvent event) {
      if (event.getEntity() instanceof ServerPlayer player) {
         if (PresenceState.isServerSharedActive()) {
            HauntedCoreNetworking.sendServerPresenceToPlayer(player, PresenceState.getServerSharedFakeName());
         }
      }
   }

   @SubscribeEvent
   public static void onPlayerLoggedOut(PlayerLoggedOutEvent event) {
      if (event.getEntity() instanceof ServerPlayer player) {
         PresenceState.clearServerPresence(player.getUUID());
      }
   }

   @SubscribeEvent
   public static void onLevelTick(LevelTickEvent.Post event) {
      if (event.getLevel() instanceof ServerLevel level && level.dimension() == Level.OVERWORLD) {
         PresenceState.tickServer(level.getServer());
      }
   }
}
