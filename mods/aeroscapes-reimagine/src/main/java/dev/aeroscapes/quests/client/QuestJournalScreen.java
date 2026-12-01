package dev.aeroscapes.quests.client;

import dev.aeroscapes.inventory.InventoryNavigation;
import dev.aeroscapes.progression.client.AtlasProgressionWidgets;
import dev.aeroscapes.progression.client.ScrollViewport;
import dev.aeroscapes.quests.QuestJournalProtocol.Abandon;
import dev.aeroscapes.quests.QuestJournalProtocol.Active;
import dev.aeroscapes.quests.QuestJournalProtocol.Key;
import dev.aeroscapes.quests.QuestJournalProtocol.Recent;
import dev.aeroscapes.quests.QuestJournalProtocol.Request;
import dev.aeroscapes.quests.QuestJournalProtocol.Result;
import dev.aeroscapes.quests.QuestJournalProtocol.Snapshot;
import dev.aeroscapes.quests.QuestJournalProtocol.Source;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.network.PacketDistributor;

public final class QuestJournalScreen extends Screen {
  private static final String PREFIX = "aeroscapes_reimagine.journal.";
  private static final int GOLD = 0xffe9c084;
  private static final int TEXT = 0xffd6e0eb;
  private static final int MUTED = 0xff9bb2c8;
  private static final int GREEN = 0xffb8d893;
  private static final int RED = 0xfff6b0a3;
  private static final int ROW_HEIGHT = 29;
  private static final int LINE_HEIGHT = 11;
  private static final int UPDATE_INTERVAL = 30;
  private static int nextSequence;

  private final Screen parent;
  private final ScrollViewport detailsScroll = new ScrollViewport();
  private List<Active> active = List.of();
  private List<Recent> history = List.of();
  private List<Active> shown = List.of();
  private List<Recent> shownHistory = List.of();
  @Nullable private Source filter;
  @Nullable private Key selected;
  @Nullable private Key confirm;
  private Result actionResult = Result.NONE;
  private boolean recent;
  private boolean loaded;
  private boolean cancelPending;
  private boolean refreshPending;
  private int sequence;
  private int updateTicks;
  private int page;
  private int rowsPerPage;
  private int left, top, panelWidth, panelHeight, listX, listY, listWidth, bodyHeight, detailsX;
  private int detailsWidth, footerY, detailBottom;

  private QuestJournalScreen(Screen parent) {
    super(text("title"));
    this.parent = parent;
  }

  public static Component label() {
    return text("button");
  }

  public static boolean available() {
    var connection = Minecraft.getInstance().getConnection();
    return connection != null && connection.hasChannel(Request.TYPE);
  }

  public static void open(Screen parent) {
    if (available()) Minecraft.getInstance().setScreen(new QuestJournalScreen(parent));
  }

  public static void receive(Snapshot snapshot) {
    if (Minecraft.getInstance().screen instanceof QuestJournalScreen screen
        && screen.sequence == snapshot.sequence()) screen.update(snapshot);
  }

  @Override
  public void added() {
    request();
  }

  private void request() {
    updateTicks = 0;
    if (available()) {
      sequence = ++nextSequence;
      refreshPending = true;
      PacketDistributor.sendToServer(new Request(sequence));
    }
  }

  @Override
  public void tick() {
    updateTicks++;
    if (cancelPending && updateTicks >= 4 * UPDATE_INTERVAL) {
      cancelPending = false;
      actionResult = Result.UNAVAILABLE;
      rebuildWidgets();
    }
    int wait = refreshPending ? 4 * UPDATE_INTERVAL : UPDATE_INTERVAL;
    if (!cancelPending && updateTicks >= wait) request();
  }

  private void update(Snapshot snapshot) {
    refreshPending = false;
    if (snapshot.actionResult() != Result.NONE) {
      actionResult = snapshot.actionResult();
      cancelPending = false;
    } else if (loaded && active.equals(snapshot.active()) && history.equals(snapshot.recent())) {
      return;
    }
    loaded = true;
    active = snapshot.active();
    history = snapshot.recent();
    rebuildWidgets();
  }

