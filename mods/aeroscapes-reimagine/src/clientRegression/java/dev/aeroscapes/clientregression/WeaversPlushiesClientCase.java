package dev.aeroscapes.clientregression;

import com.mojang.authlib.GameProfile;
import com.mojang.blaze3d.platform.NativeImage;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import net.minecraft.client.CameraType;
import net.minecraft.client.Screenshot;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.common.NeoForge;
import xox.labvorty.weaversparadise.blocks.entities.BlahajBlockEntity;
import xox.labvorty.weaversparadise.blocks.entities.PlushieBlockEntity;
import xox.labvorty.weaversparadise.entities.HangingFlagEntity;

final class WeaversPlushiesClientCase {
  private static final String MOD = "weaversparadise";
  private static final String SHARK = "blahaj";
  private static final String PLUSHIE = "player_plushie";
  private static final Set<String> NIGHT_VARIANTS =
      Set.of(
          "default",
          "two-colors",
          "wide",
          "slim",
          "mask-pride",
          "pride-tie-dye",
          "negative",
          "true_negative",
          "crystal",
          "glowstone",
          "ender");
  private static final List<String> SHADER_DYES =
      List.of(
          "ender",
          "crystal",
          "negative",
          "true_negative",
          "nebula",
          "static",
          "polychromatic",
          "starfall",
          "chromatic_aberration",
          "forcefield",
          "hypnotic");
  private static final List<String> DYNAMIC_DYES =
      List.of(
          "rainbow",
          "biome",
          "glowstone",
          "redstone",
          "lamp",
          "speed",
          "height_bedrock",
          "height_sea",
          "colored_sculk",
          "sculk",
          "hunger",
          "health",
          "day_time",
          "colored_day_time",
          "boykisser");
  private static final List<String> DECORATIONS =
      List.of(
          "cotton_cloth_block",
          "cotton_spool_block",
          "silk_cloth_block",
          "silk_spool_block",
          "wool_cloth_block",
          "wool_spool_block",
          "clothcrafting_station",
          "spinning_jenny",
          "dyemaking_block",
          "dyeing_barrel");

  private final ClientTest test;
  private BlockPos support;

  private WeaversPlushiesClientCase(ClientTest test) {
    this.test = test;
  }

  static void add(ClientTest test) {
    new WeaversPlushiesClientCase(test).schedule();
  }

  private void schedule() {
    test.fixture("weavers-plushies");
    prepareGallery();
    addToy(SHARK, "default", stack -> {});
    addToy(SHARK, "two-colors", dyedShark("default"));
    addToy(PLUSHIE, "wide", playerProfile(PlayerSkin.Model.WIDE));
    addToy(PLUSHIE, "slim", playerProfile(PlayerSkin.Model.SLIM));
    addToy(SHARK, "negative", dyedShark("negative"));
    addToy(SHARK, "crystal", dyedShark("crystal"));
    addFlag("flag_pride");
    for (var dye : DYNAMIC_DYES) addToy(SHARK, dye, dyedShark(dye));
    for (var dye : SHADER_DYES) {
      if (!dye.equals("crystal") && !dye.equals("negative")) addToy(SHARK, dye, dyedShark(dye));
    }
    for (var flag : flagItems()) {
      if (flag.equals("flag_base")) continue;
      var dye = flag.substring("flag_".length());
      addToy(SHARK, "mask-" + dye, dyedShark(dye));
      addToy(SHARK, dye + "-tie-dye", dyedShark(dye + "_tie_dye"));
    }
    addToy(SHARK, "half-invisible", dyedShark("invisible"));

    for (var block : DECORATIONS) addToy(block, block, stack -> {});
    for (var flag : flagItems()) {
      if (!flag.equals("flag_pride")) addFlag(flag);
    }
    verifyRendererReload();
  }

