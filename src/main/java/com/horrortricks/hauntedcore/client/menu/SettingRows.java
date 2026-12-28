package com.horrortricks.hauntedcore.client.menu;

import com.horrortricks.hauntedcore.HauntedCoreConfig;
import java.util.List;
import java.util.function.DoubleFunction;
import java.util.function.Predicate;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.MutableComponent;
import org.jetbrains.annotations.Nullable;

/** Turns settings into buttons, sliders and text fields. */
final class SettingRows {
   private static final int HEIGHT = 18;
   private static final String DOTS = "...";
   private static final int TEXT = 0xFFE0E0E0;
   private static final int WRONG = 0xFFFF5555;

   private SettingRows() {
   }

   static void fill(HorrorMenuScreen menu, SettingList list, MenuCatalog.Entry mod, List<MenuSetting> settings, boolean everything) {
      int wide = Math.max(80, Math.min(120, list.getRowWidth() * 2 / 5));
      if (everything) {
         list.add(CommonComponents.EMPTY, List.of(button(Component.translatable("hauntedcore.menu.less"), b -> menu.showEverything(false), 0, 0, list.getRowWidth())));
         for (MenuSetting setting : settings) {
            AbstractWidget widget = setting.name().equals(mod.off()) ? null : plain(menu, setting, wide);
            if (widget != null) {
               list.add(Component.literal(MenuNumbers.readable(setting.name())), List.of(widget), setting.comment());
            }
         }
      } else {
         for (MenuCatalog.Line line : mod.lines()) {
            Component name = Component.translatable("hauntedcore.menu." + mod.modId() + "." + line.label());
            if (line.kind() == MenuCatalog.Kind.PRESETS) {
               list.add(name, presets(menu, list.getRowWidth()));
               continue;
            }
            List<MenuSetting> own = line.settings().stream().map(setting -> MenuSetting.find(settings, setting)).toList();
            // An older version of the mod, or a setting of a world while none is open.
            if (!own.contains(null)) {
               list.add(name, List.of(widget(menu, line, own, wide)));
            }
         }
         if (!settings.isEmpty()) {
            list.add(CommonComponents.EMPTY, List.of(button(Component.translatable("hauntedcore.menu.more"), b -> menu.showEverything(true), 0, 0, list.getRowWidth())));
         }
      }
      if (MenuSetting.needsWorld(mod.modId())) {
         list.add(Component.translatable("hauntedcore.menu.needs_world").withStyle(ChatFormatting.GRAY), List.of());
      }
   }

   private static AbstractWidget widget(HorrorMenuScreen menu, MenuCatalog.Line line, List<MenuSetting> own, int wide) {
      MenuSetting first = own.get(0);
      return switch (line.kind()) {
         case TOGGLE, PRESETS -> toggle(menu, first, CommonComponents.EMPTY, 0, 0, wide);
         case EVERY -> new Slider(menu, first, wide, MenuNumbers.sliderFor(first.number() / first.standardNumber()), slider -> {
            double factor = MenuNumbers.factorAt(slider);
            for (MenuSetting setting : own) {
               menu.change(setting, MenuNumbers.like(MenuNumbers.scaledTicks((long)setting.standardNumber(), factor), setting.standard()));
            }
         }, slider -> time((long)first.number(), (long)own.get(own.size() - 1).number()));
         case RATE -> new Slider(menu, first, wide, MenuNumbers.sliderFor(first.number() / first.standardNumber()),
            slider -> menu.change(first, first.standardNumber() * MenuNumbers.stepped(MenuNumbers.factorAt(slider), 0.05)),
            slider -> percent(first.number() / first.standardNumber()));
         case CHANCE -> chance(menu, first, wide);
         case PERCENT -> number(menu, first, line, wide, 0.05, value -> percent(value));
         case DAYS -> number(menu, first, line, wide, 1.0, value -> Component.translatable(value == 1.0 ? "hauntedcore.menu.day" : "hauntedcore.menu.days", MenuNumbers.write(value)));
         case NUMBER -> number(menu, first, line, wide, 1.0, value -> Component.literal(MenuNumbers.write(value)));
         case TEXT -> text(menu, first, wide, (String)first.get(), text -> set(menu, first, text.trim()), "hauntedcore.menu.random");
         case NAMES -> names(menu, first, wide);
      };
   }

