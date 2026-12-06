package dev.aeroscapes.clientregression;

import dev.aeroscapes.equipment.workshop.AnvilTabs;
import dev.aeroscapes.equipment.workshop.EndForgeScreen;
import dev.aeroscapes.equipment.workshop.UnifiedAnvil;
import java.nio.file.Files;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;

final class WorkshopTabsCase {
  private static final String FORGE = "aeroscapes_reimagine.anvil.tab.forge";
  private static final String REPAIR = "aeroscapes_reimagine.anvil.tab.repair";
  private static final String REFORGE = "aeroscapes_reimagine.anvil.tab.reforge";
  private static final String END_FORGE = "container.aeroscapes_reimagine.end_forge";

  private WorkshopTabsCase() {}

  static void add(ClientTest test) {
    test.fixture("rescue");
    verifyKnapping(test);
    test.step(
        "Create a supported stone and iron workshop in the disposable world",
        () -> {
          test.game.options.menuBackgroundBlurriness().set(5);
          test.game.options.guiScale().set(3);
          test.command("item replace entity @s weapon.mainhand with minecraft:air");
          setWorkshop(test, "stone_smithing_anvil", 1);
          setWorkshop(test, "iron_smithing_anvil", -1);
        });
    test.await("The stone workshop loads", () -> hasWorkshop(test, 1));
    test.step("Open the stone workshop through its native block interaction", () -> open(test, 1));
    test.await("Stone workshop shows tabs", () -> test.hasButton(FORGE));
    test.check(
        "The stone workshop locks repair and reforge",
        () -> !buttonActive(test, REPAIR) && !buttonActive(test, REFORGE));
    captureNextFrame(test, "stone-forge.png");
    test.step("Close the stone workshop", () -> test.game.player.closeContainer());
    test.await("Return to the world", () -> test.game.screen == null);
    test.await("The iron workshop loads", () -> hasWorkshop(test, -1));
    test.step("Open the iron workshop", () -> open(test, -1));
    test.await(
        "The three iron workshop tabs are enabled",
        () -> test.hasButton(FORGE) && buttonActive(test, REPAIR) && buttonActive(test, REFORGE));
    test.check(
        "Compact workshop tabs provide localized tooltips",
        () ->
            hasIconTab(test, FORGE)
                && hasIconTab(test, REPAIR)
                && hasIconTab(test, REFORGE)
                && hasIconTab(test, END_FORGE));
    captureNextFrame(test, "iron-forge.png");
    test.step("Switch to repair", () -> test.click(REPAIR));
    test.await(
        "The iron repair screen opens",
        () ->
            test.game.screen != null
                && AnvilTabs.hasTitle(test.game.screen, UnifiedAnvil.REPAIR_TITLE));
    checkNoEndForge(test, "The repair screen has no End forging icon");
    captureNextFrame(test, "iron-repair.png");
    test.step("Switch to reforge", () -> test.click(REFORGE));
    test.await(
        "The iron reforge screen opens",
        () ->
            test.game.screen != null
                && AnvilTabs.hasTitle(test.game.screen, UnifiedAnvil.REFORGE_TITLE));
    checkNoEndForge(test, "The reforge screen has no End forging icon");
    captureNextFrame(test, "iron-reforge.png");
    test.step("Return to forging", () -> test.click(FORGE));
    test.await("End forging is offered on the Overgeared screen", () -> test.hasButton(END_FORGE));
    test.step("Open End forging", () -> test.click(END_FORGE));
    test.await(
        "The End forging menu opens on the same station",
        () -> test.game.screen instanceof EndForgeScreen);
    captureNextFrame(test, "end-forge.png");
    test.step("Return from End forging", () -> test.click(END_FORGE + ".back"));
    test.await("Native forging reopens", () -> test.hasButton(FORGE));
  }

