package com.horrortricks.hauntedcore.client.menu;

import com.horrortricks.hauntedcore.HauntedCoreConfig;
import com.mojang.logging.LogUtils;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.common.ModConfigSpec;
import org.jetbrains.annotations.Nullable;

/** All horror mods on the left, the settings of one of them on the right. Every change applies at once and is saved on the way out. */
final class HorrorMenuScreen extends Screen {
   private static final int TOP = 24;
   private static final int BOTTOM = 32;
   private static final int EDGE = 4;
   private static final int MOD_HEIGHT = 20;
   private static final int PANEL = 0x6E000000;
   private static final int GREY = 0xFFA0A0A0;
   private static final int WHITE = 0xFFFFFFFF;

   private static String lastMod = MenuCatalog.CORE;

   private final Screen before;
   private final List<MenuCatalog.Entry> mods = HorrorMenu.installed();
   private final Set<ModConfigSpec> changed = Collections.newSetFromMap(new IdentityHashMap<>());
   private MenuCatalog.Entry mod;
   private List<MenuSetting> settings = List.of();
   private boolean everything;
   private boolean sureToReset;
   private double scrolled;
   private int panelLeft;
   @Nullable
   private SettingList list;

   HorrorMenuScreen(Screen before, @Nullable String modId) {
      super(Component.literal("Haunted Core"));
      this.before = before;
      String wanted = modId != null ? modId : lastMod;
      this.mod = this.mods.stream().filter(entry -> entry.modId().equals(wanted)).findFirst().orElse(this.mods.get(0));
   }

   @Override
   protected void init() {
      // On small windows only the pictures are left of the list.
      boolean narrow = this.width < 400;
      int modWidth = narrow ? 22 : 124;
      this.panelLeft = EDGE + modWidth + 6;
      for (int i = 0; i < this.mods.size(); i++) {
         this.addRenderableWidget(new ModButton(EDGE + 1, TOP + 2 + i * MOD_HEIGHT, modWidth, this.mods.get(i), narrow));
      }

      this.settings = MenuSetting.of(this.mod.modId());
      int right = this.width - 8;
      MenuSetting off = this.mod.off() == null ? null : MenuSetting.find(this.settings, this.mod.off());
      if (off != null) {
         this.addRenderableWidget(SettingRows.toggle(this, off, this.nameOf(this.mod), right - 60, TOP + 8, 50));
      }

      this.list = new SettingList(this.minecraft, right - this.panelLeft, this.height - BOTTOM - TOP - 36, TOP + 34, this.panelLeft);
      SettingRows.fill(this, this.list, this.mod, this.settings, this.everything);
      this.list.setScrollAmount(this.scrolled);
      this.addRenderableWidget(this.list);

      int half = (right - this.panelLeft - 8) / 2;
      int buttons = this.height - BOTTOM + 6;
      Component reset = this.sureToReset
         ? Component.translatable("hauntedcore.menu.reset.sure").withStyle(ChatFormatting.RED)
         : Component.translatable("hauntedcore.menu.reset");
      this.addRenderableWidget(SettingRows.button(reset, button -> this.reset(), this.panelLeft, buttons, half));
      this.addRenderableWidget(SettingRows.button(CommonComponents.GUI_DONE, button -> this.onClose(), right - half, buttons, half));
   }

