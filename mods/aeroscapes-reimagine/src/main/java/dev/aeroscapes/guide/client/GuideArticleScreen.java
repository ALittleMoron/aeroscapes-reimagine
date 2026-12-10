package dev.aeroscapes.guide.client;

import com.klikli_dev.modonomicon.book.entries.BookContentEntry;
import com.klikli_dev.modonomicon.client.gui.BookGuiManager;
import com.klikli_dev.modonomicon.client.gui.book.entry.BookEntryDoublePageScreen;
import dev.aeroscapes.guide.FieldGuide;
import dev.aeroscapes.guide.FieldGuide.RewardStatus;
import dev.aeroscapes.guide.FieldGuideNetwork.ThermometerRequest;
import dev.aeroscapes.inventory.AccessoryUse;
import dev.aeroscapes.magic.client.AbilityClient;
import dev.aeroscapes.progression.client.ScrollViewport;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

public final class GuideArticleScreen extends BookEntryDoublePageScreen {
  private static final int STUDY_ROW_HEIGHT = 52;
  private static final String TEMPERATURE_TEXT =
      "book.aeroscapes_reimagine.field_guide.island.temperature.";
  private final ScrollViewport studyScroll = new ScrollViewport();
  private ThermometerRewardButton thermometer;

  public GuideArticleScreen(FieldGuideScreen parent, BookContentEntry entry) {
    super(parent, entry);
  }

  @Override
  protected void init() {
    super.init();
    if (firstStudy()) AbilityClient.request();
    if (FieldGuide.TEMPERATURE_ENTRY.equals(getEntry().getId())) {
      thermometer =
          addRenderableWidget(
              new ThermometerRewardButton(
                  bookLeft + RIGHT_PAGE_X, bookTop + TOP_PADDING + PAGE_HEIGHT - 33));
      requestThermometer(false);
    }
  }

  private void requestThermometer(boolean claim) {
    var connection = minecraft == null ? null : minecraft.getConnection();
    if (connection != null && connection.hasChannel(ThermometerRequest.TYPE))
      PacketDistributor.sendToServer(new ThermometerRequest(claim));
  }

  void thermometerReward(RewardStatus status) {
    if (thermometer != null) thermometer.update(status);
  }

  private final class ThermometerRewardButton extends Button {
    private final ItemStack icon =
        new ItemStack(BuiltInRegistries.ITEM.get(AccessoryUse.THERMOMETER));

    ThermometerRewardButton(int x, int y) {
      super(
          x,
          y,
          PAGE_WIDTH,
          30,
          Component.empty(),
          ignored -> requestThermometer(true),
          DEFAULT_NARRATION);
      update(RewardStatus.UNAVAILABLE);
    }

    void update(RewardStatus status) {
      active = status == RewardStatus.AVAILABLE || status == RewardStatus.INVENTORY_FULL;
      String label =
          switch (status) {
            case AVAILABLE -> "claim";
            case CLAIMED -> "claimed";
            case INVENTORY_FULL -> "full";
            case UNAVAILABLE -> "unavailable";
          };
      setMessage(Component.translatable(TEMPERATURE_TEXT + label));
      setTooltip(
          Tooltip.create(
              status == RewardStatus.INVENTORY_FULL
                  ? Component.translatable(TEMPERATURE_TEXT + "retry")
                  : getMessage()));
    }

