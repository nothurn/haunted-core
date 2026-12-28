package com.horrortricks.hauntedcore.presence;

import com.horrortricks.hauntedcore.HauntedCoreConfig;
import com.horrortricks.hauntedcore.HauntedCoreNetworking;
import com.horrortricks.hauntedcore.identity.FakeIdentity;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BiConsumer;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.neoforged.neoforge.common.NeoForge;
import org.jetbrains.annotations.Nullable;

public final class PresenceState {
   // Client-local mirror state (also used by legacy client-side callers)
   private static long tickCounter = 0L;
   private static boolean present = false;
   private static boolean clientSyncedFromServer = false;
   private static long plannedEndTick = -1L;
   private static String activeName;

   // Server-authoritative state (Shared Multiplayer Presence + optional targeted per-player overrides)
   private static volatile boolean serverSharedActive = false;
   private static volatile String serverSharedFakeName = null;
   private static long serverSharedEndGameTime = -1L;
   private static final Map<UUID, String> SERVER_ACTIVE_NAMES = new ConcurrentHashMap<>();
   private static final Map<UUID, Long> SERVER_PLAYER_END_GAME_TIMES = new ConcurrentHashMap<>();
   private static final List<BiConsumer<MinecraftServer, String>> SERVER_SHARED_END_LISTENERS = new CopyOnWriteArrayList<>();
   private static final List<BiConsumer<ServerPlayer, String>> SERVER_PLAYER_END_LISTENERS = new CopyOnWriteArrayList<>();

   private PresenceState() {
   }

   // ---- Client mirror API ----

   public static boolean isPresent() {
      return present;
   }

   public static String getFakeName() {
      return present ? activeName : null;
   }

   /**
    * Applies an S2C ServerPresenceSyncPayload on the client without triggering a C2S echo loop.
    */
   public static void applyClientSyncedPresence(@Nullable String name) {
      String normalized = name == null ? "" : name.trim();
      if (normalized.isEmpty()) {
         present = false;
         clientSyncedFromServer = false;
         plannedEndTick = -1L;
         activeName = null;
      } else if (normalized.length() <= 32) {
         activeName = normalized;
         present = true;
         clientSyncedFromServer = true;
         plannedEndTick = Long.MAX_VALUE;
      }
   }

   // ---- Server query API (checks targeted per-player override first, then shared server presence) ----

   public static boolean isServerSharedActive() {
      return serverSharedActive && serverSharedFakeName != null && !serverSharedFakeName.isEmpty();
   }

   @Nullable
   public static String getServerSharedFakeName() {
      return isServerSharedActive() ? serverSharedFakeName : null;
   }

   public static long getServerSharedRemainingTicks(long now) {
      if (!isServerSharedActive() || serverSharedEndGameTime < 0L) {
         return 0L;
      }
      return Math.max(0L, serverSharedEndGameTime - now);
   }

   public static int getServerTargetedCount() {
      return SERVER_ACTIVE_NAMES.size();
   }

   public static boolean isPresent(UUID playerId) {
      if (playerId != null && SERVER_ACTIVE_NAMES.containsKey(playerId)) {
         return true;
      }
      return isServerSharedActive();
   }

   @Nullable
   public static String getFakeName(UUID playerId) {
      if (playerId != null) {
         String specific = SERVER_ACTIVE_NAMES.get(playerId);
         if (specific != null && !specific.isEmpty()) {
            return specific;
         }
      }
      return getServerSharedFakeName();
   }

   // ---- Server-authoritative Shared Multiplayer Presence lifecycle ----

   public static void registerServerSharedEndListener(BiConsumer<MinecraftServer, String> listener) {
      if (listener != null && !SERVER_SHARED_END_LISTENERS.contains(listener)) {
         SERVER_SHARED_END_LISTENERS.add(listener);
      }
   }

   public static void registerServerPlayerEndListener(BiConsumer<ServerPlayer, String> listener) {
      if (listener != null && !SERVER_PLAYER_END_LISTENERS.contains(listener)) {
         SERVER_PLAYER_END_LISTENERS.add(listener);
      }
   }

   /**
    * Begins a shared server-authoritative presence for all online players (never colliding with online names).
    * Returns the active fake name.
    */
   public static String beginServerShared(MinecraftServer server, RandomSource random) {
      if (isServerSharedActive()) {
         return serverSharedFakeName;
      }
      List<String> onlineNames = collectOnlineNames(server);
      String chosen = FakeIdentity.generateUnique(random, onlineNames);
      int duration = randomPresenceDuration(random);
      long now = server != null && server.overworld() != null ? server.overworld().getGameTime() : 0L;
      serverSharedFakeName = chosen;
      serverSharedActive = true;
      serverSharedEndGameTime = now + duration;
      if (server != null) {
         HauntedCoreNetworking.sendServerPresenceToAll(server, chosen);
      }
      return chosen;
   }

   /**
    * Begins a targeted server-authoritative presence for specific players (e.g., prank commands).
    */
   public static String beginServerForPlayers(MinecraftServer server, Collection<ServerPlayer> targets, RandomSource random) {
      List<String> onlineNames = collectOnlineNames(server);
      String chosen = FakeIdentity.generateUnique(random, onlineNames);
      int duration = randomPresenceDuration(random);
      long now = server != null && server.overworld() != null ? server.overworld().getGameTime() : 0L;
      long endTick = now + duration;
      for (ServerPlayer player : targets) {
         if (player != null) {
            SERVER_ACTIVE_NAMES.put(player.getUUID(), chosen);
            SERVER_PLAYER_END_GAME_TIMES.put(player.getUUID(), endTick);
            HauntedCoreNetworking.sendServerPresenceToPlayer(player, chosen);
         }
      }
      return chosen;
   }

