package dev.aeroscapes.equipment.workshop;

import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class EndNetherWorkshopMaterials {
  private static final DeferredRegister.Items ITEMS =
      DeferredRegister.createItems("aeroscapes_reimagine");

  private static final Set<String> FINISHED =
      Set.of(
          "betterend:aeternium_axe",
          "betterend:aeternium_boots",
          "betterend:aeternium_chestplate",
          "betterend:aeternium_hammer",
          "betterend:aeternium_helmet",
          "betterend:aeternium_hoe",
          "betterend:aeternium_leggings",
          "betterend:aeternium_pickaxe",
          "betterend:aeternium_shovel",
          "betterend:aeternium_sword",
          "betterend:crystalite_boots",
          "betterend:crystalite_chestplate",
          "betterend:crystalite_helmet",
          "betterend:crystalite_leggings",
          "betterend:diamond_hammer",
          "betterend:golden_hammer",
          "betterend:iron_hammer",
          "betterend:netherite_hammer",
          "betterend:terminite_axe",
          "betterend:terminite_boots",
          "betterend:terminite_chestplate",
          "betterend:terminite_hammer",
          "betterend:terminite_helmet",
          "betterend:terminite_hoe",
          "betterend:terminite_leggings",
          "betterend:terminite_pickaxe",
          "betterend:terminite_shovel",
          "betterend:terminite_sword",
          "betterend:thallasium_axe",
          "betterend:thallasium_boots",
          "betterend:thallasium_chestplate",
          "betterend:thallasium_hammer",
          "betterend:thallasium_helmet",
          "betterend:thallasium_hoe",
          "betterend:thallasium_leggings",
          "betterend:thallasium_pickaxe",
          "betterend:thallasium_shovel",
          "betterend:thallasium_sword",
          "betternether:cincinnasite_axe",
          "betternether:cincinnasite_axe_diamond",
          "betternether:cincinnasite_boots",
          "betternether:cincinnasite_chestplate",
          "betternether:cincinnasite_helmet",
          "betternether:cincinnasite_hoe",
          "betternether:cincinnasite_hoe_diamond",
          "betternether:cincinnasite_leggings",
          "betternether:cincinnasite_pickaxe",
          "betternether:cincinnasite_pickaxe_diamond",
          "betternether:cincinnasite_shears",
          "betternether:cincinnasite_shovel",
          "betternether:cincinnasite_shovel_diamond",
          "betternether:cincinnasite_sword",
          "betternether:cincinnasite_sword_diamond",
          "betternether:flaming_ruby_axe",
          "betternether:flaming_ruby_boots",
          "betternether:flaming_ruby_chestplate",
          "betternether:flaming_ruby_helmet",
          "betternether:flaming_ruby_hoe",
          "betternether:flaming_ruby_leggings",
          "betternether:flaming_ruby_pickaxe",
          "betternether:flaming_ruby_shovel",
          "betternether:flaming_ruby_sword",
          "betternether:nether_ruby_axe",
          "betternether:nether_ruby_boots",
          "betternether:nether_ruby_chestplate",
          "betternether:nether_ruby_helmet",
          "betternether:nether_ruby_hoe",
          "betternether:nether_ruby_leggings",
          "betternether:nether_ruby_pickaxe",
          "betternether:nether_ruby_shovel",
          "betternether:nether_ruby_sword");

  static {
    ITEMS.registerSimpleItem("cincinnasite_axe_head");
    ITEMS.registerSimpleItem("cincinnasite_hoe_head");
    ITEMS.registerSimpleItem("cincinnasite_pickaxe_head");
    ITEMS.registerSimpleItem("cincinnasite_sword_blade");
    ITEMS.registerSimpleItem("end_diamond_hammer_head");
    ITEMS.registerSimpleItem("end_golden_hammer_head");
    ITEMS.registerSimpleItem("end_iron_hammer_head");
    ITEMS.registerSimpleItem("end_netherite_hammer_fitting");
    ITEMS.registerSimpleItem("nether_ruby_axe_head");
    ITEMS.registerSimpleItem("nether_ruby_hoe_head");
    ITEMS.registerSimpleItem("nether_ruby_pickaxe_head");
    ITEMS.registerSimpleItem("nether_ruby_shovel_head");
    ITEMS.registerSimpleItem("nether_ruby_sword_blade");
    ITEMS.registerSimpleItem("worked_aeternium");
    ITEMS.registerSimpleItem("worked_cincinnasite");
    ITEMS.registerSimpleItem("worked_terminite");
    ITEMS.registerSimpleItem("worked_terminite_hammer_head");
    ITEMS.registerSimpleItem("worked_thallasium");
    ITEMS.registerSimpleItem("worked_thallasium_hammer_head");
  }

  private EndNetherWorkshopMaterials() {}

  public static boolean finishedEquipment(ResourceLocation id) {
    return FINISHED.contains(id.toString());
  }

  public static String requiredTalent(ResourceLocation id) {
    return switch (id.toString()) {
      case "aeroscapes_reimagine:nether_ruby_sword_blade",
          "betterend:terminite_boots",
          "betterend:terminite_chestplate",
          "betterend:terminite_helmet",
          "betterend:terminite_leggings",
          "betterend:terminite_sword",
          "betternether:cincinnasite_sword_diamond",
          "betternether:nether_ruby_boots",
          "betternether:nether_ruby_chestplate",
          "betternether:nether_ruby_helmet",
          "betternether:nether_ruby_leggings",
          "betternether:nether_ruby_sword" ->
          "manufacture_diamond_arms";
      case "aeroscapes_reimagine:end_diamond_hammer_head",
          "aeroscapes_reimagine:nether_ruby_axe_head",
          "aeroscapes_reimagine:nether_ruby_hoe_head",
          "aeroscapes_reimagine:nether_ruby_pickaxe_head",
          "aeroscapes_reimagine:nether_ruby_shovel_head",
          "aeroscapes_reimagine:worked_terminite_hammer_head",
          "betterend:diamond_hammer",
          "betterend:terminite_axe",
          "betterend:terminite_hammer",
          "betterend:terminite_hoe",
          "betterend:terminite_pickaxe",
          "betterend:terminite_shovel",
          "betternether:cincinnasite_axe_diamond",
          "betternether:cincinnasite_hoe_diamond",
          "betternether:cincinnasite_pickaxe_diamond",
          "betternether:cincinnasite_shovel_diamond",
          "betternether:nether_ruby_axe",
          "betternether:nether_ruby_hoe",
          "betternether:nether_ruby_pickaxe",
          "betternether:nether_ruby_shovel" ->
          "manufacture_diamond_tools";
      case "aeroscapes_reimagine:cincinnasite_sword_blade",
          "betterend:thallasium_boots",
          "betterend:thallasium_chestplate",
          "betterend:thallasium_helmet",
          "betterend:thallasium_leggings",
          "betterend:thallasium_sword",
          "betternether:cincinnasite_boots",
          "betternether:cincinnasite_chestplate",
          "betternether:cincinnasite_helmet",
          "betternether:cincinnasite_leggings",
          "betternether:cincinnasite_sword" ->
          "manufacture_iron_arms";
      case "aeroscapes_reimagine:cincinnasite_axe_head",
          "aeroscapes_reimagine:cincinnasite_hoe_head",
          "aeroscapes_reimagine:cincinnasite_pickaxe_head",
          "aeroscapes_reimagine:end_golden_hammer_head",
          "aeroscapes_reimagine:end_iron_hammer_head",
          "aeroscapes_reimagine:worked_thallasium_hammer_head",
          "betterend:golden_hammer",
          "betterend:iron_hammer",
          "betterend:thallasium_axe",
          "betterend:thallasium_hammer",
          "betterend:thallasium_hoe",
          "betterend:thallasium_pickaxe",
          "betterend:thallasium_shovel",
          "betternether:cincinnasite_axe",
          "betternether:cincinnasite_hoe",
          "betternether:cincinnasite_pickaxe",
          "betternether:cincinnasite_shears",
          "betternether:cincinnasite_shovel" ->
          "manufacture_iron_tools";
      case "betterend:aeternium_boots",
          "betterend:aeternium_chestplate",
          "betterend:aeternium_helmet",
          "betterend:aeternium_leggings",
          "betterend:aeternium_sword",
          "betternether:flaming_ruby_boots",
          "betternether:flaming_ruby_chestplate",
          "betternether:flaming_ruby_helmet",
          "betternether:flaming_ruby_leggings",
          "betternether:flaming_ruby_sword" ->
          "manufacture_netherite_arms";
      case "aeroscapes_reimagine:end_netherite_hammer_fitting",
          "betterend:aeternium_axe",
          "betterend:aeternium_hammer",
          "betterend:aeternium_hoe",
          "betterend:aeternium_pickaxe",
          "betterend:aeternium_shovel",
          "betterend:netherite_hammer",
          "betternether:flaming_ruby_axe",
          "betternether:flaming_ruby_hoe",
          "betternether:flaming_ruby_pickaxe",
          "betternether:flaming_ruby_shovel" ->
          "manufacture_netherite_tools";
      default -> null;
    };
  }

  public static void register(IEventBus bus) {
    ITEMS.register(bus);
  }
}