   @Override
   public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
      super.renderBackground(graphics, mouseX, mouseY, partialTick);
      graphics.fill(EDGE, TOP, this.panelLeft - 4, this.height - BOTTOM, PANEL);
      graphics.fill(this.panelLeft, TOP, this.width - 8, this.height - BOTTOM, PANEL);
   }

   @Override
   public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
      super.render(graphics, mouseX, mouseY, partialTick);
      graphics.drawCenteredString(this.font, this.title, this.width / 2, 9, WHITE);
      HorrorMenu.drawIcon(graphics, this.mod.modId(), this.panelLeft + 8, TOP + 6, 24);
      int left = this.panelLeft + 38;
      graphics.drawString(this.font, this.nameOf(this.mod), left, TOP + 9, WHITE);
      Component about = this.isForeign()
         ? Component.translatable("hauntedcore.menu.foreign").withStyle(ChatFormatting.YELLOW)
         : this.aboutText();
      SettingRows.drawShortened(graphics, this.font, about, left, TOP + 21, this.width - 8 - left - (this.mod.off() == null ? 8 : 66), GREY);
   }

   private Component aboutText() {
      boolean withCrawler = this.mods.stream().anyMatch(entry -> entry.modId().equals(MenuCatalog.CRAWLER));
      return Component.translatable("hauntedcore.menu." + this.mod.modId() + (this.mod.modId().equals(MenuCatalog.CORE) && withCrawler ? ".about_crawler" : ".about"));
   }

   private Component nameOf(MenuCatalog.Entry entry) {
      return entry.modId().equals(MenuCatalog.CORE) ? Component.translatable("hauntedcore.menu.all_mods") : Component.literal(entry.name());
   }

   /** On somebody else's server, where the settings of that server count and changes would only spoil the player's own worlds. */
   boolean isForeign() {
      return this.minecraft.level != null && !this.minecraft.hasSingleplayerServer();
   }

   boolean mayChange(MenuSetting setting) {
      return !(setting.ofTheServer() && this.isForeign());
   }

   void change(MenuSetting setting, Object wanted) {
      if (this.mayChange(setting) && setting.set(wanted)) {
         this.changed.add(setting.file());
      }
   }

   void applyPreset(String preset) {
      if (!this.isForeign() && HauntedCoreConfig.setPreset(preset)) {
         this.changed.add(HauntedCoreConfig.SPEC);
      }
      this.again();
   }

   void showEverything(boolean everything) {
      this.everything = everything;
      this.scrolled = 0.0;
      this.rebuildWidgets();
   }

   /** Shows everything anew without jumping back to the first line. */
   void again() {
      this.scrolled = this.list == null ? 0.0 : this.list.getScrollAmount();
      this.rebuildWidgets();
   }

   private void reset() {
      if (this.sureToReset) {
         for (MenuSetting setting : this.settings) {
            if (this.mayChange(setting)) {
               this.change(setting, setting.standard());
            }
         }
      }
      this.sureToReset = !this.sureToReset;
      this.again();
   }

   private void choose(MenuCatalog.Entry entry) {
      this.mod = entry;
      lastMod = entry.modId();
      this.sureToReset = false;
      this.showEverything(false);
   }

   @Override
   protected void repositionElements() {
      this.again();
   }

   @Override
   public void removed() {
      for (ModConfigSpec file : this.changed) {
         try {
            if (file.isLoaded()) {
               file.save();
            }
         } catch (RuntimeException e) {
            // A write-protected file must not stop the game. The new values apply until the next start.
            LogUtils.getLogger().warn("Could not save the settings from the menu", e);
         }
      }
      this.changed.clear();
   }

   @Override
   public void onClose() {
      this.minecraft.setScreen(this.before);
   }

   /** One mod in the list, with a dot that shows whether it is on. */
   private final class ModButton extends AbstractButton {
      private final MenuCatalog.Entry entry;
      private final boolean narrow;

      ModButton(int x, int y, int width, MenuCatalog.Entry entry, boolean narrow) {
         super(x, y, width, MOD_HEIGHT - 1, HorrorMenuScreen.this.nameOf(entry));
         this.entry = entry;
         this.narrow = narrow;
      }

      @Override
      public void onPress() {
         if (HorrorMenuScreen.this.mod != this.entry) {
            HorrorMenuScreen.this.choose(this.entry);
         }
      }

      @Override
      protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
         boolean chosen = HorrorMenuScreen.this.mod == this.entry;
         int x = this.getX();
         int y = this.getY();
         if (chosen || this.isHoveredOrFocused()) {
            graphics.fill(x, y, x + this.width, y + this.height, chosen ? 0x26FFFFFF : 0x14FFFFFF);
         }
         if (chosen) {
            graphics.fill(x, y, x + 1, y + this.height, WHITE);
         }
         HorrorMenu.drawIcon(graphics, this.entry.modId(), x + 4, y + 2, 15);
         if (this.narrow) {
            return;
         }
         MenuSetting off = this.entry.off() == null ? null : MenuSetting.find(MenuSetting.of(this.entry.modId()), this.entry.off());
         boolean on = HauntedCoreConfig.isMasterEnabled() && (off == null || Boolean.TRUE.equals(off.get())) || off == null;
         SettingRows.drawShortened(graphics, HorrorMenuScreen.this.font, this.getMessage(), x + 24, y + 6, this.width - 34, on ? WHITE : 0xFF787878);
         if (off != null) {
            graphics.fill(x + this.width - 7, y + 8, x + this.width - 4, y + 11, on ? 0xFF55FF55 : 0xFF6E6E6E);
         }
      }

      @Override
      protected void updateWidgetNarration(NarrationElementOutput output) {
         this.defaultButtonNarrationText(output);
      }
   }
}
