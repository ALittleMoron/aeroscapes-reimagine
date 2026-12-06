package dev.aeroscapes.regression;

import dev.aeroscapes.equipment.workshop.EndForge;
import dev.aeroscapes.equipment.workshop.EndForgeMenu;
import dev.aeroscapes.progression.ProfessionDiscipline;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.puffish.skillsmod.SkillsMod;
import org.betterx.bclib.recipes.AnvilRecipe;

final class EndForgeRegression {
  private EndForgeRegression() {}

  static void verify(ServerLevel level) {
    var recipes = level.getRecipeManager().getAllRecipesFor(AnvilRecipe.TYPE);
    var counts =
        recipes.stream()
            .filter(holder -> holder.id().getNamespace().equals("betterend"))
            .collect(
                Collectors.groupingBy(
                    holder -> holder.value().getAnvilLevel(), Collectors.counting()));
    require(counts.equals(Map.of(2, 8L, 3, 6L, 5, 7L)), "End recipe tiers: " + counts);
    var pos = level.getSharedSpawnPos().atY(level.getMaxBuildHeight() - 16);
    var previousBlock = level.getBlockState(pos);
    var previousBase = level.getBlockState(pos.below());
    var anvil =
        BuiltInRegistries.BLOCK.get(ResourceLocation.parse("overgeared:stone_smithing_anvil"));
    level.setBlockAndUpdate(pos.below(), Blocks.STONE.defaultBlockState());
    level.setBlockAndUpdate(pos, anvil.defaultBlockState());
    try (var session =
        TestShipPlayerSession.create(
            level, UUID.randomUUID(), "EndForge", Vec3.atBottomCenterOf(pos.north()), null)) {
      var player = session.player;
      player.gameMode.changeGameModeForPlayer(net.minecraft.world.level.GameType.SURVIVAL);
      SkillsMod.getInstance()
          .unlockSkill(player, ProfessionDiscipline.SMITHING.category(), "manufacture_iron_tools");
      var menu =
          new EndForgeMenu(41, player.getInventory(), ContainerLevelAccess.create(level, pos));
      player.containerMenu = menu;
      try {
        menu.getSlot(0).set(stack("minecraft:ender_pearl", 1));
        menu.getSlot(1).set(stack("betterend:iron_hammer", 1));
        require(menu.getSlot(3).getItem().isEmpty(), "Missing tooling must prevent dust");
        menu.getSlot(2).set(EndForge.toolingForLevel(2));
        require(
            menu.getSlot(3).hasItem(), "Pearl dust should be available with thallasium tooling");
        menu.clicked(3, 0, ClickType.PICKUP, player);
        require(
            menu.getCarried().is(stack("betterend:ender_dust", 1).getItem()),
            "The recipe produces End dust");
        require(menu.getSlot(0).getItem().isEmpty(), "Pearl input consumed");
        require(
            menu.getSlot(1).getItem().getDamageValue() == 5, "Native hammer consumes five wear");
        menu.setCarried(ItemStack.EMPTY);
        menu.getSlot(0).set(stack("betterend:ender_shard", 1));
        require(menu.getSlot(3).hasItem(), "Shard dust should use the same station");
        menu.getSlot(0).set(stack("aeroscapes_reimagine:worked_thallasium", 3));
        var pickaxe = stack("betterend:thallasium_pickaxe_head", 1).getItem();
        for (int attempt = 0; attempt < 6 && !menu.getSlot(3).getItem().is(pickaxe); attempt++) {
          menu.clickMenuButton(player, 1);
        }
        require(menu.getSlot(3).getItem().is(pickaxe), "Select the thallasium pickaxe head");
        menu.clicked(3, 0, ClickType.PICKUP, player);
        require(
            menu.getCarried().is(pickaxe) && menu.getSlot(0).getItem().isEmpty(),
            "The thallasium result consumes all three worked ingots");
        menu.setCarried(ItemStack.EMPTY);
        player.gameMode.changeGameModeForPlayer(net.minecraft.world.level.GameType.CREATIVE);
        menu.getSlot(0).set(stack("aeroscapes_reimagine:worked_terminite", 3));
        menu.getSlot(1).set(stack("betterend:diamond_hammer", 1));
        require(menu.getSlot(3).getItem().isEmpty(), "Thallasium tooling cannot shape terminite");
        menu.getSlot(2).set(EndForge.toolingForLevel(3));
        require(menu.getSlot(3).hasItem(), "Terminite tooling opens terminite outputs");
        menu.getSlot(0).set(stack("aeroscapes_reimagine:worked_aeternium", 3));
        menu.getSlot(1).set(stack("betterend:netherite_hammer", 1));
        require(menu.getSlot(3).getItem().isEmpty(), "Terminite tooling cannot shape aeternium");
        menu.getSlot(2).set(EndForge.toolingForLevel(5));
        require(menu.getSlot(3).hasItem(), "Aeternium tooling opens aeternium outputs");
      } finally {
        menu.removed(player);
        player.containerMenu = player.inventoryMenu;
      }
    } finally {
      level.setBlockAndUpdate(pos, previousBlock);
      level.setBlockAndUpdate(pos.below(), previousBase);
    }
  }

  private static ItemStack stack(String id, int count) {
    return new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(id)), count);
  }

  private static void require(boolean condition, String message) {
    if (!condition) throw new IllegalStateException(message);
  }
}
