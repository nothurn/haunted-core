package com.horrortricks.hauntedcore.client.menu;

import com.horrortricks.hauntedcore.HauntedCoreMod;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.common.NeoForge;

/** Where the settings menu can be opened: in the pause menu and with "Config" in the mod list, there for every horror mod. */
@EventBusSubscriber(modid = "hauntedcore", value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class HorrorMenu {
   private static final int ICON = 64;

   private HorrorMenu() {
   }

   @SubscribeEvent
   public static void onClientSetup(FMLClientSetupEvent event) {
      NeoForge.EVENT_BUS.addListener(HorrorMenu::addToPauseMenu);
      event.enqueueWork(() -> {
         for (MenuCatalog.Entry entry : installed()) {
            ModList.get().getModContainerById(entry.modId()).ifPresent(mod -> {
               // A mod that brings its own menu keeps it.
               if (mod.getCustomExtension(IConfigScreenFactory.class).isEmpty()) {
                  mod.registerExtensionPoint(IConfigScreenFactory.class, (container, before) -> open(before, entry.modId()));
               }
            });
         }
      });
   }

   public static Screen open(Screen before, String modId) {
      return new HorrorMenuScreen(before, modId);
   }

   static List<MenuCatalog.Entry> installed() {
      return MenuCatalog.MODS.stream().filter(entry -> ModList.get().isLoaded(entry.modId())).toList();
   }

   static void drawIcon(GuiGraphics graphics, String modId, int x, int y, int size) {
      graphics.blit(ResourceLocation.fromNamespaceAndPath(HauntedCoreMod.MOD_ID, "textures/gui/menu/" + modId + ".png"), x, y, size, size, 0.0F, 0.0F, ICON, ICON, ICON, ICON);
   }

   private static void addToPauseMenu(ScreenEvent.Init.Post event) {
      // Paused without a menu (F3 + Esc) there is no button to stand next to.
      if (!(event.getScreen() instanceof PauseScreen pause)) {
         return;
      }
      String options = Component.translatable("menu.options").getString();
      event.getListenersList().stream()
         .filter(listener -> listener instanceof AbstractWidget widget && widget.getMessage().getString().equals(options))
         .map(AbstractWidget.class::cast)
         .findFirst()
         .ifPresent(widget -> event.addListener(new IconButton(widget.getX() - 24, widget.getY(), pause)));
   }

   private static final class IconButton extends Button {
      IconButton(int x, int y, Screen before) {
         super(x, y, 20, 20, Component.translatable("hauntedcore.menu.open"),
            button -> net.minecraft.client.Minecraft.getInstance().setScreen(new HorrorMenuScreen(before, null)), DEFAULT_NARRATION);
         this.setTooltip(Tooltip.create(this.getMessage()));
      }

      @Override
      public void renderString(GuiGraphics graphics, net.minecraft.client.gui.Font font, int color) {
         drawIcon(graphics, MenuCatalog.CORE, this.getX() + 3, this.getY() + 3, 14);
      }
   }
}
