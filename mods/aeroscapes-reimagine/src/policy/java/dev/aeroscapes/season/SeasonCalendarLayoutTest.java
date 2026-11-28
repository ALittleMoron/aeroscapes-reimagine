package dev.aeroscapes.season;

import dev.aeroscapes.progression.client.InventoryButtonLayout;
import dev.aeroscapes.season.SeasonRules.CalendarDate;
import dev.aeroscapes.season.SeasonWorldData.StartingSeason;
import dev.aeroscapes.season.client.SeasonCalendarPanel;
import java.util.List;
import net.minecraft.client.gui.navigation.ScreenRectangle;

public final class SeasonCalendarLayoutTest {
  private SeasonCalendarLayoutTest() {}

  public static void main(String[] args) {
    verify();
  }

  public static void verify() {
    var calendar = InventoryButtonLayout.calendarButton();
    require(
        calendar.equals(new ScreenRectangle(80, 21, 12, 12)),
        "The compact inventory rail puts the calendar directly below Nutrients");
    for (var control :
        List.of(
            InventoryButtonLayout.rpgButton(),
            InventoryButtonLayout.nutrientsButton(),
            new ScreenRectangle(76, 61, 20, 20),
            new ScreenRectangle(7, 7, 18, 72),
            new ScreenRectangle(97, 17, 36, 36),
            new ScreenRectangle(104, 61, 20, 18))) {
      require(!calendar.overlaps(control), "The calendar cannot obstruct an inventory control");
    }

    var creative = InventoryButtonLayout.creativeCalendarButton(195);
    require(
        creative.equals(new ScreenRectangle(177, 3, 12, 12)),
        "The creative calendar uses the gap above the scroll bar");
    for (var control :
        List.of(
            new ScreenRectangle(0, -50, 195, 50),
            new ScreenRectangle(6, 6, 165, 9),
            new ScreenRectangle(175, 18, 14, 112),
            new ScreenRectangle(8, 17, 163, 113),
            new ScreenRectangle(173, 112, 16, 16),
            new ScreenRectangle(75, 8, 8, 8))) {
      require(
          !creative.overlaps(control),
          "The creative opener clears tabs, search, slots, and Curios");
    }

    var tooltip = InventoryButtonLayout.calendarTooltipPosition(0, 0, 64);
    var label = new ScreenRectangle(tooltip.x - 4, tooltip.y - 4, 72, 16);
    require(
        !label.overlaps(calendar)
            && !label.overlaps(new ScreenRectangle(77, 62, 16, 16))
            && !label.overlaps(new ScreenRectangle(97, 17, 36, 36))
            && !label.overlaps(new ScreenRectangle(7, 7, 18, 72)),
        "The measured one-line calendar tooltip clears the opener and inventory controls");

    var forced = SeasonCalendarPanel.centered(550, 290, 177, 166);
    require(
        forced.compact() && forced.inventoryLeft() == 177 && forced.bounds().height() == 166,
        "Secondary menus keep their native inventory anchor even when a wider window is available");

    var wide = SeasonCalendarPanel.place(384, 216, 104, 25, 176, 166, true);
    var panel = wide.bounds();
    require(!wide.compact(), "At width 384 the wheel and EMI both fit");
    require(
        panel.left() >= 2
            && panel.right() <= wide.inventoryLeft() - 4
            && wide.inventoryLeft() + 176 + 42 <= 384
            && panel.height() == 166,
        "The wheel reserves its own rectangle and usable EMI space");
    var alreadyFit = SeasonCalendarPanel.place(502, 282, 163, 58, 176, 166, true);
    require(
        !alreadyFit.compact() && alreadyFit.inventoryLeft() == 163,
        "A wide inventory stays anchored");
    var compact = SeasonCalendarPanel.place(320, 180, 72, 7, 176, 166, true);
    require(
        compact.compact() && compact.inventoryLeft() == 72 && compact.bounds().left() == 91,
        "Narrow layout centers the modal and keeps the inventory position");
    var shortView = SeasonCalendarPanel.place(320, 130, 72, -18, 176, 166, true);
    require(
        shortView.compact() && shortView.bounds().top() == 2 && shortView.bounds().bottom() == 128,
        "The compact calendar fits short windows");

    var seasons = StartingSeason.values();
    for (var season : seasons) {
      var center = SeasonCalendarPanel.anchor(season);
      require(
          Math.abs(center.x()) == 21 && Math.abs(center.y()) == 25,
          "Label anchors mirror across both axes");
      double x = Math.abs(center.x());
      double y = Math.abs(center.y());
      double halfWidth = SeasonCalendarPanel.LABEL_WIDTH / 2.0;
      double halfHeight = SeasonCalendarPanel.LABEL_HEIGHT / 2.0;
      require(
          Math.hypot(x - halfWidth, y - halfHeight) >= SeasonCalendarPanel.INNER_RADIUS + 3
              && Math.hypot(x + halfWidth, y + halfHeight)
                  <= SeasonCalendarPanel.OUTER_RIM_INNER_RADIUS - 3,
          "Labels stay between the inner and outer rims");
    }

    int termDays = 15;
    for (int index = 0; index < seasons.length; index++) {
      int first = index * 6 * termDays;
      require(
          SeasonCalendarPanel.season(new CalendarDate(first, termDays)) == seasons[index],
          "First day enters the correct season");
      require(
          SeasonCalendarPanel.season(new CalendarDate(first + 6 * termDays - 1, termDays))
              == seasons[index],
          "Last day stays in its season");
    }
    for (int day = 0; day < 24 * termDays; day++) {
      var marker = SeasonCalendarPanel.marker(new CalendarDate(day, termDays));
      require(
          Math.hypot(marker.x(), marker.y()) - SeasonCalendarPanel.DIAMOND_RADIUS
              > SeasonCalendarPanel.OUTER_RADIUS + 2,
          "The diamond remains outside the wheel and all four labels");
    }
    var spring = new CalendarDate(0, 7);
    require(
        SeasonCalendarPanel.daysLeft(spring) == 42
            && SeasonCalendarPanel.daysLeft(new CalendarDate(41, 7)) == 1
            && SeasonCalendarPanel.daysLeft(new CalendarDate(42, 7)) == 42
            && SeasonCalendarPanel.daysLeft(new CalendarDate(167, 7)) == 1,
        "Day counts use the configured term length through season and year boundaries");
    var diamond = SeasonCalendarPanel.marker(spring);
    for (float scale : List.of(1f, 0.65f)) {
      int centerX = 97;
      int centerY = 83;
      double markerX = centerX + (diamond.x() + 0.5) * scale;
      double markerY = centerY + (diamond.y() + 0.5) * scale;
      require(
          SeasonCalendarPanel.markerHovered(diamond, centerX, centerY, scale, markerX, markerY)
              && !SeasonCalendarPanel.markerHovered(
                  diamond, centerX, centerY, scale, centerX, centerY)
              && !SeasonCalendarPanel.markerHovered(
                  diamond, centerX, centerY, scale, markerX + 6 * scale, markerY),
          "The diamond hit area follows the drawn marker in both calendar layouts");
    }
    var newYear = new CalendarDate(24 * termDays, termDays);
    require(
        SeasonCalendarPanel.season(newYear) == StartingSeason.SPRING
            && SeasonCalendarPanel.marker(newYear)
                .equals(SeasonCalendarPanel.marker(new CalendarDate(0, termDays))),
        "The displayed year wraps to spring");
  }

  private static void require(boolean condition, String message) {
    if (!condition) throw new AssertionError(message);
  }
}