  @Override
  protected void init() {
    panelWidth = Math.min(460, width - 8);
    panelHeight = Math.min(246, height - 8);
    left = (width - panelWidth) / 2;
    top = (height - panelHeight) / 2;
    listX = left + 9;
    listY = top + 51 + (actionResult == Result.NONE ? 0 : 14);
    footerY = top + panelHeight - 25;
    bodyHeight = footerY - listY - 5;
    listWidth = (panelWidth - 24) * 2 / 5;
    detailsX = listX + listWidth + 5;
    detailsWidth = left + panelWidth - 9 - detailsX;
    shown = active.stream().filter(entry -> includes(entry.key().source())).toList();
    shownHistory = history.stream().filter(entry -> includes(entry.source())).toList();

    if (confirm != null) {
      confirmationControls();
      return;
    }
    button(Component.literal("×"), left + panelWidth - 24, top + 8, 15, 15, this::onClose);
    filterControls();
    int innerWidth = panelWidth - 18;
    int half = (innerWidth - 4) / 2;
    button(CommonComponents.GUI_BACK, listX, footerY, half, 18, this::onClose);
    button(
        text(recent ? "active" : "recent"),
        listX + half + 4,
        footerY,
        innerWidth - half - 4,
        18,
        () -> {
          recent = !recent;
          page = 0;
          rebuildWidgets();
        });

    if (recent) {
      pagination(shownHistory.size(), innerWidth);
      return;
    }
    if (selectedActive() == null) selected = shown.isEmpty() ? null : shown.getFirst().key();
    pagination(shown.size(), listWidth);
    for (int index = firstRow(); index < lastRow(shown.size()); index++) {
      Active entry = shown.get(index);
      Button.Builder builder =
          Button.builder(
                  entry.title().copy().append(CommonComponents.SPACE).append(entry.status()),
                  ignored -> select(entry.key()))
              .bounds(listX, listY + (index - firstRow()) * ROW_HEIGHT, listWidth, ROW_HEIGHT - 3)
              .tooltip(Tooltip.create(entry.title()));
      addRenderableWidget(new QuestRow(builder, entry));
    }

    var entry = selectedActive();
    detailBottom = listY + bodyHeight - 7;
    if (entry != null && entry.canAbandon()) {
      detailBottom -= 22;
      Button action =
          button(
              text(entry.key().source() == Source.FREIGHT ? "cancel_contract" : "abandon"),
              detailsX + 6,
              detailBottom + 3,
              detailsWidth - 12,
              18,
              () -> {
                confirm = entry.key();
                rebuildWidgets();
              });
      action.active = !cancelPending;
    }
  }

  private void filterControls() {
    int available = panelWidth - 30;
    for (int index = 0; index <= Source.values().length; index++) {
      Source source = index == 0 ? null : Source.values()[index - 1];
      int start = available * index / 4;
      int end = available * (index + 1) / 4;
      var name = source == null ? text("all") : sourceName(source);
      Button.Builder builder =
          Button.builder(
                  name,
                  ignored -> {
                    if (filter == source) return;
                    filter = source;
                    selected = null;
                    page = 0;
                    detailsScroll.reset();
                    rebuildWidgets();
                  })
              .bounds(listX + start + index * 4, top + 27, end - start, 18)
              .tooltip(Tooltip.create(name));
      addRenderableWidget(new SourceChoice(builder, source == filter));
    }
  }

  private boolean includes(Source source) {
    return filter == null || filter == source;
  }

  private int firstRow() {
    return page * rowsPerPage;
  }

  private int lastRow(int size) {
    return Math.min(size, firstRow() + rowsPerPage);
  }

  private void pagination(int size, int availableWidth) {
    rowsPerPage = Math.max(1, bodyHeight / ROW_HEIGHT);
    if (rowsPerPage < size) rowsPerPage = Math.max(1, (bodyHeight - 19) / ROW_HEIGHT);
    int pages = Math.max(1, (size + rowsPerPage - 1) / rowsPerPage);
    page = Math.clamp(page, 0, pages - 1);
    if (pages == 1) return;
    int y = listY + bodyHeight - 18;
    button(Component.literal("‹"), listX, y, 20, 17, () -> showPage(page - 1)).active = page > 0;
    button(Component.literal("›"), listX + availableWidth - 20, y, 20, 17, () -> showPage(page + 1))
            .active =
        page + 1 < pages;
  }

  private void showPage(int value) {
    page = value;
    if (!recent && firstRow() < shown.size()) selected = shown.get(firstRow()).key();
    detailsScroll.reset();
    rebuildWidgets();
  }

  private void select(Key key) {
    selected = key;
    detailsScroll.reset();
    actionResult = Result.NONE;
    rebuildWidgets();
  }

  @Nullable
  private Active selectedActive() {
    for (Active entry : shown) {
      if (entry.key().equals(selected)) return entry;
    }
    return null;
  }

  private void confirmationControls() {
    int y = top + panelHeight / 2 + 16;
    int half = (panelWidth - 28) / 2;
    var keep =
        button(
            text("keep"),
            left + 12,
            y,
            half,
            18,
            () -> {
              confirm = null;
              rebuildWidgets();
            });
    button(
        text(confirm.source() == Source.FREIGHT ? "cancel_contract" : "abandon"),
        left + 16 + half,
        y,
        half,
        18,
        this::commitAbandonment);
    setInitialFocus(keep);
  }

