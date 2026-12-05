package dev.aeroscapes.races.client;

import static dev.aeroscapes.races.client.RaceVisuals.text;

import dev.aeroscapes.progression.ProgressionBridge;
import dev.aeroscapes.progression.client.InventorySkillsPanel;
import dev.aeroscapes.progression.client.ScrollViewport;
import dev.aeroscapes.races.CharacterClass;
import dev.aeroscapes.races.CharacterSubclass;
import dev.aeroscapes.races.Profession;
import dev.aeroscapes.races.Race;
import dev.aeroscapes.races.RaceTraits;
import harmonised.pmmo.setup.datagen.LangProvider;
import io.redspace.ironsspellbooks.api.registry.AttributeRegistry;
import io.redspace.ironsspellbooks.player.ClientMagicData;
import io.redspace.ironsspellbooks.registries.ItemRegistry;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.fml.ModList;
import tictim.paraglider.api.stamina.Stamina;

final class CharacterSheetPanel extends AbstractWidget {
  private static final int GOLD = 0xffe9c084;
  private static final int TEXT = 0xffd6e0eb;
  private static final int MUTED = 0xff92a9c3;
  private static final int LINE = 0xff3d536d;
  private static final int BACK = 0xff162333;
  private static final int DETAIL = 0xff22364b;
  private static final int ROW = 11;
  private static final int COMPACT_HEIGHT = 134;
  private static final ResourceLocation HEART =
      ResourceLocation.withDefaultNamespace("hud/heart/container");
  private static final ResourceLocation HALF_HEART =
      ResourceLocation.withDefaultNamespace("hud/heart/half");
  private static final ResourceLocation FULL_HEART =
      ResourceLocation.withDefaultNamespace("hud/heart/full");

  private final Font font;
  private final Race race;
  private final CharacterClass role;
  private final Profession profession;
  private final Component identity;
  private final List<Icon> roles;
  private final List<Icon> kit;
  private final List<String> skills;
  private final CharacterDetails.StartingAttributes stats;
  private final boolean current;
  private final ScrollViewport scroll = new ScrollViewport();
  private boolean dragging;
  private Icon activeIcon;
  private ScreenRectangle activeIconBounds;
  private final ScrollViewport detailScroll = new ScrollViewport();
  private double grabOffset;

  CharacterSheetPanel(
      Font font,
      int x,
      int y,
      int width,
      int height,
      Race race,
      CharacterClass role,
      @Nullable CharacterSubclass subclass,
      Profession profession,
      String starter,
      String professionStarter,
      boolean current) {
    super(x, y, width, height, text("combined_practice"));
    this.font = font;
    this.race = race;
    this.role = role;
    this.profession = profession;
    stats = CharacterDetails.StartingAttributes.of(race, role, professionStarter);
    this.current = current;
    var title = text(race.id() + ".name").append(" · ").append(CharacterDetails.className(role));
    if (subclass != null) title.append(" · ").append(CharacterDetails.subclassName(subclass));
    identity = title.append(" · ").append(CharacterDetails.professionName(profession));
    skills = InventorySkillsPanel.visibleSkills();
    roles = new ArrayList<>();
    roles.add(
        icon(
            raceIcon(race),
            sourceTitle("race", text(race.id() + ".name")),
            text(race.id() + ".benefits")
                .append("\n")
                .append(text(race.id() + ".drawbacks"))
                .append(
                    affinityLine(skills, skill -> RaceTraits.racePracticeModifier(race, skill)))));
    var classSkills = new ArrayList<>(skills);
    classSkills.add(ProgressionBridge.RANGER_PRACTICE);
    var classDetails =
        CharacterDetails.classBenefits(role)
            .append("\n")
            .append(text("starter", CharacterDetails.talent(starter, "title")));
    if (!current)
      classDetails.append("\n").append(CharacterDetails.classStarterDescription(role, starter));
    roles.add(
        icon(
            classIcon(role),
            sourceTitle("class", CharacterDetails.className(role)),
            classDetails.append(
                affinityLine(
                    classSkills, skill -> RaceTraits.classPracticeModifier(role, skill)))));
    if (subclass != null) {
      roles.add(
          icon(
              subclassIcon(subclass),
              sourceTitle("subclass", CharacterDetails.subclassName(subclass)),
              CharacterDetails.subclassSummary(subclass)));
    }
    ItemStack professionIcon = profession.kit().getFirst();
    roles.add(
        new Icon(
            professionIcon,
            sourceTitle("profession", CharacterDetails.professionName(profession)),
            (current
                    ? CharacterDetails.professionTalent(professionStarter, "title").append(": ")
                    : text(
                            "profession_starter",
                            CharacterDetails.professionTalent(professionStarter, "title"))
                        .append("\n"))
                .append(CharacterDetails.professionTalent(professionStarter, "description"))
                .append(
                    affinityLine(
                        skills,
                        skill -> RaceTraits.professionPracticeModifier(profession, skill)))));
    var items = new ArrayList<ItemStack>(profession.kit());
    if (role == CharacterClass.MAGE)
      items.addFirst(new ItemStack(ItemRegistry.COPPER_SPELL_BOOK.get()));
    kit =
        items.stream()
            .map(
                item ->
                    new Icon(item, item.getHoverName(), text("sheet_kit_count", item.getCount())))
            .toList();
  }

