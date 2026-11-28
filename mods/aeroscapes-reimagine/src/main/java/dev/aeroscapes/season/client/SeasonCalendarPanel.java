package dev.aeroscapes.season.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.aeroscapes.progression.client.AtlasProgressionWidgets;
import dev.aeroscapes.progression.client.InventoryButtonLayout;
import dev.aeroscapes.season.SeasonRules.CalendarDate;
import dev.aeroscapes.season.SeasonWorldData.StartingSeason;
import dev.emi.emi.config.EmiConfig;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.ModList;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;

public final class SeasonCalendarPanel extends AbstractWidget {
  private static final ResourceLocation WHEEL =
      ResourceLocation.parse("aeroscapes_reimagine:textures/gui/season/season_wheel.png");
  private static final int PANEL_WIDTH = 138;
  private static final int PANEL_HEIGHT = 166;
  private static final int PANEL_GAP = 4;
  private static final int SCREEN_MARGIN = 2;
  private static final int EMI_ROOM = 42;
  private static final int WHEEL_SIZE = 100;
  private static final int TITLE_HEIGHT = 26;
  private static final int GOLD = 0xfff3cc88;
  private static final StartingSeason[] SEASONS = StartingSeason.values();

  public static final int OUTER_RADIUS = 50;
  public static final int OUTER_RIM_INNER_RADIUS = 48;
  public static final int INNER_RADIUS = 18;
  public static final int DIAMOND_RADIUS = 4;
  public static final int LABEL_WIDTH = 25;
  public static final int LABEL_HEIGHT = 9;
  private static final int MARKER_ORBIT = 57;

  private final AbstractContainerScreen<?> screen;
  private final Set<Integer> capturedButtons = new HashSet<>();
  private Layout layout;
  private int naturalLeft;
  private int adjustedLeft;
  private boolean shifted;

  SeasonCalendarPanel(AbstractContainerScreen<?> screen) {
    super(0, 0, PANEL_WIDTH, screen.getYSize(), SeasonClient.text("calendar"));
    this.screen = screen;
    visible = false;
    active = false;
  }

  void update() {
    if (SeasonClient.isOpen(screen) && SeasonClient.recipeBookVisible(screen)) {
      SeasonClient.close(screen);
      return;
    }
    int currentLeft = screen.getGuiLeft();
    if (shifted && currentLeft != adjustedLeft) shifted = false;
    int originalLeft = shifted ? naturalLeft : currentLeft;
    if (!SeasonClient.isOpen(screen)) {
      restore();
      visible = false;
      layout = null;
      return;
    }
    visible = true;
    if (screen instanceof InventoryScreen inventory) {
      layout =
          place(
              screen.width,
              screen.height,
              originalLeft,
              screen.getGuiTop(),
              screen.getXSize(),
              screen.getYSize(),
              ModList.get().isLoaded("emi") && EmiConfig.enabled);
      if (layout.compact()) {
        restore();
      } else if (layout.inventoryLeft() != currentLeft) {
        naturalLeft = originalLeft;
        adjustedLeft = layout.inventoryLeft();
        InventoryButtonLayout.moveInventory(inventory, adjustedLeft, this);
        shifted = true;
      }
    } else {
      layout = centered(screen.width, screen.height, currentLeft, PANEL_HEIGHT);
    }
    setPosition(layout.bounds().left(), layout.bounds().top());
    setWidth(layout.bounds().width());
    setHeight(layout.bounds().height());
  }

  private void restore() {
    if (shifted && screen instanceof InventoryScreen inventory) {
      InventoryButtonLayout.moveInventory(inventory, naturalLeft, this);
      shifted = false;
    }
  }

  boolean compact() {
    return layout != null && layout.compact();
  }

  boolean acceptsPointer(double x, double y) {
    return visible && (compact() || inside(layout.bounds(), x, y));
  }

  public @Nullable ScreenRectangle exclusion() {
    return visible ? layout.bounds() : null;
  }

  void capture(int button) {
    capturedButtons.add(button);
  }

  boolean captured(int button) {
    return capturedButtons.contains(button);
  }

  boolean release(int button) {
    return capturedButtons.remove(button);
  }

  boolean hitClose(double mouseX, double mouseY) {
    return compact() && inside(closeButton(), mouseX, mouseY);
  }

  private ScreenRectangle closeButton() {
    return new ScreenRectangle(getRight() - 17, getY() + 7, 11, 11);
  }

