package com.horrortricks.hauntedcore.coordinator;

import com.horrortricks.hauntedcore.HauntedCoreConfig;

public final class EventCoordinator {
   private static final long NEVER = -4611686018427387904L;
   private static long tickCounter = 0L;
   private static long lastEventTick = -4611686018427387904L;
   private static long lastServerEventGameTime = -4611686018427387904L;

   private EventCoordinator() {
   }

   public static void reportEvent() {
      lastEventTick = tickCounter;
   }

   public static boolean isQuietPeriodOver() {
      long cooldownTicks = HauntedCoreConfig.getGlobalCooldownSeconds() * 20L;
      return tickCounter - lastEventTick >= cooldownTicks;
   }

   public static void reportServerEvent(long gameTime) {
      lastServerEventGameTime = gameTime;
   }

   public static boolean isServerQuietPeriodOver(long gameTime) {
      int seconds = HauntedCoreConfig.getGlobalCooldownSeconds();
      return gameTime - lastServerEventGameTime >= seconds * 20L;
   }

   public static long getServerCooldownRemainingTicks(long gameTime) {
      if (lastServerEventGameTime == NEVER) {
         return 0L;
      }
      long required = HauntedCoreConfig.getGlobalCooldownSeconds() * 20L;
      long elapsed = gameTime - lastServerEventGameTime;
      return Math.max(0L, required - elapsed);
   }

   public static void tick() {
      tickCounter++;
   }

   public static void resetSession() {
      tickCounter = 0L;
      lastEventTick = -4611686018427387904L;
   }

   public static void resetServerSession() {
      lastServerEventGameTime = NEVER;
   }
}