  private void prepareGallery() {
    test.step(
        "Build a daylit neutral gallery",
        () -> {
          var column = test.game.player.chunkPosition();
          int floorY = Math.min(305, test.game.level.getMaxBuildHeight() - 12);
          support = new BlockPos(column.getMinBlockX() + 8, floorY, column.getMinBlockZ() + 8);
          test.command("gamemode creative");
          test.game.player.getInventory().selected = 0;
          test.game.getConnection().send(new ServerboundSetCarriedItemPacket(0));
          test.command("gamerule sendCommandFeedback false");
          test.command("gamerule doWeatherCycle false");
          test.command("gamerule doDaylightCycle false");
          test.command("weather clear");
          test.command("time set noon");
          fill(support.offset(-3, 1, -5), support.offset(3, 10, 5), "air");
          fill(support.offset(-3, 0, -5), support.offset(3, 0, 5), "smooth_quartz");
          fill(support.offset(-2, 1, 4), support.offset(2, 4, 4), "gray_concrete");
          faceStand(0.5, -1.75, 0, 27);
          test.command("item replace entity @s weapon.offhand with minecraft:air");
          test.game.options.setCameraType(CameraType.FIRST_PERSON);
          test.game.options.fov().set(70);
        });
    test.await(
        "Reach the gallery",
        90,
        () ->
            test.game.player.blockPosition().getY() == support.getY() + 1
                && test.game.level.getBlockState(support).is(Blocks.SMOOTH_QUARTZ));
  }

  private static Consumer<ItemStack> dyedShark(String dye) {
    return stack ->
        CustomData.update(
            DataComponents.CUSTOM_DATA,
            stack,
            data -> {
              data.putString("dyeTypeLeftOne", dye);
              data.putString("dyeTypeRightOne", dye.equals("invisible") ? "default" : dye);
              data.putInt("colorPriRedLeftOne", 55);
              data.putInt("colorPriGreenLeftOne", 145);
              data.putInt("colorPriBlueLeftOne", 200);
              data.putInt("colorPriRedRightOne", 242);
              data.putInt("colorPriGreenRightOne", 183);
              data.putInt("colorPriBlueRightOne", 78);
            });
  }

  private static Consumer<ItemStack> playerProfile(PlayerSkin.Model model) {
    for (int index = 1; index < 64; index++) {
      var uuid = new UUID(0, index);
      if (DefaultPlayerSkin.get(uuid).model() == model) {
        var profile = new ResolvableProfile(new GameProfile(uuid, "PlushieProbe"));
        return stack -> stack.set(DataComponents.PROFILE, profile);
      }
    }
    throw new IllegalStateException("Missing built-in skin shape " + model);
  }

  private static List<String> flagItems() {
    return BuiltInRegistries.ITEM.keySet().stream()
        .filter(key -> key.getNamespace().equals(MOD) && key.getPath().startsWith("flag_"))
        .map(ResourceLocation::getPath)
        .sorted()
        .toList();
  }

  private static ResourceLocation id(String item) {
    return ResourceLocation.fromNamespaceAndPath(MOD, item);
  }