    @Override
    protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
      int left = getX();
      int top = getY();
      int border = active ? 0xff9d8b6b : 0xffa3aaa7;
      int background = active ? 0xffeedeb8 : 0xffe5e9e5;
      if (active && isHoveredOrFocused()) {
        border = 0xff83522f;
        background = 0xfff9e6bc;
      }
      graphics.fill(left, top, left + width, top + height, border);
      graphics.fill(left + 1, top + 1, left + width - 1, top + height - 1, background);
      graphics.renderFakeItem(icon, left + 5, top + 7);
      graphics.drawWordWrap(
          getFont(),
          getMessage(),
          left + 26,
          top + 7,
          width - 30,
          active ? 0xff253345 : 0xff4f5b60);
    }
  }

  private boolean firstStudy() {
    return getEntry().getId().getPath().equals("magic/first_study");
  }

  @Override
  public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
    super.render(graphics, mouseX, mouseY, partialTick);
    if (!firstStudy() || openPagesIndex != 0) return;
    int left = bookLeft + RIGHT_PAGE_X;
    int top = bookTop + TOP_PADDING;
    int right = left + PAGE_WIDTH;
    int listTop = top + 15;
    int bottom = top + PAGE_HEIGHT;
    var entries = AbilityClient.studyEntries();
    var guideFont = getFont();
    graphics.drawString(
        guideFont,
        Component.translatable("book.aeroscapes_reimagine.field_guide.magic.progress"),
        left,
        top,
        0xff162331,
        false);
    studyScroll.resize(entries.size() * STUDY_ROW_HEIGHT, bottom - listTop);
    graphics.enableScissor(left, listTop, right, bottom);
    if (entries.isEmpty()) {
      graphics.drawWordWrap(
          guideFont, AbilityClient.text("study.waiting"), left, listTop, PAGE_WIDTH, 0xff35444b);
    }
    int offset = (int) studyScroll.offset();
    for (int index = offset / STUDY_ROW_HEIGHT; index < entries.size(); index++) {
      int y = listTop + index * STUDY_ROW_HEIGHT - offset;
      if (y >= bottom) break;
      var entry = entries.get(index);
      var name = AbilityClient.name(entry.spellId());
      graphics.drawString(
          guideFont,
          guideFont.plainSubstrByWidth(name.getString(), PAGE_WIDTH - 4),
          left,
          y,
          0xff162331,
          false);
      graphics.drawString(
          guideFont,
          AbilityClient.studyProgress(entry),
          left,
          y + 10,
          AbilityClient.studyKnown(entry) || entry.reason().isEmpty() ? 0xff305c27 : 0xff35444b,
          false);
      if (!AbilityClient.studyKnown(entry) && entry.requiredMastery() > 0)
        graphics.drawWordWrap(
            guideFont, AbilityClient.studyMastery(entry), left, y + 20, PAGE_WIDTH - 4, 0xff35444b);
    }
    graphics.disableScissor();
    if (studyScroll.maximum() > 0) {
      graphics.fill(right - 2, listTop, right, bottom, 0xffb7aa86);
      int thumb = listTop + studyScroll.thumbPosition();
      graphics.fill(right - 2, thumb, right, thumb + studyScroll.thumbSize(), 0xff635c4b);
    }
    if (mouseX >= left && mouseX < right && mouseY >= listTop && mouseY < bottom) {
      int index = (mouseY - listTop + offset) / STUDY_ROW_HEIGHT;
      if (index < entries.size()) {
        var entry = entries.get(index);
        if (!entry.reason().isEmpty() && !AbilityClient.studyKnown(entry))
          graphics.renderComponentTooltip(
              guideFont,
              java.util.List.of(
                  AbilityClient.name(entry.spellId()), AbilityClient.reason(entry.reason())),
              mouseX,
              mouseY);
      }
    }
  }

  @Override
  public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
    int left = bookLeft + RIGHT_PAGE_X;
    int top = bookTop + TOP_PADDING;
    if (firstStudy()
        && openPagesIndex == 0
        && x >= left
        && x < left + PAGE_WIDTH
        && y >= top + 15
        && y < top + PAGE_HEIGHT) {
      studyScroll.wheel(vertical);
      return true;
    }
    return super.mouseScrolled(x, y, horizontal, vertical);
  }

  @Override
  public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
    // The parent already draws the Atlas backdrop and chapter frame.
  }

  boolean containsControlOrPage(double x, double y) {
    return (x >= bookLeft && x < bookLeft + FULL_WIDTH && y >= bookTop && y < bookTop + FULL_HEIGHT)
        || isOverControl(x, y);
  }

  private boolean isOverControl(double x, double y) {
    return children().stream().anyMatch(widget -> widget.isMouseOver(x, y));
  }

  @Override
  protected boolean isClickOutsideEntry(double x, double y) {
    return !FieldGuideScreen.isWelcome(getEntry().getCategory())
        && !isOverControl(x, y)
        && super.isClickOutsideEntry(x, y);
  }

  @Override
  public void onClose() {
    if (FieldGuideScreen.isWelcome(getEntry().getCategory())) {
      BookGuiManager.get().closeScreenStack(this);
    } else {
      super.onClose();
    }
  }
}
