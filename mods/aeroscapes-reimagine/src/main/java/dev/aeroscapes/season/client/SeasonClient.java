package dev.aeroscapes.season.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.teamtea.eclipticseasons.common.core.SolarHolders;
import com.teamtea.eclipticseasons.common.core.solar.SolarDataManager;
import dev.aeroscapes.progression.client.SkillsPanelButton;
import dev.aeroscapes.season.SeasonRules;
import dev.aeroscapes.season.SeasonRules.CalendarDate;
import dev.emi.emi.screen.EmiScreenManager;
import java.lang.ref.WeakReference;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.gui.screens.recipebook.RecipeUpdateListener;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ScreenEvent;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;
import top.theillusivec4.curios.api.client.ICuriosScreen;

@EventBusSubscriber(modid = "aeroscapes_reimagine", value = Dist.CLIENT)
public final class SeasonClient {
  private static WeakReference<AbstractContainerScreen<?>> opened = new WeakReference<>(null);
  private static WeakReference<SolarDataManager> synced = new WeakReference<>(null);

  private SeasonClient() {}

  public static void receive(SolarDataManager calendar) {
    if (synced.get() != calendar) synced = new WeakReference<>(calendar);
  }

  static Optional<CalendarDate> date() {
    var level = Minecraft.getInstance().level;
    if (level == null || !SeasonRules.available()) return Optional.empty();
    var calendar = synced.get();
    return calendar != null && calendar == SolarHolders.getSaveData(level)
        ? SeasonRules.calendar(level)
        : Optional.empty();
  }

  static Component text(String name, Object... arguments) {
    return Component.translatable("aeroscapes_reimagine.season." + name, arguments);
  }

  static boolean isOpen(AbstractContainerScreen<?> screen) {
    return opened.get() == screen;
  }

  public static void close(AbstractContainerScreen<?> screen) {
    if (!isOpen(screen)) return;
    opened.clear();
    var calendar = panel(screen);
    if (calendar != null) calendar.update();
  }

  static void toggle(AbstractContainerScreen<?> screen) {
    if (isOpen(screen)) {
      close(screen);
      return;
    }
    if (screen instanceof InventoryScreen inventory) SkillsPanelButton.closeRecipeBook(inventory);
    opened = new WeakReference<>(screen);
    refresh(screen);
  }

  private static boolean supports(Screen screen) {
    return screen instanceof InventoryScreen
        || screen instanceof CreativeModeInventoryScreen
        || ModList.get().isLoaded("curios") && screen instanceof ICuriosScreen;
  }

  static boolean recipeBookVisible(AbstractContainerScreen<?> screen) {
    return screen instanceof RecipeUpdateListener listener
        && listener.getRecipeBookComponent().isVisible();
  }

  private static @Nullable SeasonCalendarPanel panel(@Nullable Screen screen) {
    if (screen == null || !supports(screen)) return null;
    for (var child : screen.children()) {
      if (child instanceof SeasonCalendarPanel calendar) return calendar;
    }
    return null;
  }

  public static boolean compactOpen() {
    var calendar = panel(Minecraft.getInstance().screen);
    return calendar != null && calendar.compact();
  }

  public static boolean pointerCaptured(int button) {
    var calendar = panel(Minecraft.getInstance().screen);
    return calendar != null && calendar.captured(button);
  }

  private static void refresh(AbstractContainerScreen<?> screen) {
    var calendar = panel(screen);
    if (calendar != null) {
      boolean wasCompact = calendar.compact();
      calendar.update();
      if (!wasCompact
          && calendar.compact()
          && ModList.get().isLoaded("emi")
          && EmiScreenManager.search != null) {
        EmiScreenManager.search.setFocused(false);
      }
    }
    for (var child : screen.children()) {
      if (child instanceof SeasonCalendarButton button) button.update();
    }
  }