   /**
    * Ends the active shared server presence cleanly and notifies all listeners & clients.
    * Returns the ended fake name, or null if none was active.
    */
   @Nullable
   public static String endServerShared(MinecraftServer server) {
      if (!serverSharedActive) {
         return null;
      }
      String endedName = serverSharedFakeName;
      serverSharedActive = false;
      serverSharedFakeName = null;
      serverSharedEndGameTime = -1L;

      if (server != null) {
         for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            String remaining = SERVER_ACTIVE_NAMES.get(player.getUUID());
            HauntedCoreNetworking.sendServerPresenceToPlayer(player, remaining == null ? "" : remaining);
         }
         for (BiConsumer<MinecraftServer, String> listener : SERVER_SHARED_END_LISTENERS) {
            listener.accept(server, endedName);
         }
      }
      return endedName;
   }

   /**
    * Ends any targeted per-player presence for the given player.
    * Returns the ended fake name, or null if none was active.
    */
   @Nullable
   public static String endServerForPlayer(MinecraftServer server, ServerPlayer player) {
      if (player == null) {
         return null;
      }
      UUID id = player.getUUID();
      SERVER_PLAYER_END_GAME_TIMES.remove(id);
      String ended = SERVER_ACTIVE_NAMES.remove(id);
      if (ended != null) {
         String fallback = getServerSharedFakeName();
         HauntedCoreNetworking.sendServerPresenceToPlayer(player, fallback == null ? "" : fallback);
         for (BiConsumer<ServerPlayer, String> listener : SERVER_PLAYER_END_LISTENERS) {
            listener.accept(player, ended);
         }
      }
      return ended;
   }

   /**
    * Ticked every Overworld server tick to expire shared and targeted server presences cleanly.
    */
   public static void tickServer(MinecraftServer server) {
      if (server == null || server.overworld() == null) {
         return;
      }
      long now = server.overworld().getGameTime();
      if (serverSharedActive && serverSharedEndGameTime >= 0L && now >= serverSharedEndGameTime) {
         endServerShared(server);
      }
      if (!SERVER_PLAYER_END_GAME_TIMES.isEmpty()) {
         Iterator<Map.Entry<UUID, Long>> it = SERVER_PLAYER_END_GAME_TIMES.entrySet().iterator();
         while (it.hasNext()) {
            Map.Entry<UUID, Long> entry = it.next();
            if (now >= entry.getValue()) {
               UUID id = entry.getKey();
               it.remove();
               String ended = SERVER_ACTIVE_NAMES.remove(id);
               if (ended != null && server.getPlayerList() != null) {
                  ServerPlayer player = server.getPlayerList().getPlayer(id);
                  if (player != null) {
                     String fallback = getServerSharedFakeName();
                     HauntedCoreNetworking.sendServerPresenceToPlayer(player, fallback == null ? "" : fallback);
                     for (BiConsumer<ServerPlayer, String> listener : SERVER_PLAYER_END_LISTENERS) {
                        listener.accept(player, ended);
                     }
                  }
               }
            }
         }
      }
   }

   // ---- Legacy C2S / direct server presence setters ----

   public static void setServerPresence(UUID playerId, String name) {
      if (playerId == null) {
         return;
      }
      String normalized = name == null ? "" : name.trim();
      if (normalized.isEmpty()) {
         SERVER_ACTIVE_NAMES.remove(playerId);
         SERVER_PLAYER_END_GAME_TIMES.remove(playerId);
      } else if (normalized.length() <= 32) {
         SERVER_ACTIVE_NAMES.put(playerId, normalized);
      }
   }

   public static void clearServerPresence(UUID playerId) {
      if (playerId != null) {
         SERVER_ACTIVE_NAMES.remove(playerId);
         SERVER_PLAYER_END_GAME_TIMES.remove(playerId);
      }
   }

   public static void clearServerPresences() {
      serverSharedActive = false;
      serverSharedFakeName = null;
      serverSharedEndGameTime = -1L;
      SERVER_ACTIVE_NAMES.clear();
      SERVER_PLAYER_END_GAME_TIMES.clear();
   }

   // ---- Legacy client-local presence lifecycle ----

   public static void begin(RandomSource random, String currentPlayerName) {
      if (!present) {
         activeName = FakeIdentity.get(random, currentPlayerName);
         present = true;
         clientSyncedFromServer = false;
         int duration = randomPresenceDuration(random);
         plannedEndTick = tickCounter + duration;
         NeoForge.EVENT_BUS.post(new PresenceStartEvent(activeName));
      }
   }

   public static void end() {
      if (present) {
         present = false;
         clientSyncedFromServer = false;
         plannedEndTick = -1L;
         NeoForge.EVENT_BUS.post(new PresenceEndEvent());
         activeName = null;
      }
   }

   public static void tick() {
      tickCounter++;
      if (present && !clientSyncedFromServer && tickCounter >= plannedEndTick) {
         end();
      }
   }

   public static void resetSession() {
      tickCounter = 0L;
      present = false;
      clientSyncedFromServer = false;
      plannedEndTick = -1L;
      activeName = null;
   }

   private static List<String> collectOnlineNames(@Nullable MinecraftServer server) {
      List<String> names = new ArrayList<>();
      if (server != null && server.getPlayerList() != null) {
         for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            names.add(player.getGameProfile().getName());
         }
      }
      return names;
   }

   private static int randomPresenceDuration(RandomSource random) {
      int min = HauntedCoreConfig.getMinPresenceDurationTicks();
      int max = HauntedCoreConfig.getMaxPresenceDurationTicks();
      return randomInclusive(random, min, max);
   }

   private static int randomInclusive(RandomSource random, int min, int max) {
      long range = (long) max - min + 1L;
      return min + (int) Math.floorMod(random.nextLong(), range);
   }
}