  private Component sourceTitle(String kind, Component name) {
    return current ? name : CharacterDetails.source(kind, name);
  }

  private static Component affinityLine(
      List<String> skills, java.util.function.ToIntFunction<String> source) {
    var line = Component.empty();
    for (String skill : skills) {
      int change = source.applyAsInt(skill);
      if (change == 0) continue;
      line.append(line.getSiblings().isEmpty() ? "\n" : " · ");
      line.append(text("rate_source", LangProvider.skill(skill), signed(change)));
    }
    return line;
  }

  private static String signed(int value) {
    return value > 0 ? "+" + value : Integer.toString(value);
  }

  private static Icon icon(net.minecraft.world.item.Item item, Component name, Component details) {
    return new Icon(new ItemStack(item), name, details);
  }

  private static net.minecraft.world.item.Item raceIcon(Race race) {
    return switch (race) {
      case HUMAN -> Items.PLAYER_HEAD;
      case DWARF -> Items.IRON_PICKAXE;
      case GOBLIN -> Items.EMERALD;
      case ELF -> Items.OAK_LEAVES;
    };
  }

  private static net.minecraft.world.item.Item classIcon(CharacterClass role) {
    return switch (role) {
      case WARRIOR -> Items.IRON_SWORD;
      case RANGER -> Items.BOW;
      case MAGE -> Items.ENCHANTED_BOOK;
    };
  }

  private static net.minecraft.world.item.Item subclassIcon(CharacterSubclass subclass) {
    return switch (subclass.id()) {
      case "defender" -> Items.SHIELD;
      case "berserker" -> Items.IRON_AXE;
      case "marksman" -> Items.ARROW;
      case "beastmaster" -> Items.BONE;
      case "elementalist" -> Items.BLAZE_POWDER;
      default -> Items.WITHER_ROSE;
    };
  }

  private boolean compactGraph() {
    return height < COMPACT_HEIGHT;
  }

  private int graphTop() {
    if (compactGraph()) return getY() + 80;
    return getY() + (height >= 164 ? 115 : 86);
  }

  private int rowsTop() {
    return graphTop() + (compactGraph() ? 14 : 25);
  }

  private int rowsHeight() {
    int available = Math.max(1, getBottom() - rowsTop() - 5);
    return compactGraph() && available >= ROW ? available - available % ROW : available;
  }