  private void commitAbandonment() {
    Key key = confirm;
    confirm = null;
    if (key != null && available()) {
      sequence = ++nextSequence;
      PacketDistributor.sendToServer(new Abandon(sequence, key));
      updateTicks = 0;
      cancelPending = true;
      refreshPending = false;
      actionResult = Result.NONE;
    }
    rebuildWidgets();
  }

  private Button button(Component label, int x, int y, int w, int h, Runnable action) {
    return addRenderableWidget(
        Button.builder(label, ignored -> action.run())
            .bounds(x, y, w, h)
            .tooltip(Tooltip.create(label))
            .build());
  }

  @Override
  public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
    renderTransparentBackground(graphics);
    AtlasProgressionWidgets.panel(graphics, left, top, panelWidth, panelHeight);
    graphics.drawString(font, getTitle(), left + 9, top + 12, GOLD, false);
    if (confirm != null) {
      renderConfirmation(graphics);
    } else if (!loaded) {
      graphics.drawString(font, text("loading"), listX, listY + 9, MUTED, false);
    } else {
      if (actionResult != Result.NONE) {
        Detail feedback = actionFeedback();
        line(graphics, feedback.text(), listX, top + 51, panelWidth - 18, feedback.color());
      }
      if (recent) renderHistory(graphics);
      else renderActive(graphics);
    }
  }

  private void renderConfirmation(GuiGraphics graphics) {
    var message = text(confirm.source() == Source.FREIGHT ? "confirm_freight" : "confirm_abandon");
    int y = Math.max(top + 31, top + panelHeight / 2 - 25);
    for (var line : font.split(message, panelWidth - 24)) {
      graphics.drawString(font, line, left + 12, y, TEXT, false);
      y += LINE_HEIGHT;
    }
  }

  private void renderHistory(GuiGraphics graphics) {
    if (shownHistory.isEmpty()) {
      graphics.drawString(font, text("no_recent"), listX, listY + 9, MUTED, false);
      return;
    }
    for (int index = firstRow(); index < lastRow(shownHistory.size()); index++) {
      Recent entry = shownHistory.get(index);
      int y = listY + (index - firstRow()) * ROW_HEIGHT;
      cell(graphics, listX, y, panelWidth - 18, ROW_HEIGHT - 3, false);
      line(graphics, entry.title(), listX + 5, y + 4, panelWidth - 28, TEXT);
      line(
          graphics,
          sourceName(entry.source()).copy().append(" · ").append(entry.result()),
          listX + 5,
          y + 15,
          panelWidth - 28,
          entry.completed() ? GREEN : RED);
    }
  }

  private void renderActive(GuiGraphics graphics) {
    if (shown.isEmpty()) {
      graphics.drawString(font, text("no_active"), listX, listY + 9, MUTED, false);
      return;
    }
    Active entry = selectedActive();
    if (entry == null) return;
    AtlasProgressionWidgets.panel(graphics, detailsX, listY, detailsWidth, bodyHeight);
    int x = detailsX + 7, y = listY + 7, contentWidth = detailsWidth - 15;
    graphics.renderItem(icon(entry.key().source()), x, y);
    line(graphics, entry.title(), x + 20, y + 1, contentWidth - 20, GOLD);
    line(
        graphics,
        sourceName(entry.key().source()).copy().append(" · ").append(entry.status()),
        x + 20,
        y + 12,
        contentWidth - 20,
        MUTED);
    y += 26;
    var paragraphs = new ArrayList<Detail>();
    paragraphs.add(new Detail(entry.objective(), TEXT));
    paragraphs.add(new Detail(entry.progress(), MUTED));
    paragraphs.add(new Detail(entry.nextStep(), MUTED));
    entry
        .location()
        .ifPresent(location -> paragraphs.add(new Detail(locationText(location), MUTED)));
    paragraphs.add(new Detail(entry.unavailableReason(), MUTED));

    int bar = entry.required() > 0 ? 7 : 0;
    int contentHeight = bar;
    for (Detail paragraph : paragraphs) {
      if (!paragraph.text().getString().isEmpty())
        contentHeight += font.split(paragraph.text(), contentWidth - 3).size() * LINE_HEIGHT + 3;
    }
    if (detailBottom <= y) return;
    detailsScroll.resize(contentHeight, detailBottom - y);
    graphics.enableScissor(x, y, x + contentWidth, detailBottom);
    int offsetY = y - (int) detailsScroll.offset();
    if (bar != 0) {
      graphics.fill(x, offsetY, x + contentWidth - 4, offsetY + 3, 0xff32455a);
      int fill =
          (int)
              ((long) (contentWidth - 4)
                  * Math.clamp(entry.current(), 0, entry.required())
                  / entry.required());
      graphics.fill(x, offsetY, x + fill, offsetY + 3, GREEN);
      offsetY += bar;
    }
    for (Detail paragraph : paragraphs) {
      if (paragraph.text().getString().isEmpty()) continue;
      for (var line : font.split(paragraph.text(), contentWidth - 3)) {
        graphics.drawString(font, line, x, offsetY, paragraph.color(), false);
        offsetY += LINE_HEIGHT;
      }
      offsetY += 3;
    }
    graphics.disableScissor();
    if (detailsScroll.maximum() > 0) {
      int thumb = y + detailsScroll.thumbPosition();
      graphics.fill(
          x + contentWidth - 2, thumb, x + contentWidth, thumb + detailsScroll.thumbSize(), MUTED);
    }
  }

  private Detail actionFeedback() {
    boolean abandoned = actionResult == Result.ABANDONED;
    return new Detail(
        text(abandoned ? "abandoned" : "action_unavailable"), abandoned ? GREEN : RED);
  }

  private Component locationText(GlobalPos location) {
    var pos = location.pos();
    var coordinates = text("location", pos.getX(), pos.getY(), pos.getZ());
    if (minecraft.level != null && !location.dimension().equals(minecraft.level.dimension()))
      coordinates.append(" · ").append(location.dimension().location().toString());
    return coordinates;
  }

  private void line(GuiGraphics graphics, Component value, int x, int y, int w, int color) {
    graphics.drawString(
        font, font.substrByWidth(value, Math.max(0, w)).getString(), x, y, color, false);
  }

  private static void cell(GuiGraphics graphics, int x, int y, int w, int h, boolean highlighted) {
    graphics.fill(x, y, x + w, y + h, 0xff111b29);
    graphics.renderOutline(x, y, w, h, highlighted ? GOLD : 0xff3d536d);
  }

  private static ItemStack icon(Source source) {
    return new ItemStack(
        switch (source) {
          case RESIDENTS -> Items.EMERALD;
          case FREIGHT -> Items.COMPASS;
          case RESCUES -> Items.LANTERN;
        });
  }

  private static Component sourceName(Source source) {
    return text(source.name().toLowerCase(Locale.ROOT));
  }

  private static MutableComponent text(String key, Object... arguments) {
    return Component.translatable(PREFIX + key, arguments);
  }

  @Override
  public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
    if (confirm != null || mouseY < listY || mouseY >= listY + bodyHeight || vertical == 0)
      return super.mouseScrolled(mouseX, mouseY, horizontal, vertical);
    if (!recent && mouseX >= detailsX && mouseX < detailsX + detailsWidth) {
      detailsScroll.wheel(vertical);
      return true;
    }
    int size = recent ? shownHistory.size() : shown.size();
    int next = page + (vertical > 0 ? -1 : 1);
    if (mouseX >= listX
        && mouseX < (recent ? left + panelWidth - 9 : detailsX)
        && next >= 0
        && next * rowsPerPage < size) {
      showPage(next);
      return true;
    }
    return super.mouseScrolled(mouseX, mouseY, horizontal, vertical);
  }

  @Override
  public boolean isPauseScreen() {
    return false;
  }

  @Override
  public void onClose() {
    if (confirm != null) {
      confirm = null;
      rebuildWidgets();
    } else {
      InventoryNavigation.returnTo(parent);
    }
  }

  private record Detail(Component text, int color) {}

  private final class SourceChoice extends Button {
    private final boolean chosen;

    private SourceChoice(Builder builder, boolean chosen) {
      super(builder);
      this.chosen = chosen;
    }

    @Override
    protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
      cell(graphics, getX(), getY(), getWidth(), getHeight(), chosen || isHoveredOrFocused());
      var name = font.substrByWidth(getMessage(), Math.max(0, getWidth() - 8)).getString();
      graphics.drawCenteredString(
          font, name, getX() + getWidth() / 2, getY() + 5, chosen ? GOLD : TEXT);
    }
  }

  private final class QuestRow extends Button {
    private final Active entry;

    private QuestRow(Builder builder, Active entry) {
      super(builder);
      this.entry = entry;
    }

    @Override
    protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
      cell(
          graphics,
          getX(),
          getY(),
          getWidth(),
          getHeight(),
          isHoveredOrFocused() || entry.key().equals(selected));
      line(graphics, entry.title(), getX() + 5, getY() + 4, getWidth() - 10, TEXT);
      line(
          graphics,
          sourceName(entry.key().source()).copy().append(" · ").append(entry.status()),
          getX() + 5,
          getY() + 15,
          getWidth() - 10,
          MUTED);
    }
  }
}
