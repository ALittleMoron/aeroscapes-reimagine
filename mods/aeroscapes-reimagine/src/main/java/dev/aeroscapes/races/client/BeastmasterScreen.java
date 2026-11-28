package dev.aeroscapes.races.client;

import static dev.aeroscapes.races.client.RaceVisuals.text;

import dev.aeroscapes.equipment.combat.BeastmasterNetwork;
import dev.aeroscapes.equipment.combat.BeastmasterNetwork.Member;
import dev.aeroscapes.inventory.InventoryNavigation;
import dev.aeroscapes.progression.client.AtlasProgressionWidgets;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/** An owner-only view of the current server roster. */
public final class BeastmasterScreen extends Screen {
  private static final int GOLD = 0xffe9c084;
  private static final int TEXT = 0xffd6e0eb;
  static final int UPDATE_INTERVAL = 20;
  private static final int FOOD_CELL = 18;
  private static final int FOOD_ICON = 16;
  private static final int FOOD_TOP_INSET = 12;
  private static final int FOOD_BOTTOM_INSET = 28;
  private static List<Member> members = List.of();

  private final Screen parent;
  private final List<Button> rosterButtons = new ArrayList<>();
  @Nullable private UUID selected;
  @Nullable private EditBox name;
  @Nullable private Button rename;
  @Nullable private Button previousFoodPage;
  @Nullable private Button nextFoodPage;
  private int foodPage;
  private int foodPages;
  private String savedName = "";
  private String draft = "";
  private NumberFormat numbers;
  private int updateTicks;
  private int left, top, panelWidth, panelHeight, detailsX, detailsWidth;

  private BeastmasterScreen(Screen parent) {
    super(text("animals"));
    this.parent = parent;
  }

  public static void accept(BeastmasterNetwork.Snapshot snapshot) {
    var client = Minecraft.getInstance();
    if (client.getConnection() == null) return;
    members = List.copyOf(snapshot.members());
    if (client.screen instanceof BeastmasterScreen screen) screen.refreshRoster();
  }

  static void clear() {
    members = List.of();
  }

  static boolean hasAnimals() {
    return !members.isEmpty();
  }

  static void open(Screen parent) {
    if (hasAnimals()) Minecraft.getInstance().setScreen(new BeastmasterScreen(parent));
  }

  static void request() {
    var connection = Minecraft.getInstance().getConnection();
    if (connection != null && connection.hasChannel(BeastmasterNetwork.Request.TYPE))
      PacketDistributor.sendToServer(new BeastmasterNetwork.Request());
  }

  @Override
  public void added() {
    updateTicks = 0;
    request();
  }

  @Override
  public void tick() {
    if (++updateTicks >= UPDATE_INTERVAL) {
      updateTicks = 0;
      request();
    }
  }

  @Override
  protected void init() {
    panelWidth = Math.min(410, width - 12);
    panelHeight = Math.min(228, height - 12);
    left = (width - panelWidth) / 2;
    top = (height - panelHeight) / 2;
    int rosterWidth = Math.min(124, (panelWidth - 24) / 3);
    detailsX = left + 22 + rosterWidth;
    detailsWidth = left + panelWidth - 12 - detailsX;
    numbers =
        NumberFormat.getNumberInstance(
            Locale.forLanguageTag(minecraft.getLanguageManager().getSelected().replace('_', '-')));
    numbers.setMaximumFractionDigits(1);
    rosterButtons.clear();
    name = null;
    rename = null;
    previousFoodPage = null;
    nextFoodPage = null;
    addRenderableWidget(
        Button.builder(CommonComponents.GUI_BACK, ignored -> onClose())
            .bounds(left + 12, top + panelHeight - 26, panelWidth - 24, 18)
            .build());
    followSelection();
    if (!hasAnimals() || !hasRoom()) return;
    for (int slot = 0; slot < members.size(); slot++) {
      int index = slot;
      rosterButtons.add(
          addRenderableWidget(
              Button.builder(rowLabel(slot), ignored -> select(members.get(index)))
                  .bounds(left + 12, top + 32 + slot * 23, rosterWidth, 18)
                  .build()));
    }
    var saveLabel = text("animals.save_name");
    int saveWidth = font.width(saveLabel) + 16;
    name =
        addRenderableWidget(
            new EditBox(
                font, detailsX, top + 61, detailsWidth - saveWidth - 5, 18, text("animals.name")));
    name.setMaxLength(BeastmasterNetwork.MAX_NAME_LENGTH);
    name.setTooltip(Tooltip.create(text("animals.name_hint")));
    name.setValue(draft);
    name.setResponder(
        value -> {
          draft = value;
          updateRename();
        });
    rename =
        addRenderableWidget(
            Button.builder(saveLabel, ignored -> commitName())
                .bounds(detailsX + detailsWidth - saveWidth, top + 61, saveWidth, 18)
                .build());
    int end = detailsX + detailsWidth;
    previousFoodPage = foodPageButton("<", "animals.food_previous", end - 76, -1);
    nextFoodPage = foodPageButton(">", "animals.food_next", end - 16, 1);
    updateRename();
    updateFoodPages();
  }

