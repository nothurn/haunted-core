package com.horrortricks.hauntedcore.client.menu;

import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.ContainerObjectSelectionList;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

/** The lines with a name on the left and something to click on the right. */
final class SettingList extends ContainerObjectSelectionList<SettingList.Row> {
   static final int ROW_HEIGHT = 22;

   SettingList(Minecraft minecraft, int width, int height, int top, int left) {
      super(minecraft, width, height, top, ROW_HEIGHT);
      this.setX(left);
   }

   void add(Component name, List<? extends AbstractWidget> widgets) {
      this.add(name, widgets, null);
   }

   /** @param comment what the mod says about this setting, shown under the mouse */
   void add(Component name, List<? extends AbstractWidget> widgets, @Nullable String comment) {
      if (comment != null) {
         widgets.forEach(widget -> widget.setTooltip(Tooltip.create(Component.literal(comment))));
      }
      for (AbstractWidget widget : widgets) {
         if (widget instanceof SettingRows.Named named) {
            named.belongsTo(name);
         } else if (widget instanceof EditBox) {
            widget.setMessage(name);
         }
      }
      this.addEntry(new Row(this.minecraft.font, name, List.copyOf(widgets)));
   }

   @Override
   public int getRowWidth() {
      return this.width - 18;
   }

   @Override
   public int getRowLeft() {
      return this.getX() + 8;
   }

   @Override
   protected int getScrollbarPosition() {
      return this.getX() + this.width - 6;
   }

   @Override
   protected void renderListBackground(GuiGraphics graphics) {
      // The panel behind it is enough.
   }

   @Override
   protected void renderListSeparators(GuiGraphics graphics) {
   }

   static final class Row extends ContainerObjectSelectionList.Entry<Row> {
      private final Font font;
      private final Component name;
      private final List<AbstractWidget> widgets;

      private Row(Font font, Component name, List<AbstractWidget> widgets) {
         this.font = font;
         this.name = name;
         this.widgets = widgets;
      }

      @Override
      public void render(GuiGraphics graphics, int index, int top, int left, int width, int height, int mouseX, int mouseY, boolean hovered, float partialTick) {
         int x = left + width;
         for (int i = this.widgets.size() - 1; i >= 0; i--) {
            AbstractWidget widget = this.widgets.get(i);
            x -= widget.getWidth();
            widget.setPosition(x, top);
            widget.render(graphics, mouseX, mouseY, partialTick);
            x -= 4;
         }
         if (this.name != CommonComponents.EMPTY) {
            SettingRows.drawShortened(graphics, this.font, this.name, left, top + 5, x - left - 2, 0xFFFFFFFF);
         }
      }

      @Override
      public List<? extends GuiEventListener> children() {
         return this.widgets;
      }

      @Override
      public List<? extends NarratableEntry> narratables() {
         return this.widgets;
      }
   }
}
