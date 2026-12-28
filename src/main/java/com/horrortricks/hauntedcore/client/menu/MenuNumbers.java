package com.horrortricks.hauntedcore.client.menu;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import org.jetbrains.annotations.Nullable;

/** The sums behind the sliders and text fields. */
final class MenuNumbers {
   private static final double MOST = 4.0;
   private static final long MINUTE = 1200L;
   private static final long SECOND = 20L;

   private MenuNumbers() {
   }

   /** Slider in the middle: as delivered. Left end a quarter, right end four times as much. */
   static double factorAt(double slider) {
      return Math.abs(slider - 0.5) < 0.02 ? 1.0 : Math.pow(MOST, 2.0 * slider - 1.0);
   }

   static double sliderFor(double factor) {
      return factor <= 0.0 ? 0.0 : clamp(0.5 + Math.log(factor) / Math.log(MOST) / 2.0, 0.0, 1.0);
   }

   /** Whole minutes, or steps of five seconds below two minutes. The default itself is never rounded. */
   static long scaledTicks(long ticks, double factor) {
      if (factor == 1.0) {
         return ticks;
      }
      double wanted = ticks * factor;
      long step = wanted >= 2 * MINUTE ? MINUTE : 5 * SECOND;
      return Math.max(step, Math.round(wanted / step) * step);
   }

   static boolean inMinutes(long ticks) {
      return ticks >= 2 * MINUTE;
   }

   static long shown(long ticks, boolean minutes) {
      return Math.round((double)ticks / (minutes ? MINUTE : SECOND));
   }

   static double stepped(double value, double step) {
      return new BigDecimal(Math.round(value / step)).multiply(BigDecimal.valueOf(step)).doubleValue();
   }

   static double clamp(double value, double from, double to) {
      return Math.max(from, Math.min(to, value));
   }

   static String write(Number number) {
      if (!(number instanceof Double) && !(number instanceof Float)) {
         return number.toString();
      }
      BigDecimal plain = new BigDecimal(number.toString()).stripTrailingZeros();
      return plain.signum() == 0 ? "0" : plain.toPlainString();
   }

   /** The text as the same kind of number as the default, or null if it is none. */
   @Nullable
   static Object read(String text, Object like) {
      try {
         String clean = text.trim();
         if (like instanceof Integer) {
            return Integer.valueOf(clean);
         }
         if (like instanceof Long) {
            return Long.valueOf(clean);
         }
         double number = Double.parseDouble(clean.replace(',', '.'));
         return Double.isFinite(number) ? number : null;
      } catch (NumberFormatException e) {
         return null;
      }
   }

   static Object like(double number, Object like) {
      if (like instanceof Integer) {
         return (int)Math.round(number);
      }
      return like instanceof Long ? (Object)Math.round(number) : (Object)number;
   }

   static List<String> names(String text) {
      List<String> names = new ArrayList<>();
      for (String part : text.split(",")) {
         if (!part.isBlank()) {
            names.add(part.trim());
         }
      }
      return names;
   }

   /** "fakeDeathChance" and "fake_death_chance" become "Fake death chance". */
   static String readable(String setting) {
      String words = setting.replaceAll("([a-z0-9])([A-Z])", "$1 $2").replace('_', ' ').toLowerCase(java.util.Locale.ROOT);
      return words.isEmpty() ? words : Character.toUpperCase(words.charAt(0)) + words.substring(1);
   }
}
