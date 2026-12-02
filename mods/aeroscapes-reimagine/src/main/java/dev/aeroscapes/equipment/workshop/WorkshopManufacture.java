package dev.aeroscapes.equipment.workshop;

import dev.aeroscapes.progression.ProfessionDiscipline;
import dev.aeroscapes.races.ProfessionProgression;
import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;

public final class WorkshopManufacture {
  private static final String WORKSHOP = "overgeared";
  private static final String TEMPLATE = "diamond_upgrade_smithing_template";
  private static final Set<String> TOOLS = Set.of("axe", "pickaxe", "shovel", "hoe");
  private static final Set<String> ARMS =
      Set.of("sword", "sword_blade", "helmet", "chestplate", "leggings", "boots");
  private static final Set<String> STARTER_TOOLS = Set.of("stone", "copper");
  private static final Set<String> END_METALS = Set.of("thallasium", "terminite", "aeternium");

  private WorkshopManufacture() {}

  public static boolean allowed(Player player, ItemStack result, boolean forge) {
    String talent = requiredTalent(BuiltInRegistries.ITEM.getKey(result.getItem()), forge);
    return talent == null
        || player != null
            && (player.isCreative()
                || ProfessionProgression.hasTalent(player, ProfessionDiscipline.SMITHING, talent));
  }

  public static void explain(Player player) {
    if (player != null)
      player.displayClientMessage(
          Component.translatable("aeroscapes_reimagine.workshop.smithing_talent_required"), true);
  }

  public static boolean finishedEquipment(ItemStack stack) {
    var id = BuiltInRegistries.ITEM.getKey(stack.getItem());
    if (foreignEquipment(id)) return true;
    if (vanillaRequiredTalent(id, false) != null) return !id.getPath().endsWith("_blade");
    String path = id.getPath();
    int separator = path.indexOf('_');
    if (separator < 0) return false;
    String material = path.substring(0, separator);
    String kind = path.substring(separator + 1);
    if (!TOOLS.contains(kind) && (!ARMS.contains(kind) || kind.endsWith("_blade"))) return false;
    if ("betterend".equals(id.getNamespace())) {
      return END_METALS.contains(material)
          || ("crystalite".equals(material) && stack.getItem() instanceof ArmorItem);
    }
    return STARTER_TOOLS.contains(material)
        && (WORKSHOP.equals(id.getNamespace()) || "minecraft".equals(id.getNamespace()));
  }

  static boolean foreignEquipment(ResourceLocation item) {
    return EndNetherWorkshopMaterials.finishedEquipment(item)
        || WorkshopEquipmentMaterials.finishedEquipment(item);
  }

  static String requiredTalent(ResourceLocation item, boolean forge) {
    String talent = vanillaRequiredTalent(item, forge);
    if (talent == null) talent = EndNetherWorkshopMaterials.requiredTalent(item);
    if (talent == null) talent = WorkshopEquipmentMaterials.requiredTalent(item);
    return talent;
  }

  private static String vanillaRequiredTalent(ResourceLocation item, boolean forge) {
    String namespace = item.getNamespace();
    String path = item.getPath();
    if (forge && WORKSHOP.equals(namespace) && TEMPLATE.equals(path))
      return "manufacture_diamond_template";

    int materialEnd = path.indexOf('_');
    if (materialEnd < 0 || (!WORKSHOP.equals(namespace) && !"minecraft".equals(namespace)))
      return null;
    String material = path.substring(0, materialEnd);
    String tier =
        switch (material) {
          case "iron", "golden" -> "iron";
          case "steel", "diamond", "netherite" -> material;
          default -> null;
        };
    if (tier == null) return null;
    String kind = path.substring(materialEnd + 1);
    if (TOOLS.contains(kind)
        || (forge
            && kind.endsWith("_head")
            && TOOLS.contains(kind.substring(0, kind.length() - 5))))
      return "manufacture_" + tier + "_tools";
    if (ARMS.contains(kind)) return "manufacture_" + tier + "_arms";
    return null;
  }
}
