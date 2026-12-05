package dev.aeroscapes.end;

import com.mojang.serialization.JsonOps;
import com.yanny.aci.api.NumberExpr;
import com.yanny.aci.tooltip.TooltipNode;
import com.yanny.ali.api.AliEntrypoint;
import com.yanny.ali.api.IDataNode;
import com.yanny.ali.api.IItemNode;
import com.yanny.ali.api.IOperation;
import com.yanny.ali.api.IServerUtils;
import com.yanny.ali.plugin.common.nodes.ItemNode;
import com.yanny.ali.plugin.glm.GlobalLootModifierUtils;
import com.yanny.ali.plugin.glm.IGlobalLootModifierPlugin;
import com.yanny.ali.plugin.glm.IPageLootModifier;
import com.yanny.ali.plugin.glm.LootPage;
import com.yanny.ali.plugin.glm.Match;
import com.yanny.ali.plugin.glm.PageMatch;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.RegistryOps;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.loot.functions.EnchantRandomlyFunction;

@AliEntrypoint
public final class EndExpeditionLootInfo implements IGlobalLootModifierPlugin {
  @Override
  public String getModId() {
    return "aeroscapes_reimagine";
  }

  @Override
  public void registerGlobalLootModifier(IRegistry registry) {
    registry.registerGlobalLootModifier(EndExpeditionCache.class, EndExpeditionLootInfo::describe);
  }

  private static Optional<IPageLootModifier> describe(
      IServerUtils utils, EndExpeditionCache modifier) {
    var conditions = modifier.lootConditions();
    var described =
        GlobalLootModifierUtils.getLootModifier(
            utils, modifier, conditions, (page, unexplained) -> operations(utils, page));
    return Optional.of(
        new IPageLootModifier() {
          @Override
          public PageMatch test(LootPage page) {
            if (!EndExpeditionCache.replacesElytra(page.tableId())) return PageMatch.NO;
            return conditions.isEmpty()
                ? new PageMatch(Match.YES, List.of())
                : described.test(page);
          }

          @Override
          public List<IOperation> getOperations(LootPage page, PageMatch match) {
            return described.getOperations(page, match);
          }
        });
  }

  private static List<IOperation> operations(IServerUtils utils, LootPage page) {
    boolean castle = EndExpeditionCache.isCastleVault(page.tableId());
    var elytra =
        new IOperation.ReplaceOperation(
            stack -> stack.is(Items.ELYTRA),
            node ->
                replacement(
                    (IItemNode) node,
                    castle ? Items.PURPLE_SHULKER_BOX : Items.SHULKER_SHELL,
                    castle ? 1 : 2));
    if (!castle) return List.of(elytra);
    var waxWings =
        new IOperation.ReplaceOperation(
            stack -> stack.is(Items.BOOK) || stack.is(Items.ENCHANTED_BOOK),
            node -> {
              var book = (IItemNode) node;
              return isWaxWingsBook(utils, book)
                  ? replacement(book, Items.PURPUR_BLOCK, 8)
                  : List.of(node);
            });
    return List.of(elytra, waxWings);
  }

  private static List<IDataNode> replacement(IItemNode original, Item item, int count) {
    return List.of(
        new ItemNode(
            original.getChance(),
            NumberExpr.constant(count),
            new ItemStack(item),
            TooltipNode.empty(),
            List.of(),
            original.getConditions()));
  }

  private static boolean isWaxWingsBook(IServerUtils utils, IItemNode book) {
    if (book.getItems().stream().anyMatch(EndExpeditionCache::isWaxWingsBook)) return true;
    var lookup = utils.lookupProvider();
    var tag = TagKey.create(Registries.ENCHANTMENT, EndExpeditionCache.WAX_WINGS);
    boolean onlyWaxWings =
        lookup
            .lookup(Registries.ENCHANTMENT)
            .flatMap(enchantments -> enchantments.get(tag))
            .filter(values -> values.size() == 1)
            .map(values -> values.get(0).is(EndExpeditionCache.WAX_WINGS))
            .orElse(false);
    if (!onlyWaxWings) return false;
    var ops = RegistryOps.create(JsonOps.INSTANCE, lookup);
    String tagId = "#" + EndExpeditionCache.WAX_WINGS;
    return book.getFunctions().stream()
        .filter(EnchantRandomlyFunction.class::isInstance)
        .map(EnchantRandomlyFunction.class::cast)
        .anyMatch(
            function ->
                EnchantRandomlyFunction.CODEC
                    .codec()
                    .encodeStart(ops, function)
                    .result()
                    .filter(value -> value.isJsonObject() && value.getAsJsonObject().has("options"))
                    .map(value -> value.getAsJsonObject().get("options"))
                    .filter(
                        value -> value.isJsonPrimitive() && value.getAsJsonPrimitive().isString())
                    .map(value -> value.getAsString().equals(tagId))
                    .orElse(false));
  }
}
