package com.horrortricks.hauntedcore.identity;

import com.horrortricks.hauntedcore.HauntedCoreConfig;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.util.RandomSource;

public final class FakeIdentity {
   private static final String[] SYSTEM_PATTERNS = new String[]{
      "Player_%d", "Guest_%d", "User_%d", "Account_%d", "Unknown_%d", "temp_user_%d", "test_%d", "NewPlayer%d", "guest%d", "Player%d"
   };
   private static final String[] COMMON_NAMES = new String[]{
      "Ethan",
      "Sarah",
      "Jacob",
      "Emily",
      "Noah",
      "Olivia",
      "Liam",
      "Ava",
      "Mason",
      "Sophia",
      "Lucas",
      "Mia",
      "Aiden",
      "Chloe",
      "Owen",
      "Grace",
      "Caleb",
      "Zoe",
      "Ryan",
      "Ella",
      "Nathan",
      "Hannah",
      "Tyler",
      "Dylan"
   };
   private static final Map<Character, Character> LOOKALIKES = buildLookalikes();
   private static String cachedName;

   private FakeIdentity() {
   }

   public static String get(RandomSource random, String currentPlayerName) {
      if (cachedName == null) {
         cachedName = generate(random, currentPlayerName);
      }

      return cachedName;
   }

   /**
    * Generates a fresh fake identity on the server that NEVER collides (case-insensitively)
    * with any real player currently online, honoring optional customFakeNames from HauntedCoreConfig.
    */
   public static String generateUnique(RandomSource random, java.util.Collection<String> onlinePlayerNames) {
      return generateUnique(
         random,
         onlinePlayerNames,
         HauntedCoreConfig.getCustomFakeNames(),
         HauntedCoreConfig.isUseOnlyCustomFakeNames()
      );
   }

   public static String generateUnique(
      RandomSource random,
      java.util.Collection<String> onlinePlayerNames,
      List<String> customNames,
      boolean onlyCustom
   ) {
      List<String> online = new ArrayList<>();
      if (onlinePlayerNames != null) {
         for (String name : onlinePlayerNames) {
            if (name != null && !name.isBlank()) {
               online.add(name.trim());
            }
         }
      }
      List<String> validCustom = new ArrayList<>();
      if (customNames != null) {
         for (String c : customNames) {
            if (c != null) {
               String t = c.trim();
               if (!t.isEmpty() && t.length() <= 32 && !collidesWithOnline(t, online)) {
                  validCustom.add(t);
               }
            }
         }
      }
      if (!validCustom.isEmpty() && (onlyCustom || random.nextBoolean())) {
         return validCustom.get(random.nextInt(validCustom.size()));
      }
      for (int attempt = 0; attempt < 24; attempt++) {
         String seed = online.isEmpty() ? null : online.get(random.nextInt(online.size()));
         String candidate = generate(random, seed);
         if (candidate != null && !candidate.isBlank() && candidate.length() <= 32 && !collidesWithOnline(candidate, online)) {
            return candidate;
         }
      }
      for (int attempt = 0; attempt < 16; attempt++) {
         String fallback = "Unknown_" + (1000 + random.nextInt(9000));
         if (!collidesWithOnline(fallback, online)) {
            return fallback;
         }
      }
      return "Player_" + Math.abs(random.nextInt(90000) + 10000);
   }

   private static boolean collidesWithOnline(String candidate, List<String> online) {
      for (String name : online) {
         if (name.equalsIgnoreCase(candidate)) {
            return true;
         }
      }
      return false;
   }

   public static boolean isGenerated() {
      return cachedName != null;
   }

   public static void resetSession() {
      cachedName = null;
   }

   private static String generate(RandomSource random, String currentPlayerName) {
      boolean canDoppelganger = currentPlayerName != null && !currentPlayerName.isBlank();
      int strategy = random.nextInt(3);
      if (strategy == 0 && canDoppelganger) {
         return distort(random, currentPlayerName);
      }

      if (strategy == 1) {
         return systemLooking(random);
      }

      String base = COMMON_NAMES[random.nextInt(COMMON_NAMES.length)];
      return distort(random, base);
   }

   private static String distort(RandomSource random, String base) {
      switch (random.nextInt(4)) {
         case 0:
            return appendTrailingChar(random, base);
         case 1:
            return doubleRandomLetter(random, base);
         case 2:
            return dropRandomLetter(random, base);
         default:
            String swapped = swapLookalike(random, base);
            return swapped != null ? swapped : appendTrailingChar(random, base);
      }
   }

   private static String appendTrailingChar(RandomSource random, String base) {
      return random.nextBoolean() ? base + "_" : base + random.nextInt(10);
   }

   private static String doubleRandomLetter(RandomSource random, String base) {
      int index = random.nextInt(base.length());
      char c = base.charAt(index);
      return base.substring(0, index + 1) + c + base.substring(index + 1);
   }

   private static String dropRandomLetter(RandomSource random, String base) {
      if (base.length() <= 1) {
         return appendTrailingChar(random, base);
      }

      int index = random.nextInt(base.length());
      return base.substring(0, index) + base.substring(index + 1);
   }

   private static String swapLookalike(RandomSource random, String base) {
      List<Integer> candidates = new ArrayList<>();

      for (int i = 0; i < base.length(); i++) {
         if (LOOKALIKES.containsKey(base.charAt(i))) {
            candidates.add(i);
         }
      }

      if (candidates.isEmpty()) {
         return null;
      }

      int index = candidates.get(random.nextInt(candidates.size()));
      char replacement = LOOKALIKES.get(base.charAt(index));
      return base.substring(0, index) + replacement + base.substring(index + 1);
   }

   private static String systemLooking(RandomSource random) {
      String pattern = SYSTEM_PATTERNS[random.nextInt(SYSTEM_PATTERNS.length)];
      int digits = 2 + random.nextInt(3);
      int max = (int)Math.pow(10.0, digits) - 1;
      int number = random.nextInt(max + 1);
      String formatted = String.format("%0" + digits + "d", number);
      return pattern.replace("%d", formatted);
   }

   private static Map<Character, Character> buildLookalikes() {
      Map<Character, Character> map = new HashMap<>();
      map.put('o', '0');
      map.put('O', '0');
      map.put('l', '1');
      map.put('i', '1');
      map.put('I', '1');
      map.put('s', '5');
      map.put('S', '5');
      map.put('e', '3');
      map.put('E', '3');
      map.put('a', '4');
      map.put('A', '4');
      map.put('b', '8');
      map.put('B', '8');
      return Collections.unmodifiableMap(map);
   }
}