  private void addToy(String item, String variant, Consumer<ItemStack> configure) {
    var expected = new AtomicReference<ItemStack>();
    String frame = item + "-" + variant;
    moveCamera("Face the toy stand", 0.5, -1.75, 0, 27);
    equip(test, item, configure);
    captureAtNoonAndMidnight(frame + "-hand", NIGHT_VARIANTS.contains(variant), false);
    if (List.of("default", "wide", "slim").contains(variant)) {
      test.step(
          "View " + frame + " in third person",
          () -> test.game.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
      capture(test, frame + "-third-person.png");
      test.step(
          "Return to first person", () -> test.game.options.setCameraType(CameraType.FIRST_PERSON));
    }
    test.step(
        "Place " + frame + " on a floor block through Use",
        () -> {
          expected.set(test.game.player.getMainHandItem().copy());
          useOn(test, support, Direction.UP);
        });
    test.await(
        "Read the placed block and its appearance data: " + frame,
        () -> {
          var state = test.game.level.getBlockState(support.above());
          if (!BuiltInRegistries.BLOCK.getKey(state.getBlock()).equals(id(item))) return false;
          var blockEntity = test.game.level.getBlockEntity(support.above());
          if (item.equals(SHARK)) {
            return blockEntity instanceof BlahajBlockEntity shark
                && ItemStack.isSameItemSameComponents(shark.getItemStack(), expected.get());
          }
          if (item.equals(PLUSHIE)) {
            return blockEntity instanceof PlushieBlockEntity plushie
                && expected.get().get(DataComponents.PROFILE).equals(plushie.getProfile());
          }
          return true;
        });
    test.step(
        "Clear the held item",
        () -> test.command("item replace entity @s weapon.mainhand with minecraft:air"));
    test.await(
        "Hide the item to isolate the placed model",
        () -> test.game.player.getMainHandItem().isEmpty());
    captureAtNoonAndMidnight(
        frame + "-placed", NIGHT_VARIANTS.contains(variant), variant.equals("negative"));
    if (List.of("default", "wide", "slim").contains(variant)) {
      moveCamera("See the side of the placed toy", -1.6, -1.75, -43, 25);
      capture(test, frame + "-placed-side.png");
    }
    if (item.equals(SHARK) || item.equals(PLUSHIE)) {
      test.step(
          "Recover " + frame + " through the placed block's loot table",
          () ->
              test.command(
                  "loot replace entity @s weapon.mainhand mine " + coordinates(support.above())));
      test.await(
          "The recovered toy retains its appearance: " + frame,
          () ->
              ItemStack.isSameItemSameComponents(
                  test.game.player.getMainHandItem(), expected.get()));
    }
    test.step(
        "Clear the gallery stand",
        () -> test.command("setblock " + coordinates(support.above()) + " minecraft:air"));
    test.await("Stand clear", () -> test.game.level.getBlockState(support.above()).isAir());
  }

  private void captureAtNoonAndMidnight(String frame, boolean night, boolean inspectLighting) {
    if (night) settleLighting();
    capture(test, frame + ".png");
    if (!night) return;
    setDaylight(18000);
    capture(test, frame + "-midnight.png");
    if (inspectLighting) {
      test.check(
          "A placed Negative shark keeps its tint and darkens at midnight",
          () -> {
            var frames = test.game.gameDirectory.toPath().resolve("screenshots");
            int[] noon = bodyColor(frames.resolve(frame + ".png"));
            int[] midnight = bodyColor(frames.resolve(frame + "-midnight.png"));
            return noon[0] > noon[1] + 10
                && noon[0] + noon[1] + noon[2] > midnight[0] + midnight[1] + midnight[2] + 40;
          });
    }
    setDaylight(6000);
  }

  private void setDaylight(int time) {
    test.step("Set daylight to " + time, () -> test.command("time set " + time));
    test.await(
        "The client observes the new daylight", () -> test.game.level.getDayTime() % 24000 == time);
    settleLighting();
  }

  private void settleLighting() {
    var start = new AtomicInteger();
    test.step("Allow scene lighting to settle", () -> start.set(test.game.player.tickCount));
    test.await("Scene lighting settled", () -> test.game.player.tickCount >= start.get() + 12);
  }

  private static int[] bodyColor(Path frame) {
    try (var bytes = Files.newInputStream(frame);
        var image = NativeImage.read(bytes)) {
      // This patch is inside the front of the shark below the crosshair in the fixed gallery view.
      int centerX = image.getWidth() / 2;
      int centerY = image.getHeight() * 59 / 100;
      int[] color = new int[3];
      for (int y = centerY - 2; y <= centerY + 2; y++) {
        for (int x = centerX - 2; x <= centerX + 2; x++) {
          int pixel = image.getPixelRGBA(x, y);
          color[0] += pixel & 0xff;
          color[1] += pixel >>> 8 & 0xff;
          color[2] += pixel >>> 16 & 0xff;
        }
      }
      return new int[] {color[0] / 25, color[1] / 25, color[2] / 25};
    } catch (IOException failure) {
      throw new UncheckedIOException(failure);
    }
  }

  private void addFlag(String flag) {
    equip(test, flag, stack -> {});
    capture(test, flag + "-hand.png");
    moveCamera("Face the hanging flag stand", 0.5, 1.25, 0, 0);
    test.step("Hang " + flag, () -> useOn(test, support.offset(0, 2, 4), Direction.NORTH));
    test.await(
        "The matching hanging flag spawns",
        () -> {
          for (var entity : test.game.level.entitiesForRendering()) {
            if (entity instanceof HangingFlagEntity hanging
                && hanging.getPickResult().is(BuiltInRegistries.ITEM.get(id(flag)))) return true;
          }
          return false;
        });
    test.step(
        "Clear the held flag",
        () -> test.command("item replace entity @s weapon.mainhand with minecraft:air"));
    test.await(
        "Hide the flag item to isolate the placed model",
        () -> test.game.player.getMainHandItem().isEmpty());
    capture(test, flag + "-placed.png");
    test.step(
        "Clear the flag stand",
        () -> test.command("kill @e[type=weaversparadise:hanging_flag_entity,distance=..8]"));
    test.await(
        "The flag stand is empty",
        () -> {
          for (var entity : test.game.level.entitiesForRendering()) {
            if (entity instanceof HangingFlagEntity) return false;
          }
          return true;
        });
  }

  private void fill(BlockPos first, BlockPos last, String block) {
    test.command("fill " + coordinates(first) + " " + coordinates(last) + " minecraft:" + block);
  }

  private void moveCamera(String description, double x, double z, int yaw, int pitch) {
    test.step(description, () -> faceStand(x, z, yaw, pitch));
    test.await(
        "The camera has reached the gallery viewpoint",
        () -> {
          var player = test.game.player;
          return Math.abs(player.getX() - (support.getX() + x)) < 0.05
              && Math.abs(player.getZ() - (support.getZ() + z)) < 0.05
              && Math.abs(player.getYRot() - yaw) < 1
              && Math.abs(player.getXRot() - pitch) < 1;
        });
  }

  private void faceStand(double x, double z, int yaw, int pitch) {
    test.command(
        "tp @s "
            + (support.getX() + x)
            + " "
            + (support.getY() + 1)
            + " "
            + (support.getZ() + z)
            + " "
            + yaw
            + " "
            + pitch);
  }

  private static String coordinates(BlockPos position) {
    return position.getX() + " " + position.getY() + " " + position.getZ();
  }

  private static void equip(ClientTest test, String item, Consumer<ItemStack> configure) {
    var expected = new AtomicReference<ItemStack>();
    test.step(
        "Equip " + item,
        () -> {
          var stack = BuiltInRegistries.ITEM.get(id(item)).getDefaultInstance();
          configure.accept(stack);
          expected.set(stack.copy());
          var playerId = test.game.player.getUUID();
          var server = test.game.getSingleplayerServer();
          server.execute(
              () -> {
                var player = server.getPlayerList().getPlayer(playerId);
                player.getInventory().setItem(0, stack);
              });
        });
    test.await(
        "The selected hand contains " + item + " with its requested appearance data",
        () ->
            ItemStack.isSameItemSameComponents(test.game.player.getMainHandItem(), expected.get()));
    var equippedTick = new AtomicInteger();
    test.step("Let the equipped item rise", () -> equippedTick.set(test.game.player.tickCount));
    test.await(
        "The item equip animation is complete",
        () -> test.game.player.tickCount >= equippedTick.get() + 10);
  }

  private static void useOn(ClientTest test, BlockPos block, Direction face) {
    var hit = Vec3.atCenterOf(block).relative(face, .5);
    test.game.gameMode.useItemOn(
        test.game.player, InteractionHand.MAIN_HAND, new BlockHitResult(hit, face, block, false));
  }

  private void verifyRendererReload() {
    Map<String, BlockEntityWithoutLevelRenderer> before = new LinkedHashMap<>();
    var reload = new AtomicReference<CompletableFuture<Void>>();
    test.step(
        "Compare repeated normal item renderer requests",
        () -> {
          for (var item : List.of(SHARK, PLUSHIE)) {
            var extension = IClientItemExtensions.of(BuiltInRegistries.ITEM.get(id(item)));
            var renderer = extension.getCustomRenderer();
            for (int request = 0; request < 70; request++) {
              if (renderer != extension.getCustomRenderer()) {
                throw new AssertionError("Repeated renderer bake for " + item);
              }
            }
            before.put(item, renderer);
          }
        });
    test.step("Reload client resources", () -> reload.set(test.game.reloadResourcePacks()));
    test.await(
        "Client resources have been reloaded",
        120,
        () ->
            reload.get().isDone()
                && !reload.get().isCompletedExceptionally()
                && test.game.getOverlay() == null);
    test.check(
        "Both items recreate and cache their new renderers after reload",
        () -> {
          for (var entry : before.entrySet()) {
            var extension =
                IClientItemExtensions.of(BuiltInRegistries.ITEM.get(id(entry.getKey())));
            var fresh = extension.getCustomRenderer();
            if (fresh == entry.getValue() || fresh != extension.getCustomRenderer()) return false;
          }
          return true;
        });
    addToy(SHARK, "reload", stack -> {});
    addToy(PLUSHIE, "reload", playerProfile(PlayerSkin.Model.SLIM));
  }

  private static void capture(ClientTest test, String name) {
    var directory = test.game.gameDirectory.toPath();
    test.step(
        "Schedule the rendered frame " + name,
        () ->
            NeoForge.EVENT_BUS.addListener(
                RenderFrameEvent.Post.class,
                new Consumer<RenderFrameEvent.Post>() {
                  @Override
                  public void accept(RenderFrameEvent.Post event) {
                    NeoForge.EVENT_BUS.unregister(this);
                    Screenshot.grab(
                        test.game.gameDirectory,
                        name,
                        test.game.getMainRenderTarget(),
                        result -> {});
                  }
                }));
    test.await(
        "Save the frame " + name,
        30,
        () -> Files.isRegularFile(directory.resolve("screenshots").resolve(name)));
  }
}
