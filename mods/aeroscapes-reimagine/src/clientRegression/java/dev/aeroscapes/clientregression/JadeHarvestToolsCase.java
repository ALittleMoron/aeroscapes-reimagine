package dev.aeroscapes.clientregression;

import java.util.List;
import java.util.Objects;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

final class JadeHarvestToolsCase {
  private JadeHarvestToolsCase() {}

  static void add(ClientTest test) {
    test.fixture("rescue");
    test.step(
        "Jade recommends the first valid pack pickaxe for each harvest tier",
        () -> verifyTools(test));
    test.step(
        "The localized deepslate iron description names copper",
        () -> {
          var text = I18n.get("lore.minecraft.deepslate_iron_ore");
          var expected =
              test.game.getLanguageManager().getSelected().equals("ru_ru")
                  ? "медной киркой"
                  : "copper pickaxe";
          ClientTest.require(
              text.contains(expected), "Unexpected deepslate iron description: " + text);
        });
  }

  private static void verifyTools(ClientTest test) {
    var player = Objects.requireNonNull(test.game.player);
    var level = Objects.requireNonNull(test.game.level);
    var pos = player.blockPosition();
    var previous = player.getMainHandItem();
    try {
      var provider = Class.forName("snownee.jade.addon.harvest.HarvestToolProvider");
      var getTools = provider.getMethod("getTool", BlockState.class, Level.class, BlockPos.class);
      var proxy = Class.forName("snownee.jade.util.CommonProxy");
      var correct =
          proxy.getMethod(
              "isCorrectToolForDrops", BlockState.class, Player.class, Level.class, BlockPos.class);
      var copper = BuiltInRegistries.ITEM.get(ResourceLocation.parse("overgeared:copper_pickaxe"));
      var iron = BuiltInRegistries.ITEM.getKey(Items.IRON_PICKAXE).toString();
      for (var sample :
          List.of(
              new Ore("minecraft:copper_ore", "minecraft:stone_pickaxe"),
              new Ore("minecraft:iron_ore", "overgeared:copper_pickaxe"),
              new Ore("minecraft:deepslate_iron_ore", "overgeared:copper_pickaxe"),
              new Ore("natures_spirit:chert_iron_ore", "overgeared:copper_pickaxe"),
              new Ore("aeroscapes_reimagine:blackstone_iron_ore", "overgeared:copper_pickaxe"),
              new Ore("irons_spellbooks:mithril_ore", "minecraft:netherite_pickaxe"),
              new Ore("irons_spellbooks:deepslate_mithril_ore", "minecraft:netherite_pickaxe"),
              new Ore("minecraft:iron_block", "overgeared:copper_pickaxe"),
              new Ore("minecraft:raw_iron_block", "overgeared:copper_pickaxe"),
              new Ore("minecraft:redstone_ore", iron),
              new Ore("create:zinc_ore", iron),
              new Ore("minecraft:obsidian", "overgeared:steel_pickaxe"),
              new Ore("minecraft:crying_obsidian", "overgeared:steel_pickaxe"),
              new Ore("minecraft:ancient_debris", "minecraft:diamond_pickaxe"))) {
        var state =
            BuiltInRegistries.BLOCK.get(ResourceLocation.parse(sample.block())).defaultBlockState();
        var expected = BuiltInRegistries.ITEM.get(ResourceLocation.parse(sample.pickaxe()));
        var tools = (List<?>) getTools.invoke(null, state, level, pos);
        ClientTest.require(
            tools.stream()
                .anyMatch(candidate -> candidate instanceof ItemStack stack && stack.is(expected)),
            sample.block() + " should recommend " + sample.pickaxe() + ", got " + tools);
        if (expected == copper) {
          player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STONE_PICKAXE));
          ClientTest.require(
              !(boolean) correct.invoke(null, state, player, level, pos),
              "Jade must show × while holding stone at " + sample.block());
          player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(copper));
          ClientTest.require(
              (boolean) correct.invoke(null, state, player, level, pos),
              "Jade must show a check while holding copper at " + sample.block());
        }
      }
    } catch (ReflectiveOperationException failure) {
      throw new AssertionError("Pinned Jade harvest provider is unavailable", failure);
    } finally {
      player.setItemInHand(InteractionHand.MAIN_HAND, previous);
    }
  }

  private record Ore(String block, String pickaxe) {}
}
