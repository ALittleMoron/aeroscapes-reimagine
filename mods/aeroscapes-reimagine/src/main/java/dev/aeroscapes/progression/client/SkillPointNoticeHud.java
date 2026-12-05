package dev.aeroscapes.progression.client;

import dev.aeroscapes.progression.SkillPointNoticePayload;
import harmonised.pmmo.config.Config;
import harmonised.pmmo.setup.datagen.LangProvider;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;

@EventBusSubscriber(modid = "aeroscapes_reimagine", value = Dist.CLIENT)
public final class SkillPointNoticeHud {
  private static final ResourceLocation BACKGROUND =
      ResourceLocation.fromNamespaceAndPath(
          "aeroscapes_reimagine", "textures/gui/progression/skill_point_notice.png");
  private static final int GROUP_TICKS = 10;
  private static final int VISIBLE_TICKS = 62;
  private static final int ROW_HEIGHT = 14;
  private static final Map<String, SkillPointNoticePayload> PENDING = new LinkedHashMap<>();
  private static List<SkillPointNoticePayload> visible = List.of();
  private static int groupTicks;
  private static int visibleTicks;
  private static int titleTicks;
  private static float titleTop;
  private static float titleBottom;

  private SkillPointNoticeHud() {}

  public static void accept(SkillPointNoticePayload notice) {
    if (PENDING.isEmpty()) groupTicks = GROUP_TICKS;
    PENDING.merge(
        notice.skill(),
        notice,
        (previous, next) ->
            new SkillPointNoticePayload(
                next.skill(), next.level(), previous.amount() + next.amount()));
  }

  public static void placeTitle(float top, float bottom) {
    int rows = Math.max(PENDING.size(), visible.size());
    if (rows == 0 || top >= -30 || bottom < -48 - ROW_HEIGHT * rows) return;
    titleTicks = 2;
    titleTop = top;
    titleBottom = bottom;
  }

  private static boolean sharesTitleSpace(int rows) {
    return rows > 0 && titleTicks > 0 && titleTop < -30 && titleBottom >= -48 - ROW_HEIGHT * rows;
  }

  @SubscribeEvent
  public static void tick(ClientTickEvent.Post event) {
    boolean sharesTitleSpace = sharesTitleSpace(Math.max(PENDING.size(), visible.size()));
    if (titleTicks > 0) titleTicks--;
    if (sharesTitleSpace) return;
    var game = Minecraft.getInstance();
    if (game.player == null
        || game.screen != null
        || game.options.hideGui
        || game.getOverlay() != null
        || !game.player.isAlive()
        || game.player.isSpectator()) return;
    if (visibleTicks > 0 && --visibleTicks == 0) visible = List.of();
    if (!PENDING.isEmpty() && --groupTicks <= 0 && (visible.isEmpty() || visibleTicks > 0)) {
      visible = List.copyOf(PENDING.values());
      PENDING.clear();
      visibleTicks = 0;
    }
  }

  @SubscribeEvent
  public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
    PENDING.clear();
    visible = List.of();
    groupTicks = 0;
    visibleTicks = 0;
    titleTicks = 0;
  }

  @SubscribeEvent
  public static void render(RenderGuiEvent.Post event) {
    var game = Minecraft.getInstance();
    if (visible.isEmpty()
        || sharesTitleSpace(visible.size())
        || game.player == null
        || game.screen != null
        || game.options.hideGui
        || game.getOverlay() != null
        || !game.player.isAlive()
        || game.player.isSpectator()) return;
    var graphics = event.getGuiGraphics();
    int bottom = graphics.guiHeight() / 2 - 32;
    int height = visible.size() * ROW_HEIGHT + 16;
    int contentWidth =
        visible.stream().mapToInt(notice -> game.font.width(label(notice))).max().orElse(0) + 32;
    float scale =
        Math.min(1f, Math.min((graphics.guiWidth() - 8f) / contentWidth, (bottom - 6f) / height));
    if (scale <= 0) return;
    graphics.pose().pushPose();
    graphics
        .pose()
        .translate((graphics.guiWidth() - contentWidth * scale) / 2f, bottom - height * scale, 0);
    graphics.pose().scale(scale, scale, 1f);
    graphics.blit(BACKGROUND, 0, 0, contentWidth, height, 0f, 0f, 256, 32, 256, 32);
    for (int index = 0; index < visible.size(); index++)
      drawRow(graphics, game.font, visible.get(index), contentWidth / 2, 8 + ROW_HEIGHT * index);
    graphics.pose().popPose();
    if (visibleTicks == 0) {
      visibleTicks = VISIBLE_TICKS;
      game.getSoundManager()
          .play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_CHIME.value(), 1.12f, 0.6f));
    }
  }

  private static Component label(SkillPointNoticePayload notice) {
    return Component.translatable(
        "aeroscapes_reimagine.progression.practice_notice",
        LangProvider.skill(notice.skill()),
        notice.level(),
        notice.amount());
  }

  private static void drawRow(
      GuiGraphics graphics, Font font, SkillPointNoticePayload notice, int center, int y) {
    var text = label(notice);
    int x = center - (font.width(text) + 16) / 2;
    var skill = Config.skills().get(notice.skill());
    if (skill != null) {
      int size = skill.getIconSize();
      graphics.blit(skill.getIcon(), x, y, 12, 12, 0f, 0f, size, size, size, size);
    }
    graphics.drawString(font, text, x + 16, y + 2, 0xfff3f5fa, true);
  }
}