  private Button foodPageButton(String arrow, String key, int x, int step) {
    var label = text(key);
    return addRenderableWidget(
        Button.builder(
                Component.literal(arrow),
                ignored -> {
                  foodPage += step;
                  updateFoodPages();
                })
            .bounds(x, 0, FOOD_ICON, 14)
            .tooltip(Tooltip.create(label))
            .createNarration(ignored -> label)
            .build());
  }

  private boolean hasRoom() {
    return panelWidth >= 240 && panelHeight >= 204;
  }

  private void refreshRoster() {
    followSelection();
    if (!hasRoom()) return;
    if (members.size() != rosterButtons.size()) {
      rebuildWidgets();
      return;
    }
    for (int index = 0; index < rosterButtons.size(); index++) {
      rosterButtons.get(index).setMessage(rowLabel(index));
    }
    updateRename();
    updateFoodPages();
  }

  private Component rowLabel(int index) {
    var member = members.get(index);
    if (!member.name().isEmpty()) return Component.literal(member.name());
    var species = speciesName(member);
    return members.size() == 1 ? species : text("animals.member", species, index + 1);
  }

  private static Component speciesName(Member member) {
    var id = ResourceLocation.tryParse(member.species());
    if (id == null) return Component.literal(member.species());
    return BuiltInRegistries.ENTITY_TYPE
        .getOptional(id)
        .map(EntityType::getDescription)
        .orElseGet(() -> Component.literal(member.species()));
  }

  @Nullable
  private Member current() {
    if (selected == null) return null;
    for (var member : members) {
      if (member.identity().equals(selected)) return member;
    }
    return null;
  }

  private void followSelection() {
    var member = current();
    if (member == null) {
      select(hasAnimals() ? members.getFirst() : null);
      return;
    }
    if (savedName.equals(member.name())) return;
    boolean useServerName = draft.equals(savedName) || draft.strip().equals(member.name());
    savedName = member.name();
    if (useServerName) setDraft(savedName);
  }

  private void select(@Nullable Member member) {
    var id = member == null ? null : member.identity();
    if (Objects.equals(selected, id)) return;
    selected = id;
    savedName = member == null ? "" : member.name();
    setDraft(savedName);
    foodPage = 0;
    updateRename();
    updateFoodPages();
  }

  private void setDraft(String value) {
    draft = value;
    if (name != null) name.setValue(value);
  }

  private void updateRename() {
    if (rename != null) rename.active = current() != null && !draft.strip().equals(savedName);
  }

  private void commitName() {
    var member = current();
    String candidate = draft.strip();
    if (member != null && !candidate.equals(savedName))
      PacketDistributor.sendToServer(new BeastmasterNetwork.Rename(member.identity(), candidate));
  }

  @Override
  public boolean keyPressed(int key, int scan, int modifiers) {
    if (name != null
        && name.isFocused()
        && (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER)) {
      commitName();
      return true;
    }
    return super.keyPressed(key, scan, modifiers);
  }