  @Override
  protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
    int x = getX(), y = getY(), right = getRight();
    box(graphics, x, y, right, graphTop() - 5, BACK);
    centered(graphics, font, identity, x + width / 2, y + 7, width - 12, GOLD);
    int firstCenter = x + width / 4, secondCenter = right - width / 4;
    boolean tall = height >= 164;
    if (tall) {
      centered(
          graphics,
          font,
          current ? text("sheet_summary." + role.id()) : text("review_roles_hint"),
          x + width / 2,
          y + 20,
          width - 12,
          TEXT);
      centered(graphics, font, text("sheet_role"), firstCenter, y + 33, width / 2 - 8, MUTED);
      centered(graphics, font, text("profession_kit"), secondCenter, y + 33, width / 2 - 8, MUTED);
    }
    int iconY = y + (tall ? 45 : 20);
    IconHit roleHit = drawIcons(graphics, roles, firstCenter, iconY, false, mouseX, mouseY);
    IconHit itemHit = drawIcons(graphics, kit, secondCenter, iconY, true, mouseX, mouseY);
    IconHit hit = itemHit == null ? roleHit : itemHit;
    int detailY = iconY + 24, detailBottom = graphTop() - 9;
    Icon hovered = null;
    if (hit != null) {
      hovered = hit.icon();
      activeIconBounds = hit.bounds();
    } else if (activeIconBounds != null && detailScroll.maximum() > 0) {
      boolean alongIcon = mouseX >= activeIconBounds.left() && mouseX < activeIconBounds.right();
      boolean belowIcon = alongIcon && mouseY >= activeIconBounds.bottom() && mouseY < detailBottom;
      boolean inDetails =
          mouseX >= x + 6 && mouseX < right - 6 && mouseY >= detailY && mouseY < detailBottom;
      if (belowIcon || inDetails) hovered = activeIcon;
    }
    if (activeIcon != hovered) {
      activeIcon = hovered;
      if (hovered == null) activeIconBounds = null;
      detailScroll.reset();
    }
    box(graphics, x + 6, detailY, right - 6, detailBottom, DETAIL);
    int lines = (detailBottom - detailY - 4) / 10;
    if (hovered == null) {
      centeredLines(graphics, statistics(), detailY + 4, lines);
    } else {
      centered(graphics, font, hovered.name(), x + width / 2, detailY + 4, width - 22, GOLD);
      var details = font.split(hovered.description(), width - 25);
      int rowCount = Math.max(1, lines - 1);
      detailScroll.resize(details.size() * 10, rowCount * 10);
      int first = Math.min(details.size(), (int) detailScroll.offset() / 10);
      int shown = Math.min(details.size(), first + rowCount);
      int center = x + width / 2;
      for (int index = first; index < shown; index++) {
        var line = details.get(index);
        graphics.drawString(
            font,
            line,
            center - font.width(line) / 2,
            detailY + 14 + 10 * (index - first),
            TEXT,
            false);
      }
      if (detailScroll.maximum() > 0) {
        int thumb = detailY + 13 + detailScroll.thumbPosition();
        graphics.fill(right - 11, thumb, right - 9, thumb + detailScroll.thumbSize(), MUTED);
      }
    }
    drawGraph(graphics, mouseX, mouseY);
  }

  private Component statistics() {
    var minecraft = Minecraft.getInstance();
    var player = current ? minecraft.player : null;
    int armor = player == null ? stats.armor() : player.getArmorValue();
    int speed =
        player == null
            ? stats.walkPercent()
            : (int)
                Math.round(
                    100
                        * player.getAttributeValue(Attributes.MOVEMENT_SPEED)
                        / player.getAttributeBaseValue(Attributes.MOVEMENT_SPEED));
    var stamina =
        player != null && ModList.get().isLoaded("paraglider") ? Stamina.get(player) : null;
    long staminaMax = stamina == null ? stats.stamina() : Math.round(stamina.maxStamina());
    double reach = player == null ? stats.blockReach() : player.blockInteractionRange();
    var number =
        NumberFormat.getNumberInstance(
            Locale.forLanguageTag(minecraft.getLanguageManager().getSelected().replace('_', '-')));
    number.setMaximumFractionDigits(2);
    return text("sheet_stats", armor, speed)
        .append("\n")
        .append(text("sheet_reserves", staminaMax, number.format(reach)));
  }

  private IconHit drawIcons(
      GuiGraphics graphics,
      List<Icon> icons,
      int center,
      int y,
      boolean item,
      int mouseX,
      int mouseY) {
    int step = Math.min(23, (width / 2 - 6) / Math.max(1, icons.size()));
    int size = step - 2;
    if (size < 5 || icons.isEmpty()) return null;
    int x = center - (step * icons.size() - 2) / 2;
    IconHit hovered = null;
    for (Icon icon : icons) {
      boolean over = mouseX >= x && mouseX < x + size && mouseY >= y && mouseY < y + size;
      box(graphics, x, y, x + size, y + size, DETAIL);
      if (over) {
        hovered = new IconHit(icon, new ScreenRectangle(x, y, size, size));
        graphics.renderOutline(x, y, size, size, GOLD);
      }
      var pose = graphics.pose();
      pose.pushPose();
      pose.translate(x + 2, y + 2, 0);
      float scale = Math.min(1, (size - 4) / 16f);
      pose.scale(scale, scale, 1);
      graphics.renderItem(icon.stack(), 0, 0);
      if (item) graphics.renderItemDecorations(font, icon.stack(), 0, 0);
      pose.popPose();
      x += step;
    }
    return hovered;
  }

  private void centeredLines(GuiGraphics graphics, Component value, int y, int maxLines) {
    int center = getX() + width / 2;
    for (var line : font.split(value, width - 22)) {
      if (maxLines-- <= 0) break;
      graphics.drawString(font, line, center - font.width(line) / 2, y, TEXT, false);
      y += 10;
    }
  }

  private void drawGraph(GuiGraphics graphics, int mouseX, int mouseY) {
    int x = getX(), right = getRight(), top = graphTop(), rows = rowsTop();
    box(graphics, x, top, right, getBottom(), BACK);
    boolean compact = compactGraph();
    int headingWidth = compact ? width - 54 : width - 12;
    centered(graphics, font, getMessage(), x + 6 + headingWidth / 2, top + 5, headingWidth, GOLD);
    int start = x + width * 46 / 100;
    int end = right - 43;
    int baseline = start + (end - start) * 100 / 160;
    centered(
        graphics,
        font,
        Component.literal("100%"),
        compact ? right - 24 : baseline,
        top + (compact ? 5 : 15),
        30,
        MUTED);
    scroll.resize(skills.size() * ROW, rowsHeight());
    graphics.enableScissor(x + 4, rows, right - 8, rows + rowsHeight());
    graphics.fill(baseline, rows, baseline + 1, rows + rowsHeight(), LINE);
    int offset = (int) scroll.offset();
    int y = rows - (compact ? offset - offset % ROW : offset);
    String hovered = null;
    for (String skill : skills) {
      if (y + ROW > rows && y < rows + rowsHeight()) {
        int rate = 100 + RaceTraits.practiceBonusPercent(race, role, profession, skill);
        if (mouseX >= x + 6
            && mouseX < right - 9
            && mouseY >= rows
            && mouseY < rows + rowsHeight()
            && mouseY >= y
            && mouseY < y + ROW) {
          hovered = skill;
          graphics.fill(x + 4, y, right - 8, y + ROW, DETAIL);
        }
        var name = LangProvider.skill(skill).getString();
        graphics.drawString(
            font, font.plainSubstrByWidth(name, start - x - 10), x + 6, y + 1, TEXT, false);
        int color = rate < 100 ? 0xffea928e : rate > 100 ? 0xff9cc883 : 0xff829bb5;
        graphics.fill(start, y + 3, end, y + 8, DETAIL);
        int meter = start + ((end - start) * Math.clamp(rate, 0, 160)) / 160;
        graphics.fill(start, y + 3, meter, y + 8, color);
        graphics.fill(baseline, y + 2, baseline + 1, y + 9, TEXT);
        graphics.drawString(font, rate + "%", end + 4, y + 1, TEXT, false);
      }
      y += ROW;
    }
    graphics.disableScissor();
    if (scroll.maximum() > 0) {
      int thumb = rows + scroll.thumbPosition();
      graphics.fill(right - 7, rows, right - 4, rows + rowsHeight(), DETAIL);
      graphics.fill(right - 7, thumb, right - 4, thumb + scroll.thumbSize(), MUTED);
    }
    if (hovered != null) {
      var tooltip = new ArrayList<Component>();
      tooltip.add(LangProvider.skill(hovered));
      tooltip.add(text("rate_baseline"));
      addSource(tooltip, text(race.id() + ".name"), RaceTraits.racePracticeModifier(race, hovered));
      addSource(
          tooltip,
          CharacterDetails.className(role),
          RaceTraits.classPracticeModifier(role, hovered));
      addSource(
          tooltip,
          CharacterDetails.professionName(profession),
          RaceTraits.professionPracticeModifier(profession, hovered));
      tooltip.add(text("rate_context").withStyle(ChatFormatting.GRAY));
      graphics.renderComponentTooltip(font, tooltip, mouseX, mouseY);
    }
  }

  private static void addSource(List<Component> tooltip, Component name, int adjustment) {
    if (adjustment != 0) tooltip.add(text("rate_source", name, signed(adjustment)));
  }

  @Override
  public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
    if (!isMouseOver(mouseX, mouseY)) return false;
    if (mouseY < graphTop()) {
      if (activeIcon == null || detailScroll.maximum() == 0) return false;
      detailScroll.wheel(vertical);
      return true;
    }
    scroll.wheel(vertical);
    return true;
  }

  @Override
  public boolean mouseClicked(double x, double y, int button) {
    if (button != 0 || !isMouseOver(x, y) || y < rowsTop()) return false;
    if (x >= getRight() - 10 && scroll.maximum() > 0) {
      dragging = true;
      double relative = y - rowsTop() - scroll.thumbPosition();
      grabOffset =
          relative >= 0 && relative < scroll.thumbSize() ? relative : scroll.thumbSize() / 2.0;
      scroll.drag(y - rowsTop() - grabOffset);
    }
    return true;
  }

  @Override
  public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
    if (button != 0 || !dragging) return false;
    scroll.drag(y - rowsTop() - grabOffset);
    return true;
  }

  @Override
  public boolean mouseReleased(double x, double y, int button) {
    boolean used = dragging;
    dragging = false;
    return used;
  }

  @Override
  protected void updateWidgetNarration(NarrationElementOutput output) {
    output.add(NarratedElementType.TITLE, identity);
  }

  static void vitals(
      GuiGraphics graphics,
      Font font,
      int x,
      int y,
      int width,
      CharacterDetails.StartingAttributes start,
      boolean current,
      int mouseX,
      int mouseY) {
    var player = Minecraft.getInstance().player;
    int full =
        current && player != null ? (int) Math.ceil(player.getMaxHealth()) : start.hearts() * 2;
    int health = current && player != null ? (int) Math.ceil(player.getHealth()) : full;
    int maxMana =
        current && player != null
            ? (int) player.getAttributeValue(AttributeRegistry.MAX_MANA)
            : start.mana();
    int mana = current ? ClientMagicData.getPlayerMana() : maxMana;
    int hearts = (full + 1) / 2;
    int spacing = hearts <= 1 ? 8 : Math.clamp((width - 10) / (hearts - 1), 2, 9);
    int visible = Math.min(hearts, Math.max(1, (width - 9) / spacing + 1));
    int base = x + (width - ((visible - 1) * spacing + 9)) / 2;
    for (int index = 0; index < visible; index++) {
      int left = base + index * spacing;
      graphics.blitSprite(HEART, left, y, 9, 9);
      int amount = health - index * 2;
      if (amount > 0) graphics.blitSprite(amount >= 2 ? FULL_HEART : HALF_HEART, left, y, 9, 9);
    }
    if (mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + 9) {
      graphics.renderTooltip(font, text("sheet_health", health, full), mouseX, mouseY);
    }
    int bar = Math.min(104, width - 4);
    int left = x + (width - bar) / 2;
    box(graphics, left, y + 13, left + bar, y + 29, 0xff203751);
    if (maxMana > 0)
      graphics.fill(
          left + 1,
          y + 14,
          left + 1 + (bar - 2) * Math.clamp(mana, 0, maxMana) / maxMana,
          y + 28,
          0xff276baf);
    centered(
        graphics, font, text("sheet_mana", mana, maxMana), x + width / 2, y + 17, bar - 4, TEXT);
  }

  static void centered(
      GuiGraphics graphics, Font font, Component value, int center, int y, int width, int color) {
    int measured = font.width(value);
    if (measured <= width) graphics.drawString(font, value, center - measured / 2, y, color, false);
    else {
      graphics.pose().pushPose();
      graphics.pose().translate(center, y, 0);
      float scale = Math.max(0.6f, (float) width / measured);
      graphics.pose().scale(scale, scale, 1);
      String clipped = font.plainSubstrByWidth(value.getString(), (int) (width / scale));
      graphics.drawString(font, clipped, -font.width(clipped) / 2, 0, color, false);
      graphics.pose().popPose();
    }
  }

  private static void box(
      GuiGraphics graphics, int left, int top, int right, int bottom, int color) {
    if (right <= left || bottom <= top) return;
    graphics.fill(left, top, right, bottom, color);
    graphics.renderOutline(left, top, right - left, bottom - top, LINE);
  }

  private record Icon(ItemStack stack, Component name, Component description) {}

  private record IconHit(Icon icon, ScreenRectangle bounds) {}
}
