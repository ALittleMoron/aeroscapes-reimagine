package dev.aeroscapes.end;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.aeroscapes.enchanting.LibraryBooks;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentLinkedQueue;
import me.alfie.immersiveenchanting.datapack.enchantment_cost.CostRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.BuiltinStructures;
import net.minecraft.world.level.levelgen.structure.structures.EndCityPieces;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.loot.LootModifier;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import net.neoforged.neoforge.registries.RegisterEvent;

@EventBusSubscriber(modid = "aeroscapes_reimagine")
public final class EndExpeditionCache extends LootModifier {
  private static final ResourceLocation ID =
      ResourceLocation.parse("aeroscapes_reimagine:end_expedition_cache");
  private static final Set<ResourceLocation> CASTLE_VAULTS =
      Set.of(
          ResourceLocation.parse("nova_structures:chests/end_castle/vault_brigattine"),
          ResourceLocation.parse("nova_structures:chests/end_castle/vault_galleon"),
          ResourceLocation.parse("nova_structures:chests/end_castle/vault_slope"));
  private static final Set<ResourceLocation> OTHER_ELYTRA_LOOT =
      Set.of(
          ResourceLocation.parse("betterend:chests/end_village_bonus_loot"),
          ResourceLocation.parse("tide:chests/crates/end"));
  static final ResourceLocation WAX_WINGS = ResourceLocation.parse("nova_structures:wax_wings");
  private static final MapCodec<EndExpeditionCache> CODEC =
      RecordCodecBuilder.mapCodec(
          instance -> codecStart(instance).apply(instance, EndExpeditionCache::new));
  private static final ConcurrentLinkedQueue<ItemFrame> PENDING_FRAMES =
      new ConcurrentLinkedQueue<>();

  private EndExpeditionCache(LootItemCondition[] conditions) {
    super(conditions);
  }

  @SubscribeEvent
  public static void register(RegisterEvent event) {
    event.register(NeoForgeRegistries.Keys.GLOBAL_LOOT_MODIFIER_SERIALIZERS, ID, () -> CODEC);
  }

  public static ItemStack atFrame(ItemFrame frame) {
    if (!(frame.level() instanceof ServerLevel level)) return new ItemStack(Items.ELYTRA);
    return create(RandomSource.create(level.getSeed() ^ frame.getPos().asLong()));
  }

  private static ItemStack create(RandomSource random) {
    ItemStack cache = new ItemStack(Items.PURPLE_SHULKER_BOX);
    ItemStack book =
        ModList.get().isLoaded("immersiveenchanting")
            ? LibraryBooks.rollAdvancedBook(random, CostRegistry.server())
            : ItemStack.EMPTY;
    cache.set(
        DataComponents.CONTAINER,
        ItemContainerContents.fromItems(
            List.of(
                new ItemStack(Items.BAKED_POTATO, 8),
                new ItemStack(Items.ENDER_PEARL, 4),
                new ItemStack(Items.SPIRE_ARMOR_TRIM_SMITHING_TEMPLATE),
                book)));
    return cache;
  }

  @Override
  public MapCodec<EndExpeditionCache> codec() {
    return CODEC;
  }

  @Override
  protected ObjectArrayList<ItemStack> doApply(
      ObjectArrayList<ItemStack> loot, LootContext context) {
    ResourceLocation table = context.getQueriedLootTableId();
    if (!replacesElytra(table)) return loot;
    boolean castle = isCastleVault(table);
    for (int index = 0; index < loot.size(); index++) {
      ItemStack stack = loot.get(index);
      if (stack.is(Items.ELYTRA)) {
        loot.set(
            index, castle ? create(context.getRandom()) : new ItemStack(Items.SHULKER_SHELL, 2));
      } else if (castle && isWaxWingsBook(stack)) {
        loot.set(index, new ItemStack(Items.PURPUR_BLOCK, 8));
      }
    }
    return loot;
  }

  static boolean isCastleVault(ResourceLocation table) {
    return CASTLE_VAULTS.contains(table);
  }

  static boolean replacesElytra(ResourceLocation table) {
    return isCastleVault(table) || OTHER_ELYTRA_LOOT.contains(table);
  }

  List<LootItemCondition> lootConditions() {
    return List.of(conditions);
  }

  static boolean isWaxWingsBook(ItemStack stack) {
    return stack.is(Items.ENCHANTED_BOOK)
        && stack
            .getOrDefault(DataComponents.STORED_ENCHANTMENTS, ItemEnchantments.EMPTY)
            .keySet()
            .stream()
            .anyMatch(effect -> effect.is(WAX_WINGS));
  }

  @SubscribeEvent
  public static void queueLegacyFrame(EntityJoinLevelEvent event) {
    if (event.loadedFromDisk()
        && event.getLevel() instanceof ServerLevel level
        && level.dimension() == Level.END
        && event.getEntity() instanceof ItemFrame frame
        && isUnalteredFrame(frame)) {
      PENDING_FRAMES.add(frame);
    }
  }

  @SubscribeEvent
  public static void replaceLegacyFrames(ServerTickEvent.Post event) {
    int pending = PENDING_FRAMES.size();
    for (int index = 0; index < pending; index++) {
      ItemFrame frame = PENDING_FRAMES.poll();
      if (frame == null) return;
      if (frame.isRemoved() || !(frame.level() instanceof ServerLevel level)) continue;
      if (level.getServer() != event.getServer() || !isUnalteredFrame(frame)) continue;
      BlockPos position = frame.getPos();
      if (level.getChunkSource().getChunkNow(position.getX() >> 4, position.getZ() >> 4) == null) {
        PENDING_FRAMES.add(frame);
        continue;
      }
      if (level.getEntity(frame.getUUID()) == frame && isOriginalShipMarker(level, frame)) {
        frame.setItem(atFrame(frame));
      }
    }
  }

  @SubscribeEvent
  public static void clearLegacyFrames(ServerStoppedEvent event) {
    PENDING_FRAMES.clear();
  }

  private static boolean isUnalteredFrame(ItemFrame frame) {
    return frame.getType() == EntityType.ITEM_FRAME
        && frame.getRotation() == 0
        && !frame.isInvisible()
        && ItemStack.isSameItemSameComponents(frame.getItem(), Items.ELYTRA.getDefaultInstance());
  }

  private static boolean isOriginalShipMarker(ServerLevel level, ItemFrame frame) {
    BlockPos position = frame.getPos();
    var start =
        level
            .structureManager()
            .getStructureWithPieceAt(
                position, structure -> structure.is(BuiltinStructures.END_CITY));
    for (var piece : start.getPieces()) {
      if (!(piece instanceof EndCityPieces.EndCityPiece template)
          || !piece.getBoundingBox().isInside(position)
          || frame.getDirection() != template.placeSettings().getRotation().rotate(Direction.SOUTH))
        continue;
      var markers =
          template
              .template()
              .filterBlocks(
                  template.templatePosition(), template.placeSettings(), Blocks.STRUCTURE_BLOCK);
      for (var marker : markers) {
        CompoundTag data = marker.nbt();
        if (position.equals(marker.pos())
            && data != null
            && data.getString("mode").equals("DATA")
            && data.getString("metadata").startsWith("Elytra")) return true;
      }
    }
    return false;
  }
}