   /** Something for every kind of value there is, or null if it cannot be shown. */
   @Nullable
   private static AbstractWidget plain(HorrorMenuScreen menu, MenuSetting setting, int wide) {
      Object standard = setting.standard();
      if (standard instanceof Boolean) {
         return toggle(menu, setting, CommonComponents.EMPTY, 0, 0, wide);
      } else if (setting.chanceOf() > 0.0) {
         return chance(menu, setting, wide);
      } else if (standard instanceof Number) {
         return text(menu, setting, wide, MenuNumbers.write((Number)setting.get()), text -> {
            Object number = MenuNumbers.read(text, standard);
            return number != null && set(menu, setting, number);
         }, null);
      } else if (standard instanceof String) {
         return text(menu, setting, wide, (String)setting.get(), text -> set(menu, setting, text.trim()), null);
      }
      return standard instanceof List ? names(menu, setting, wide) : null;
   }

   static Button button(Component text, Button.OnPress press, int x, int y, int width) {
      return Button.builder(text, press).bounds(x, y, width, HEIGHT).build();
   }

   static Button toggle(HorrorMenuScreen menu, MenuSetting setting, Component name, int x, int y, int width) {
      Toggle toggle = new Toggle(menu, setting, x, y, width);
      toggle.belongsTo(name);
      return toggle;
   }

   private static Component onOff(MenuSetting setting) {
      boolean on = Boolean.TRUE.equals(setting.get());
      return (on ? CommonComponents.OPTION_ON : CommonComponents.OPTION_OFF).copy().withStyle(on ? ChatFormatting.GREEN : ChatFormatting.GRAY);
   }

   private static List<AbstractWidget> presets(HorrorMenuScreen menu, int rowWidth) {
      int width = Math.min(72, (rowWidth - 60) / 3);
      return List.of(new Preset(menu, "calm", 0.6, width), new Preset(menu, "standard", 1.0, width), new Preset(menu, "relentless", 1.6, width));
   }

   private static AbstractWidget chance(HorrorMenuScreen menu, MenuSetting setting, int wide) {
      double most = setting.chanceOf() > 0.0 ? setting.chanceOf() : 1.0;
      return new Slider(menu, setting, wide, setting.number() / most,
         slider -> menu.change(setting, MenuNumbers.like(MenuNumbers.stepped(slider, 0.01) * most, setting.standard())),
         slider -> percent(setting.number() / most));
   }

   private static AbstractWidget number(HorrorMenuScreen menu, MenuSetting setting, MenuCatalog.Line line, int wide, double step, DoubleFunction<Component> label) {
      double span = line.to() - line.from();
      return new Slider(menu, setting, wide, (setting.number() - line.from()) / span,
         slider -> menu.change(setting, MenuNumbers.like(MenuNumbers.stepped(line.from() + slider * span, step), setting.standard())),
         slider -> label.apply(setting.number()));
   }

   private static AbstractWidget names(HorrorMenuScreen menu, MenuSetting setting, int wide) {
      List<?> now = (List<?>)setting.get();
      return text(menu, setting, wide, String.join(", ", now.stream().map(String::valueOf).toList()),
         text -> set(menu, setting, MenuNumbers.names(text)), "hauntedcore.menu.built_in");
   }

   private static boolean set(HorrorMenuScreen menu, MenuSetting setting, Object wanted) {
      if (!setting.accepts(wanted)) {
         return false;
      }
      menu.change(setting, wanted);
      return true;
   }

   /** @param accept takes the text over and returns false if it is not allowed, then it turns red and the value from before counts again */
   private static EditBox text(HorrorMenuScreen menu, MenuSetting setting, int wide, String now, Predicate<String> accept, @Nullable String hint) {
      EditBox box = new EditBox(Minecraft.getInstance().font, 0, 0, wide, HEIGHT, Component.literal(MenuNumbers.readable(setting.name())));
      // Never shorter than what is already in the file or what somebody pastes, or the rest of it would be lost.
      box.setMaxLength(now.length() + 100_000);
      box.setValue(now);
      box.moveCursorToStart(false);
      if (hint != null) {
         box.setHint(Component.translatable(hint).withStyle(ChatFormatting.DARK_GRAY));
      }
      box.setEditable(menu.mayChange(setting));
      Object before = setting.get();
      String[] last = {now};
      box.setResponder(text -> {
         // A click into the box already counts as a change.
         if (!text.equals(last[0])) {
            last[0] = text;
            boolean allowed = accept.test(text);
            if (!allowed) {
               menu.change(setting, before); // not the half of it that was typed until then
            }
            box.setTextColor(allowed ? TEXT : WRONG);
         }
      });
      return box;
   }

