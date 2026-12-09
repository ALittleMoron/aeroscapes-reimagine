package dev.aeroscapes.equipment.workshop;

import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class WorkshopEquipmentMaterials {
  private static final DeferredRegister.Items ITEMS =
      DeferredRegister.createItems("aeroscapes_reimagine");
  private static final Set<String> FINISHED =
      Set.of(
          "betterarcheology:iron_brush",
          "betterarcheology:netherite_brush",
          "chipped:chisel",
          "create:copper_backtank",
          "create:copper_diving_boots",
          "create:copper_diving_helmet",
          "create:extendo_grip",
          "create:goggles",
          "create:netherite_backtank",
          "create:netherite_diving_boots",
          "create:netherite_diving_helmet",
          "create:potato_cannon",
          "create:wrench",
          "create_aeronautics_throwable_rope_connector:rope_connector_launcher",
          "createbigcannons:block_armor_inspection_tool",
          "createbigcannons:cannon_welder",
          "createdieselgenerators:chemical_sprayer",
          "createdieselgenerators:hammer",
          "createdieselgenerators:oil_scanner",
          "createdieselgenerators:wire_cutters",
          "createmetallurgy:cute_transfer_ladle",
          "crittersandcompanions:gold_dragonfly_armor",
          "crittersandcompanions:iron_dragonfly_armor",
          "crittersandcompanions:netherite_dragonfly_armor",
          "eclipticseasons:salt_wand",
          "exposure:camera",
          "farmersdelight:golden_knife",
          "farmersdelight:iron_knife",
          "farmersdelight:netherite_knife",
          "farmersdelight:skillet",
          "fluidlogistics:hand_pointer",
          "handcrafted:hammer",
          "hexcasting:artifact",
          "hexcasting:cypher",
          "hexcasting:jeweler_hammer",
          "hexcasting:trinket",
          "hybrid_aquatic:barbed_hook",
          "hybrid_aquatic:diving_boots",
          "hybrid_aquatic:diving_helmet",
          "hybrid_aquatic:diving_leggings",
          "hybrid_aquatic:diving_suit",
          "hybrid_aquatic:magnetic_hook",
          "irons_spellbooks:amethyst_rapier",
          "irons_spellbooks:artificer_cane",
          "irons_spellbooks:boreal_blade",
          "irons_spellbooks:copper_spell_book",
          "irons_spellbooks:cursed_doll_spell_book",
          "irons_spellbooks:gold_spell_book",
          "irons_spellbooks:graybeard_staff",
          "irons_spellbooks:hellrazor",
          "irons_spellbooks:ice_spell_book",
          "irons_spellbooks:infernal_sorcerer_chestplate",
          "irons_spellbooks:iron_spell_book",
          "irons_spellbooks:legionnaire_flamberge",
          "irons_spellbooks:mana_ring",
          "irons_spellbooks:netherite_mage_boots",
          "irons_spellbooks:netherite_mage_chestplate",
          "irons_spellbooks:netherite_mage_helmet",
          "irons_spellbooks:netherite_mage_leggings",
          "irons_spellbooks:netherite_spell_book",
          "irons_spellbooks:paladin_chestplate",
          "irons_spellbooks:pyrium_staff",
          "irons_spellbooks:spellbreaker",
          "irons_spellbooks:twilight_gale",
          "legendarysurvivaloverhaul:canteen",
          "legendarysurvivaloverhaul:large_canteen",
          "littletiles:chisel",
          "littletiles:hammer",
          "littletiles:wrench",
          "mca:comb",
          "mca:needle_and_thread",
          "minecolonies:assistanthammer_gold",
          "minecolonies:build_goggles",
          "minecolonies:spear",
          "minecraft:chainmail_boots",
          "minecraft:chainmail_chestplate",
          "minecraft:chainmail_helmet",
          "minecraft:chainmail_leggings",
          "minecraft:crossbow",
          "minecraft:shield",
          "minecraft:spyglass",
          "quark:flamerang",
          "quark:trowel",
          "simulated:plunger_launcher",
          "sophisticatedstorage:storage_tool",
          "supplementaries:wrench",
          "theurgy:divination_rod_t2",
          "theurgy:divination_rod_t4",
          "theurgy:mercurial_wand",
          "tide:golden_fishing_rod",
          "tide:iron_fishing_rod",
          "tide:netherite_fishing_rod",
          "endurance:copper_grappling_hook",
          "endurance:diamond_grappling_hook",
          "endurance:gold_grappling_hook",
          "endurance:iron_grappling_hook",
          "endurance:netherite_grappling_hook");

  private WorkshopEquipmentMaterials() {}

  public static void register(IEventBus bus) {
    ITEMS.registerSimpleItem("forged_andesite_alloy");
    ITEMS.registerSimpleItem("forged_arcane");
    ITEMS.registerSimpleItem("forged_brass");
    ITEMS.registerSimpleItem("forged_copper");
    ITEMS.registerSimpleItem("forged_copper_block");
    ITEMS.registerSimpleItem("forged_gold");
    ITEMS.registerSimpleItem("forged_gold_fastener");
    ITEMS.registerSimpleItem("forged_iron");
    ITEMS.registerSimpleItem("forged_iron_bars");
    ITEMS.registerSimpleItem("forged_iron_chain");
    ITEMS.registerSimpleItem("forged_iron_fastener");
    ITEMS.registerSimpleItem("forged_mithril");
    ITEMS.registerSimpleItem("forged_mithril_scrap");
    ITEMS.registerSimpleItem("forged_netherite");
    ITEMS.registerSimpleItem("forged_netherite_scrap");
    ITEMS.registerSimpleItem("forged_palladium");
    ITEMS.registerSimpleItem("forged_pyrium");
    ITEMS.registerSimpleItem("forged_steel");
    ITEMS.registerSimpleItem("heated_andesite_alloy");
    ITEMS.registerSimpleItem("heated_arcane");
    ITEMS.registerSimpleItem("heated_brass");
    ITEMS.registerSimpleItem("heated_gold");
    ITEMS.registerSimpleItem("heated_iron_chain");
    ITEMS.registerSimpleItem("heated_mithril");
    ITEMS.registerSimpleItem("heated_mithril_scrap");
    ITEMS.registerSimpleItem("heated_netherite");
    ITEMS.registerSimpleItem("heated_netherite_scrap");
    ITEMS.registerSimpleItem("heated_palladium");
    ITEMS.registerSimpleItem("heated_pyrium");
    ITEMS.registerSimpleItem("pyrium_staff_blank");
    ITEMS.register(bus);
  }

  public static boolean finishedEquipment(ResourceLocation id) {
    return FINISHED.contains(id.toString());
  }

  public static String requiredTalent(ResourceLocation id) {
    return switch (id.toString()) {
      case "irons_spellbooks:boreal_blade",
          "irons_spellbooks:ice_spell_book",
          "irons_spellbooks:paladin_chestplate",
          "irons_spellbooks:spellbreaker",
          "irons_spellbooks:twilight_gale" ->
          "manufacture_diamond_arms";
      case "endurance:diamond_grappling_hook" -> "manufacture_diamond_tools";
      case "crittersandcompanions:gold_dragonfly_armor",
          "crittersandcompanions:iron_dragonfly_armor",
          "farmersdelight:skillet",
          "irons_spellbooks:amethyst_rapier",
          "irons_spellbooks:artificer_cane",
          "irons_spellbooks:gold_spell_book",
          "irons_spellbooks:graybeard_staff",
          "irons_spellbooks:iron_spell_book",
          "minecolonies:build_goggles",
          "minecraft:chainmail_boots",
          "minecraft:chainmail_chestplate",
          "minecraft:chainmail_helmet",
          "minecraft:chainmail_leggings",
          "minecraft:crossbow",
          "minecraft:shield" ->
          "manufacture_iron_arms";
      case "betterarcheology:iron_brush",
          "chipped:chisel",
          "create:potato_cannon",
          "create:wrench",
          "create_aeronautics_throwable_rope_connector:rope_connector_launcher",
          "createbigcannons:block_armor_inspection_tool",
          "createdieselgenerators:hammer",
          "createdieselgenerators:oil_scanner",
          "createdieselgenerators:wire_cutters",
          "createmetallurgy:cute_transfer_ladle",
          "eclipticseasons:salt_wand",
          "exposure:camera",
          "farmersdelight:golden_knife",
          "farmersdelight:iron_knife",
          "handcrafted:hammer",
          "hexcasting:artifact",
          "hexcasting:jeweler_hammer",
          "hexcasting:trinket",
          "legendarysurvivaloverhaul:canteen",
          "littletiles:chisel",
          "littletiles:hammer",
          "littletiles:wrench",
          "mca:comb",
          "mca:needle_and_thread",
          "minecolonies:assistanthammer_gold",
          "minecolonies:spear",
          "quark:trowel",
          "simulated:plunger_launcher",
          "sophisticatedstorage:storage_tool",
          "theurgy:divination_rod_t2",
          "tide:golden_fishing_rod",
          "tide:iron_fishing_rod",
          "endurance:gold_grappling_hook",
          "endurance:iron_grappling_hook" ->
          "manufacture_iron_tools";
      case "create:netherite_backtank",
          "create:netherite_diving_boots",
          "create:netherite_diving_helmet",
          "crittersandcompanions:netherite_dragonfly_armor",
          "irons_spellbooks:hellrazor",
          "irons_spellbooks:infernal_sorcerer_chestplate",
          "irons_spellbooks:legionnaire_flamberge",
          "irons_spellbooks:netherite_mage_boots",
          "irons_spellbooks:netherite_mage_chestplate",
          "irons_spellbooks:netherite_mage_helmet",
          "irons_spellbooks:netherite_mage_leggings",
          "irons_spellbooks:netherite_spell_book",
          "irons_spellbooks:pyrium_staff" ->
          "manufacture_netherite_arms";
      case "betterarcheology:netherite_brush",
          "farmersdelight:netherite_knife",
          "legendarysurvivaloverhaul:large_canteen",
          "quark:flamerang",
          "theurgy:divination_rod_t4",
          "tide:netherite_fishing_rod",
          "endurance:netherite_grappling_hook" ->
          "manufacture_netherite_tools";
      case "irons_spellbooks:cursed_doll_spell_book" -> "manufacture_steel_arms";
      case "create:extendo_grip", "createbigcannons:cannon_welder", "fluidlogistics:hand_pointer" ->
          "manufacture_steel_tools";
      case "aeroscapes_reimagine:pyrium_staff_blank" -> "manufacture_netherite_arms";
      default -> null;
    };
  }
}