  @SubscribeEvent(priority = EventPriority.LOWEST)
  public static void add(ScreenEvent.Init.Post event) {
    if (event.getScreen() instanceof AbstractContainerScreen<?> screen
        && supports(screen)
        && SeasonRules.available()) {
      event.addListener(new SeasonCalendarPanel(screen));
      event.addListener(new SeasonCalendarButton(screen));
    }
  }

  @SubscribeEvent(priority = EventPriority.HIGHEST)
  public static void beforeRender(ScreenEvent.Render.Pre event) {
    if (event.getScreen() instanceof AbstractContainerScreen<?> screen && supports(screen)) {
      refresh(screen);
    }
  }

  @SubscribeEvent(priority = EventPriority.LOWEST)
  public static void afterRender(ScreenEvent.Render.Post event) {
    var calendar = panel(event.getScreen());
    if (calendar != null && calendar.compact()) {
      calendar.renderCompact(event.getGuiGraphics(), event.getMouseX(), event.getMouseY());
    }
  }

  @SubscribeEvent(priority = EventPriority.HIGHEST)
  public static void mousePressed(ScreenEvent.MouseButtonPressed.Pre event) {
    if (!(event.getScreen() instanceof AbstractContainerScreen<?> screen) || !supports(screen))
      return;
    refresh(screen);
    var calendar = panel(screen);
    if (calendar == null) return;
    int button = event.getButton();
    double x = event.getMouseX();
    double y = event.getMouseY();
    if (calendar.acceptsPointer(x, y)) {
      calendar.capture(button);
      if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT && calendar.hitClose(x, y)) close(screen);
      event.setCanceled(true);
      return;
    }
    if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT) return;
    for (var child : screen.children()) {
      if (child instanceof SeasonCalendarButton opener && opener.isMouseOver(x, y)) {
        calendar.capture(button);
        opener.mouseClicked(x, y, button);
        screen.setFocused(opener);
        event.setCanceled(true);
        return;
      }
    }
  }

  @SubscribeEvent(priority = EventPriority.HIGHEST)
  public static void mouseReleased(ScreenEvent.MouseButtonReleased.Pre event) {
    var calendar = panel(event.getScreen());
    if (calendar != null && calendar.release(event.getButton())) event.setCanceled(true);
  }

  @SubscribeEvent(priority = EventPriority.HIGHEST)
  public static void mouseDragged(ScreenEvent.MouseDragged.Pre event) {
    var calendar = panel(event.getScreen());
    if (calendar != null && (calendar.compact() || calendar.captured(event.getMouseButton()))) {
      event.setCanceled(true);
    }
  }

  @SubscribeEvent(priority = EventPriority.HIGHEST)
  public static void mouseScrolled(ScreenEvent.MouseScrolled.Pre event) {
    var calendar = panel(event.getScreen());
    if (calendar != null && calendar.acceptsPointer(event.getMouseX(), event.getMouseY())) {
      event.setCanceled(true);
    }
  }

  @SubscribeEvent(priority = EventPriority.HIGHEST)
  public static void keyPressed(ScreenEvent.KeyPressed.Pre event) {
    if (!(event.getScreen() instanceof AbstractContainerScreen<?> screen) || !supports(screen))
      return;
    var calendar = panel(screen);
    if (calendar == null || !calendar.compact()) return;
    var inventoryKey = Minecraft.getInstance().options.keyInventory;
    if (event.getKeyCode() == GLFW.GLFW_KEY_ESCAPE
        || inventoryKey.isActiveAndMatches(
            InputConstants.getKey(event.getKeyCode(), event.getScanCode()))) {
      close(screen);
    }
    event.setCanceled(true);
  }

  @SubscribeEvent(priority = EventPriority.HIGHEST)
  public static void characterTyped(ScreenEvent.CharacterTyped.Pre event) {
    var calendar = panel(event.getScreen());
    if (calendar != null && calendar.compact()) event.setCanceled(true);
  }

  @SubscribeEvent
  public static void screenClosed(ScreenEvent.Closing event) {
    if (event.getScreen() instanceof AbstractContainerScreen<?> screen) close(screen);
  }
}