  @Override
  public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
    super.renderBackground(graphics, mouseX, mouseY, partialTick);
    AtlasProgressionWidgets.panel(graphics, left, top, panelWidth, panelHeight);
  }

  @Override
  public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
    super.render(graphics, mouseX, mouseY, partialTick);
    graphics.drawString(font, title, left + 12, top + 12, GOLD, false);
    if (!hasAnimals()) {
      drawMessage(graphics, text("animals.empty"));
      return;
    }
    if (!hasRoom()) {
      drawMessage(graphics, text("animals.small_window"));
      return;
    }
    var member = current();
    if (member == null) return;
    for (int index = 0; index < rosterButtons.size(); index++) {
      if (!member.identity().equals(members.get(index).identity())) continue;
      var button = rosterButtons.get(index);
      graphics.renderOutline(
          button.getX() - 1,
          button.getY() - 1,
          button.getWidth() + 2,
          button.getHeight() + 2,
          GOLD);
      break;
    }
    drawDetails(graphics, member);
    drawFood(graphics, member, mouseX, mouseY);
  }

  private void drawMessage(GuiGraphics graphics, Component message) {
    graphics.drawWordWrap(font, message, left + 12, top + 36, panelWidth - 24, TEXT);
  }

  private void drawDetails(GuiGraphics graphics, Member member) {
    var remaining =
        member.remainingTicks() < 0
            ? text("animals.persistent")
            : text("animals.remaining", numbers.format(Math.ceil(member.remainingTicks() / 20.0)));
    graphics.drawString(font, speciesName(member), detailsX, top + 35, GOLD, false);
    detail(graphics, text("animals.name"), 48);
    detail(
        graphics,
        text("animals.health", numbers.format(member.health()), numbers.format(member.maxHealth())),
        86);
    detail(graphics, text("animals.attack", numbers.format(member.attackDamage())), 97);
    detail(graphics, text("animals.armor", numbers.format(member.armor())), 108);
    if (member.protectedGroup()) detail(graphics, text("animals.protection"), 119);
    detail(graphics, remaining, member.protectedGroup() ? 130 : 119);
  }

  private void detail(GuiGraphics graphics, Component label, int y) {
    graphics.drawString(font, label, detailsX, top + y, TEXT, false);
  }

  private void updateFoodPages() {
    if (previousFoodPage == null || nextFoodPage == null) return;
    var member = current();
    foodPages =
        member == null
            ? 0
            : Math.ceilDiv(
                member.food().size(),
                foodPageSize(detailsWidth, panelHeight, member.protectedGroup()));
    foodPage = Math.clamp(foodPage, 0, Math.max(0, foodPages - 1));
    boolean multiple = foodPages > 1;
    previousFoodPage.visible = multiple;
    nextFoodPage.visible = multiple;
    previousFoodPage.active = multiple && foodPage > 0;
    nextFoodPage.active = multiple && foodPage + 1 < foodPages;
    if (multiple) {
      int y = top + foodHeading(member.protectedGroup()) - 2;
      previousFoodPage.setY(y);
      nextFoodPage.setY(y);
    }
  }

  private static int foodHeading(boolean protectedGroup) {
    return protectedGroup ? 145 : 134;
  }

  static int foodPageSize(int detailsWidth, int panelHeight, boolean protectedGroup) {
    int gridTop = foodHeading(protectedGroup) + FOOD_TOP_INSET;
    int extraRoom = panelHeight - FOOD_BOTTOM_INSET - gridTop - FOOD_ICON;
    return detailsWidth / FOOD_CELL * (1 + extraRoom / FOOD_CELL);
  }

  private void drawFood(GuiGraphics graphics, Member member, int mouseX, int mouseY) {
    var food = member.food();
    int headingY = top + foodHeading(member.protectedGroup());
    var heading = text("animals.food");
    graphics.drawString(font, heading, detailsX, headingY, GOLD, false);
    if (food.isEmpty()) {
      graphics.drawString(font, text("animals.food_empty"), detailsX, headingY + 13, TEXT, false);
      return;
    }
    if (foodPages > 1) {
      graphics.drawCenteredString(
          font,
          text("animals.food_page", foodPage + 1, foodPages),
          detailsX + detailsWidth - 38,
          headingY + 1,
          TEXT);
    }
    int columns = detailsWidth / FOOD_CELL;
    int pageSize = foodPageSize(detailsWidth, panelHeight, member.protectedGroup());
    int first = foodPage * pageSize;
    int end = Math.min(first + pageSize, food.size());
    ItemStack hovered = ItemStack.EMPTY;
    for (int index = first; index < end; index++) {
      int cell = index - first;
      int x = detailsX + cell % columns * FOOD_CELL;
      int y = headingY + FOOD_TOP_INSET + cell / columns * FOOD_CELL;
      var stack = food.get(index);
      graphics.renderItem(stack, x, y);
      if (mouseX >= x && mouseX < x + FOOD_ICON && mouseY >= y && mouseY < y + FOOD_ICON)
        hovered = stack;
    }
    if (!hovered.isEmpty()) {
      graphics.renderTooltip(font, hovered, mouseX, mouseY);
    } else if (mouseX >= detailsX
        && mouseX < detailsX + font.width(heading)
        && mouseY >= headingY
        && mouseY < headingY + font.lineHeight) {
      graphics.renderTooltip(font, text("animals.food_hint"), mouseX, mouseY);
    }
  }

  @Override
  public void onClose() {
    InventoryNavigation.returnTo(parent);
  }

  @Override
  public boolean isPauseScreen() {
    return false;
  }
}