  private static boolean inside(ScreenRectangle bounds, double x, double y) {
    return x >= bounds.left() && y >= bounds.top() && x < bounds.right() && y < bounds.bottom();
  }

  @Override
  public void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
    if (visible && !compact()) renderCalendar(graphics, mouseX, mouseY);
  }

  void renderCompact(GuiGraphics graphics, int mouseX, int mouseY) {
    graphics.pose().pushPose();
    graphics.pose().translate(0, 0, 500);
    graphics.fill(0, 0, screen.width, screen.height, 0xaa0a111c);
    renderCalendar(graphics, mouseX, mouseY);
    graphics.pose().popPose();
  }

  @Override
  protected void updateWidgetNarration(NarrationElementOutput output) {
    output.add(NarratedElementType.TITLE, getMessage());
    if (compact()) output.add(NarratedElementType.USAGE, SeasonClient.text("calendar_close"));
  }

  private void renderCalendar(GuiGraphics graphics, int mouseX, int mouseY) {
    var font = Minecraft.getInstance().font;
    int centerX = getX() + width / 2;
    AtlasProgressionWidgets.panel(graphics, getX(), getY(), width, height);
    int titleRoom = width - (compact() ? 42 : 16);
    drawLabel(graphics, getMessage(), centerX, getY() + 14, titleRoom, 9, GOLD);
    if (compact()) {
      var close = closeButton();
      boolean hovered = hitClose(mouseX, mouseY);
      graphics.fill(
          close.left(),
          close.top(),
          close.right(),
          close.bottom(),
          hovered ? 0xff715a3f : 0xff35495f);
      graphics.drawCenteredString(font, "×", close.left() + 5, close.top() + 2, GOLD);
      if (hovered)
        graphics.renderTooltip(font, SeasonClient.text("calendar_close"), mouseX, mouseY);
    }
    var date = SeasonClient.date();
    if (date.isEmpty()) {
      drawLabel(
          graphics,
          SeasonClient.text("calendar_unavailable"),
          centerX,
          getY() + (height + TITLE_HEIGHT) / 2,
          width - 16,
          9,
          0xffc2d0e0);
      return;
    }

    float scale = Math.min(1, Math.min(width - 10, height - TITLE_HEIGHT - 8) / 122f);
    int centerY = getY() + (height + TITLE_HEIGHT) / 2;
    graphics.pose().pushPose();
    graphics.pose().translate(centerX, centerY, 0);
    graphics.pose().scale(scale, scale, 1);
    graphics.blit(
        WHEEL,
        -WHEEL_SIZE / 2,
        -WHEEL_SIZE / 2,
        0,
        0,
        WHEEL_SIZE,
        WHEEL_SIZE,
        WHEEL_SIZE,
        WHEEL_SIZE);
    CalendarDate current = date.get();
    StartingSeason season = season(current);
    Point diamond = marker(current);
    drawMarkers(graphics, season.ordinal(), diamond);
    for (StartingSeason label : SEASONS) {
      Point anchor = anchor(label);
      drawLabel(
          graphics,
          StartingSeasonControl.caption(label),
          anchor.x(),
          anchor.y(),
          LABEL_WIDTH,
          LABEL_HEIGHT,
          label == season ? GOLD : 0xfff0f1e9);
    }
    drawLabel(
        graphics, StartingSeasonControl.caption(season), 0, 0, LABEL_WIDTH, LABEL_HEIGHT, GOLD);
    graphics.pose().popPose();
    if (markerHovered(diamond, centerX, centerY, scale, mouseX, mouseY)) {
      graphics.renderTooltip(
          font,
          List.of(
              StartingSeasonControl.caption(season),
              SeasonClient.text("calendar_days_left", daysLeft(current))),
          Optional.empty(),
          mouseX,
          mouseY);
    }
  }

  public static boolean markerHovered(
      Point diamond, int centerX, int centerY, float scale, double mouseX, double mouseY) {
    if (scale <= 0) return false;
    double x = (mouseX - centerX) / scale - diamond.x() - 0.5;
    double y = (mouseY - centerY) / scale - diamond.y() - 0.5;
    return Math.abs(x) + Math.abs(y) <= DIAMOND_RADIUS + 1;
  }

  public static int daysLeft(CalendarDate date) {
    int daysPerSeason = 6 * date.daysPerTerm();
    return daysPerSeason - Math.floorMod(date.dayOfYear(), daysPerSeason);
  }

  private static void drawLabel(
      GuiGraphics graphics, Component label, int x, int y, int maxWidth, int maxHeight, int color) {
    var font = Minecraft.getInstance().font;
    // Include the shadow when fitting and centering the visible text.
    int inkWidth = font.width(label) + 1;
    int inkHeight = font.lineHeight + 1;
    float scale = Math.min(1, Math.min((float) maxWidth / inkWidth, (float) maxHeight / inkHeight));
    graphics.pose().pushPose();
    graphics.pose().translate(x - inkWidth * scale / 2f, y - inkHeight * scale / 2f, 0);
    graphics.pose().scale(scale, scale, 1);
    graphics.drawString(font, label, 0, 0, color, true);
    graphics.pose().popPose();
  }

  private static void drawMarkers(GuiGraphics graphics, int quarter, Point marker) {
    var buffer = graphics.bufferSource().getBuffer(RenderType.gui());
    var pose = graphics.pose().last().pose();
    Point previous = null;
    for (int bearing = 4; bearing <= 86; bearing++) {
      Point point = radial(quarter * 90 + bearing, OUTER_RIM_INNER_RADIUS);
      if (!point.equals(previous)) {
        fillSpan(buffer, pose, point.x(), point.y(), point.x() + 1, GOLD);
        previous = point;
      }
    }
    for (int y = -DIAMOND_RADIUS; y <= DIAMOND_RADIUS; y++) {
      int half = DIAMOND_RADIUS - Math.abs(y);
      fillSpan(buffer, pose, marker.x() - half, marker.y() + y, marker.x() + half + 1, 0xffa5673a);
    }
    for (int y = -2; y <= 2; y++) {
      int half = 2 - Math.abs(y);
      fillSpan(buffer, pose, marker.x() - half, marker.y() + y, marker.x() + half + 1, GOLD);
    }
    graphics.flush();
  }

  private static void fillSpan(
      VertexConsumer buffer, Matrix4f pose, int left, int y, int right, int color) {
    buffer.addVertex(pose, right, y + 1, 0).setColor(color);
    buffer.addVertex(pose, right, y, 0).setColor(color);
    buffer.addVertex(pose, left, y, 0).setColor(color);
    buffer.addVertex(pose, left, y + 1, 0).setColor(color);
  }

  public static Layout place(
      int width,
      int height,
      int naturalLeft,
      int top,
      int inventoryWidth,
      int inventoryHeight,
      boolean emi) {
    int left = Math.max(naturalLeft, PANEL_WIDTH + PANEL_GAP + SCREEN_MARGIN);
    int rightRoom = emi ? EMI_ROOM : 0;
    if (left + inventoryWidth + rightRoom + SCREEN_MARGIN <= width
        && top >= SCREEN_MARGIN
        && top + inventoryHeight <= height - SCREEN_MARGIN) {
      return new Layout(
          left,
          new ScreenRectangle(left - PANEL_WIDTH - PANEL_GAP, top, PANEL_WIDTH, inventoryHeight),
          false);
    }
    return centered(width, height, naturalLeft, inventoryHeight);
  }

  public static Layout centered(int width, int height, int inventoryLeft, int preferredHeight) {
    int panelWidth = Math.min(PANEL_WIDTH, width - 2 * SCREEN_MARGIN);
    int panelHeight = Math.min(preferredHeight, height - 2 * SCREEN_MARGIN);
    return new Layout(
        inventoryLeft,
        new ScreenRectangle(
            (width - panelWidth) / 2, (height - panelHeight) / 2, panelWidth, panelHeight),
        true);
  }

  public static Point anchor(StartingSeason season) {
    return switch (season) {
      case SPRING -> new Point(21, -25);
      case SUMMER -> new Point(21, 25);
      case AUTUMN -> new Point(-21, 25);
      case WINTER -> new Point(-21, -25);
    };
  }

  public static StartingSeason season(CalendarDate date) {
    return SEASONS[
        Math.floorMod(date.dayOfYear(), 24 * date.daysPerTerm()) / (6 * date.daysPerTerm())];
  }

  public static Point marker(CalendarDate date) {
    return radial(date.dayOfYear() * 360.0 / (24 * date.daysPerTerm()), MARKER_ORBIT);
  }

  private static Point radial(double degrees, int radius) {
    double radians = Math.toRadians(degrees);
    return new Point(
        (int) Math.round(radius * Math.sin(radians)),
        (int) Math.round(-radius * Math.cos(radians)));
  }

  public record Point(int x, int y) {}

  public record Layout(int inventoryLeft, ScreenRectangle bounds, boolean compact) {}
}