  private static void verifyKnapping(ClientTest test) {
    var rock = BuiltInRegistries.ITEM.get(ResourceLocation.parse("overgeared:knappable_rock"));
    var menu = ResourceLocation.parse("overgeared:rock_knapping_menu");
    test.step(
        "Equip two knapping rocks",
        () -> {
          test.game.player.getInventory().selected = 5;
          test.command("item replace entity @s hotbar.5 with overgeared:knappable_rock");
          test.command("item replace entity @s weapon.offhand with overgeared:knappable_rock");
        });
    test.await(
        "Knapping rocks reach both hands",
        () ->
            test.game.player.getMainHandItem().is(rock)
                && test.game.player.getOffhandItem().is(rock));
    test.step(
        "Open knapping with the two rocks",
        () ->
            Objects.requireNonNull(test.game.gameMode)
                .useItem(test.game.player, InteractionHand.MAIN_HAND));
    test.await(
        "Overgeared opens the rock knapping menu",
        () ->
            test.game.screen instanceof AbstractContainerScreen<?> screen
                && BuiltInRegistries.MENU.getKey(screen.getMenu().getType()).equals(menu));
    checkNoEndForge(test, "The rock grid has no End forging icon");
    test.step(
        "Close knapping and clear the offhand",
        () -> {
          test.game.player.closeContainer();
          test.command("item replace entity @s weapon.offhand with minecraft:air");
        });
    test.await("Return to the world from knapping", () -> test.game.screen == null);
  }

  private static void checkNoEndForge(ClientTest test, String step) {
    test.check(
        step,
        () ->
            test.game.screen.children().stream()
                .filter(AbstractWidget.class::isInstance)
                .map(AbstractWidget.class::cast)
                .noneMatch(widget -> ClientTest.translated(widget.getMessage(), END_FORGE)));
  }

  private static boolean buttonActive(ClientTest test, String key) {
    return test.game.screen.children().stream()
        .filter(AbstractWidget.class::isInstance)
        .map(AbstractWidget.class::cast)
        .anyMatch(widget -> widget.isActive() && ClientTest.translated(widget.getMessage(), key));
  }

  private static boolean hasIconTab(ClientTest test, String key) {
    return test.game.screen.children().stream()
        .filter(AbstractWidget.class::isInstance)
        .map(AbstractWidget.class::cast)
        .anyMatch(
            widget ->
                ClientTest.translated(widget.getMessage(), key)
                    && widget.getWidth() <= 26
                    && widget.getTooltip() != null);
  }

  private static void setWorkshop(ClientTest test, String anvil, int offset) {
    BlockPos pos = position(test, offset);
    test.command("setblock " + coordinates(pos.below()) + " minecraft:stone");
    test.command("setblock " + coordinates(pos) + " overgeared:" + anvil);
  }

  private static String coordinates(BlockPos pos) {
    return pos.getX() + " " + pos.getY() + " " + pos.getZ();
  }

  private static BlockPos position(ClientTest test, int offset) {
    return Objects.requireNonNull(test.game.player).blockPosition().offset(offset, 0, 0);
  }

  private static boolean hasWorkshop(ClientTest test, int offset) {
    return test.game.level != null
        && UnifiedAnvil.isForgingAnvil(test.game.level.getBlockState(position(test, offset)));
  }

  private static void open(ClientTest test, int offset) {
    BlockPos pos = position(test, offset);
    var player = Objects.requireNonNull(test.game.player);
    var hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
    ClientTest.require(test.game.screen == null, "Expected to be in the world before opening");
    Objects.requireNonNull(test.game.gameMode).useItemOn(player, InteractionHand.MAIN_HAND, hit);
  }

  private static void captureNextFrame(ClientTest test, String name) {
    var completed = new AtomicBoolean();
    test.step(
        "Schedule screenshot " + name,
        () -> {
          var screen = test.game.screen;
          ClientTest.require(
              screen instanceof AbstractContainerScreen<?>, "Missing workshop screen");
          NeoForge.EVENT_BUS.addListener(
              ScreenEvent.Render.Post.class,
              new Consumer<ScreenEvent.Render.Post>() {
                @Override
                public void accept(ScreenEvent.Render.Post event) {
                  if (screen != event.getScreen()) return;
                  NeoForge.EVENT_BUS.unregister(this);
                  Screenshot.grab(
                      test.game.gameDirectory,
                      name,
                      test.game.getMainRenderTarget(),
                      ignored -> completed.set(true));
                }
              });
        });
    test.await(
        "Rendered screenshot saved " + name,
        () ->
            completed.get()
                && Files.isRegularFile(
                    test.game.gameDirectory.toPath().resolve("screenshots").resolve(name)));
  }
}
