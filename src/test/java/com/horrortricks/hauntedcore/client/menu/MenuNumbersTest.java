package com.horrortricks.hauntedcore.client.menu;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class MenuNumbersTest {
   @Test
   void theMiddleOfTheSliderIsTheDefault() {
      assertEquals(28000L, MenuNumbers.scaledTicks(28000L, MenuNumbers.factorAt(0.5)));
      assertEquals(28000L, MenuNumbers.scaledTicks(28000L, MenuNumbers.factorAt(0.51)));
      assertEquals(0.5, MenuNumbers.sliderFor(1.0), 1.0E-9);
   }

   @Test
   void theSliderStaysWhereItWasPut() {
      for (double slider = 0.0; slider <= 1.0; slider += 0.05) {
         double back = MenuNumbers.sliderFor(MenuNumbers.scaledTicks(12000L, MenuNumbers.factorAt(slider)) / 12000.0);
         assertEquals(slider, back, 0.07, "slider at " + slider);
      }
   }

   @Test
   void theShorterPauseNeverGetsLonger() {
      for (double slider = 0.0; slider <= 1.0; slider += 0.01) {
         double factor = MenuNumbers.factorAt(slider);
         assertTrue(MenuNumbers.scaledTicks(12000L, factor) <= MenuNumbers.scaledTicks(28000L, factor));
         assertTrue(MenuNumbers.scaledTicks(400L, factor) >= 20L);
      }
   }

   @Test
   void numbersKeepTheirKind() {
      assertEquals(12, MenuNumbers.read(" 12 ", 1));
      assertEquals(12L, MenuNumbers.read("12", 1L));
      assertEquals(0.25, MenuNumbers.read("0,25", 1.0));
      assertNull(MenuNumbers.read("1.5", 1));
      assertNull(MenuNumbers.read("", 1.0));
      assertNull(MenuNumbers.read("NaN", 1.0));
      assertEquals("0.00015", MenuNumbers.write(1.5E-4));
      assertEquals("20", MenuNumbers.write(20.0));
      assertEquals("0", MenuNumbers.write(0.0));
      assertEquals(0.3, MenuNumbers.stepped(0.304, 0.01), 0.0);
   }

   @Test
   void namesAndLabels() {
      assertEquals(List.of("Null0", "Guest_404"), MenuNumbers.names(" Null0 ,, Guest_404,"));
      assertEquals("Fake death chance", MenuNumbers.readable("fakeDeathChance"));
      assertEquals("Behind you chance", MenuNumbers.readable("behind_you_chance"));
   }
}
