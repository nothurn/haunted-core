package com.horrortricks.hauntedcore;

import static org.junit.jupiter.api.Assertions.*;

import com.horrortricks.hauntedcore.identity.FakeIdentity;
import com.horrortricks.hauntedcore.presence.PresenceState;
import io.netty.buffer.Unpooled;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.util.RandomSource;
import net.neoforged.neoforge.network.connection.ConnectionType;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class HauntedCoreCoreTest {
   @AfterEach
   void cleanup() {
      PresenceState.clearServerPresences();
      PresenceState.applyClientSyncedPresence("");
   }

   @Test
   void fakeIdentityGenerateUniqueNeverCollidesWithOnlineNames() {
      RandomSource random = RandomSource.create(123456L);
      List<String> online = List.of("Noah", "Domi", "Alex_09", "alex_09", "Herobrine");
      for (int i = 0; i < 200; i++) {
         String candidate = FakeIdentity.generateUnique(random, online);
         assertNotNull(candidate);
         assertFalse(candidate.isBlank());
         for (String name : online) {
            assertFalse(candidate.equalsIgnoreCase(name), "Generated name collided with online name: " + candidate);
         }
      }
   }

   @Test
   void sharedServerPresenceAppliesToAllPlayersAndEndsCleanly() {
      RandomSource random = RandomSource.create(42L);
      UUID noah = UUID.randomUUID();
      UUID domi = UUID.randomUUID();

      assertFalse(PresenceState.isServerSharedActive());
      assertFalse(PresenceState.isPresent(noah));
      assertFalse(PresenceState.isPresent(domi));

      String fakeName = PresenceState.beginServerShared(null, random);
      assertNotNull(fakeName);
      assertFalse(fakeName.isBlank());
      assertTrue(PresenceState.isServerSharedActive());
      assertEquals(fakeName, PresenceState.getServerSharedFakeName());
      assertTrue(PresenceState.isPresent(noah));
      assertTrue(PresenceState.isPresent(domi));
      assertEquals(fakeName, PresenceState.getFakeName(noah));
      assertEquals(fakeName, PresenceState.getFakeName(domi));

      String ended = PresenceState.endServerShared(null);
      assertEquals(fakeName, ended);
      assertFalse(PresenceState.isServerSharedActive());
      assertFalse(PresenceState.isPresent(noah));
      assertNull(PresenceState.getFakeName(domi));
   }

   @Test
   void clientSyncedPresenceMirrorsAndClearsWithoutThrowing() {
      PresenceState.applyClientSyncedPresence("GhostVisitor");
      assertTrue(PresenceState.isPresent());
      assertEquals("GhostVisitor", PresenceState.getFakeName());

      PresenceState.applyClientSyncedPresence("");
      assertFalse(PresenceState.isPresent());
      assertNull(PresenceState.getFakeName());
   }

   @Test
   void scaleIntervalTicksRespectsMasterSwitchAndIntensity() {
      assertEquals(Integer.MAX_VALUE, HauntedCoreConfig.scaleIntervalTicks(12000, false, 1.0));
      assertEquals(Integer.MAX_VALUE, HauntedCoreConfig.scaleIntervalTicks(12000, true, 0.0));
      assertEquals(12000, HauntedCoreConfig.scaleIntervalTicks(12000, true, 1.0));
      assertEquals(6000, HauntedCoreConfig.scaleIntervalTicks(12000, true, 2.0));
      assertEquals(24000, HauntedCoreConfig.scaleIntervalTicks(12000, true, 0.5));
   }

   @Test
   void serverPresenceSyncPayloadCodecRoundTrips() {
      HauntedCoreNetworking.ServerPresenceSyncPayload original = new HauntedCoreNetworking.ServerPresenceSyncPayload("Milo_77");
      RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY, ConnectionType.NEOFORGE);
      try {
         HauntedCoreNetworking.ServerPresenceSyncPayload.STREAM_CODEC.encode(buf, original);
         HauntedCoreNetworking.ServerPresenceSyncPayload decoded = HauntedCoreNetworking.ServerPresenceSyncPayload.STREAM_CODEC.decode(buf);
         assertEquals(original, decoded);
      } finally {
         buf.release();
      }
   }

   @Test
   void customFakeNamesHonoredAndNeverCollideWithOnlinePlayers() {
      RandomSource random = RandomSource.create(777L);
      List<String> online = List.of("Noah", "Shadow_01");
      List<String> custom = List.of("Shadow_01", "Guest_404", "NullUser");
      for (int i = 0; i < 60; i++) {
         String picked = FakeIdentity.generateUnique(random, online, custom, true);
         assertTrue(picked.equals("Guest_404") || picked.equals("NullUser"), "Unexpected picked name: " + picked);
      }
      // If all custom names collide with online players, falls back safely to built-in names!
      String fallback = FakeIdentity.generateUnique(random, online, List.of("Noah", "shadow_01"), true);
      assertNotNull(fallback);
      assertFalse(fallback.equalsIgnoreCase("Noah"));
      assertFalse(fallback.equalsIgnoreCase("Shadow_01"));
   }
}
