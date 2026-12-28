package com.horrortricks.hauntedcore;

import com.horrortricks.hauntedcore.presence.PresenceState;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import org.jetbrains.annotations.Nullable;

public final class HauntedCoreNetworking {
   private HauntedCoreNetworking() {
   }

   public static void onRegisterPayloadHandlers(RegisterPayloadHandlersEvent event) {
      PayloadRegistrar registrar = event.registrar("1").optional();
      registrar.playToServer(PresenceSyncPayload.TYPE, PresenceSyncPayload.STREAM_CODEC, HauntedCoreNetworking::handlePresenceSync);
      registrar.playToClient(ServerPresenceSyncPayload.TYPE, ServerPresenceSyncPayload.STREAM_CODEC, HauntedCoreNetworking::handleServerPresenceSync);
   }

   /** Old packet from 1.0.x clients. Still accepted so they can join, but only the server decides who is haunted. */
   private static void handlePresenceSync(PresenceSyncPayload payload, IPayloadContext context) {
   }

   private static void handleServerPresenceSync(ServerPresenceSyncPayload payload, IPayloadContext context) {
      context.enqueueWork(() -> PresenceState.applyClientSyncedPresence(payload.name()));
   }

   public static void sendServerPresenceToPlayer(ServerPlayer player, @Nullable String name) {
      if (player == null || player.connection == null) {
         return;
      }
      if (player.connection.hasChannel(ServerPresenceSyncPayload.TYPE)) {
         PacketDistributor.sendToPlayer(player, new ServerPresenceSyncPayload(name == null ? "" : name));
      }
   }

   public static void sendServerPresenceToAll(MinecraftServer server, @Nullable String name) {
      if (server == null || server.getPlayerList() == null) {
         return;
      }
      for (ServerPlayer player : server.getPlayerList().getPlayers()) {
         sendServerPresenceToPlayer(player, name);
      }
   }

   public record PresenceSyncPayload(String name) implements CustomPacketPayload {
      public static final Type<PresenceSyncPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("hauntedcore", "presence_sync"));
      public static final StreamCodec<RegistryFriendlyByteBuf, PresenceSyncPayload> STREAM_CODEC = StreamCodec.composite(
         ByteBufCodecs.STRING_UTF8,
         PresenceSyncPayload::name,
         PresenceSyncPayload::new
      );

      @Override
      public Type<PresenceSyncPayload> type() {
         return TYPE;
      }
   }

   public record ServerPresenceSyncPayload(String name) implements CustomPacketPayload {
      public static final Type<ServerPresenceSyncPayload> TYPE = new Type<>(
         ResourceLocation.fromNamespaceAndPath("hauntedcore", "server_presence_sync")
      );
      public static final StreamCodec<RegistryFriendlyByteBuf, ServerPresenceSyncPayload> STREAM_CODEC = StreamCodec.composite(
         ByteBufCodecs.STRING_UTF8,
         ServerPresenceSyncPayload::name,
         ServerPresenceSyncPayload::new
      );

      @Override
      public Type<ServerPresenceSyncPayload> type() {
         return TYPE;
      }
   }
}