   private static Component percent(double value) {
      return Component.literal(Math.round(value * 100.0) + " %");
   }

   private static Component time(long shortest, long longest) {
      boolean minutes = MenuNumbers.inMinutes(shortest);
      long from = MenuNumbers.shown(shortest, minutes);
      long to = MenuNumbers.shown(Math.max(shortest, longest), minutes);
      String unit = minutes ? "minutes" : "seconds";
      return from == to
         ? Component.translatable("hauntedcore.menu." + unit, from)
         : Component.translatable("hauntedcore.menu." + unit + ".range", from, to);
   }

   static void drawShortened(GuiGraphics graphics, Font font, Component text, int x, int y, int width, int color) {
      if (font.width(text) <= width) {
         graphics.drawString(font, text, x, y, color);
      } else {
         FormattedText start = font.substrByWidth(text, Math.max(0, width - font.width(DOTS)));
         graphics.drawString(font, Language.getInstance().getVisualOrder(FormattedText.composite(start, FormattedText.of(DOTS))), x, y, color);
      }
   }

   /** Says what it belongs to when the game reads the screen out loud. */
   interface Named {
      void belongsTo(Component name);
   }

   private static Component readOut(Component name, Component value) {
      return name == CommonComponents.EMPTY ? value : CommonComponents.optionNameValue(name, value);
   }

   private static final class Toggle extends Button implements Named {
      private Component name = CommonComponents.EMPTY;

      Toggle(HorrorMenuScreen menu, MenuSetting setting, int x, int y, int width) {
         super(x, y, width, HEIGHT, onOff(setting), button -> {
            menu.change(setting, !Boolean.TRUE.equals(setting.get()));
            button.setMessage(onOff(setting));
         }, DEFAULT_NARRATION);
         this.active = menu.mayChange(setting);
      }

      @Override
      public void belongsTo(Component name) {
         this.name = name;
      }

      @Override
      protected MutableComponent createNarrationMessage() {
         return wrapDefaultNarrationMessage(readOut(this.name, this.getMessage()));
      }
   }

   private static final class Slider extends AbstractSliderButton implements Named {
      private final java.util.function.DoubleConsumer change;
      private final DoubleFunction<Component> label;
      private Component name = CommonComponents.EMPTY;

      Slider(HorrorMenuScreen menu, MenuSetting setting, int width, double slider, java.util.function.DoubleConsumer change, DoubleFunction<Component> label) {
         super(0, 0, width, HEIGHT, CommonComponents.EMPTY, MenuNumbers.clamp(slider, 0.0, 1.0));
         this.change = change;
         this.label = label;
         this.active = menu.mayChange(setting);
         this.updateMessage();
      }

      @Override
      protected void updateMessage() {
         this.setMessage(this.label.apply(this.value));
      }

      @Override
      protected void applyValue() {
         this.change.accept(this.value);
      }

      @Override
      public void belongsTo(Component name) {
         this.name = name;
      }

      @Override
      protected MutableComponent createNarrationMessage() {
         return Component.translatable("gui.narrate.slider", readOut(this.name, this.getMessage()));
      }
   }

   /** Calm, normal or relentless. The one that is in use stays lit. */
   private static final class Preset extends Button {
      private final double intensity;

      Preset(HorrorMenuScreen menu, String preset, double intensity, int width) {
         super(0, 0, width, HEIGHT, Component.translatable("hauntedcore.menu.preset." + preset), button -> menu.applyPreset(preset), DEFAULT_NARRATION);
         this.intensity = intensity;
         this.active = !menu.isForeign();
      }

      @Override
      public boolean isHoveredOrFocused() {
         return super.isHoveredOrFocused() || Math.abs(HauntedCoreConfig.getGlobalIntensity() - this.intensity) < 0.01;
      }
   }
}
