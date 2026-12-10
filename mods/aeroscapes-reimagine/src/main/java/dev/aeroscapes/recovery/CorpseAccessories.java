package dev.aeroscapes.recovery;

import de.maxhenkel.corpse.entities.CorpseEntity;
import de.maxhenkel.corpse.gui.CorpseContainerBase;
import dev.aeroscapes.equipment.client.CorpseAccessoriesScreen;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.stream.IntStream;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import org.jetbrains.annotations.Nullable;
import top.theillusivec4.curios.api.CuriosApi;

@EventBusSubscriber(modid = "aeroscapes_reimagine")
public final class CorpseAccessories {
  private static final ResourceLocation SLOT_DATA =
      ResourceLocation.parse("corpsecurioscompat:curio_slot_data");
  private static final String HIDDEN_SLOTS = "aeroscapes_reimagine:corpse_hidden_curios";
  private static final int MAX_PREVIEW_ITEMS = 256;
  private static final Map<CorpseContainerBase, List<ItemStack>> SENT = new WeakHashMap<>();

  private CorpseAccessories() {}

  @SubscribeEvent
  public static void register(RegisterPayloadHandlersEvent event) {
    if (!ModList.get().isLoaded("corpsecurioscompat")) return;
    event
        .registrar("1")
        .optional()
        .playToClient(
            Snapshot.TYPE,
            Snapshot.CODEC,
            (snapshot, context) -> CorpseAccessoriesScreen.receive(snapshot));
  }

  @SubscribeEvent
  public static void captureVisibility(EntityJoinLevelEvent event) {
    if (event.loadedFromDisk()
        || !ModList.get().isLoaded("corpsecurioscompat")
        || !(event.getLevel() instanceof ServerLevel level)
        || !(event.getEntity() instanceof CorpseEntity corpse)) return;
    corpse
        .getCorpseUUID()
        .map(level::getPlayerByUUID)
        .flatMap(CuriosApi::getCuriosInventory)
        .ifPresent(
            inventory -> {
              var hiddenSlots = new CompoundTag();
              inventory
                  .getCurios()
                  .forEach(
                      (identifier, slot) -> {
                        var renders = slot.getRenders();
                        var hidden = new ArrayList<Integer>();
                        for (int index = 0; index < renders.size(); index++)
                          if (!renders.get(index)) hidden.add(index);
                        if (!hidden.isEmpty()) hiddenSlots.putIntArray(identifier, hidden);
                      });
              if (!hiddenSlots.isEmpty()) corpse.getPersistentData().put(HIDDEN_SLOTS, hiddenSlots);
            });
  }

  @SubscribeEvent
  public static void syncOpenMenu(PlayerTickEvent.Post event) {
    if (!(event.getEntity() instanceof ServerPlayer player)
        || player.tickCount % 5 != 0
        || !player.connection.hasChannel(Snapshot.TYPE)
        || !ModList.get().isLoaded("corpsecurioscompat")
        || !(player.containerMenu instanceof CorpseContainerBase menu)
        || !menu.stillValid(player)) return;
    var corpse = menu.getCorpse();
    if (corpse == null) return;
    var component = BuiltInRegistries.DATA_COMPONENT_TYPE.get(SLOT_DATA);
    if (component == null) return;
    // The main Corpse menu synchronizes only a boolean for additional items.
    var equipped =
        corpse.getDeath().getAdditionalItems().stream()
            .filter(stack -> !stack.isEmpty() && stack.has(component))
            .limit(MAX_PREVIEW_ITEMS)
            .toList();
    var previous = SENT.get(menu);
    if (previous != null
        && previous.size() == equipped.size()
        && IntStream.range(0, equipped.size())
            .allMatch(index -> ItemStack.matches(previous.get(index), equipped.get(index)))) return;
    var snapshot = equipped.stream().map(ItemStack::copy).toList();
    SENT.put(menu, snapshot);
    PacketDistributor.sendToPlayer(
        player,
        new Snapshot(
            menu.containerId, snapshot, corpse.getPersistentData().getCompound(HIDDEN_SLOTS)));
  }

  public static @Nullable SavedSlot savedSlot(ItemStack stack) {
    var component = BuiltInRegistries.DATA_COMPONENT_TYPE.get(SLOT_DATA);
    if (component == null) return null;
    var data = slotData(component, stack);
    if (data == null || !data.getBoolean("wasEquipped")) return null;
    int index = data.getInt("slotIndex");
    var identifier = data.getString("slotType");
    if (identifier.isEmpty() || index < 0 || index >= MAX_PREVIEW_ITEMS) return null;
    return new SavedSlot(identifier, index, data.getBoolean("isCosmetic"));
  }

  private static <T> @Nullable CompoundTag slotData(
      DataComponentType<T> component, ItemStack stack) {
    var value = stack.get(component);
    if (value == null || component.codec() == null) return null;
    var encoded = component.codec().encodeStart(NbtOps.INSTANCE, value).result().orElse(null);
    return encoded instanceof CompoundTag compound ? compound : null;
  }

  public record SavedSlot(String identifier, int index, boolean cosmetic) {}

  public record Snapshot(int menuId, List<ItemStack> items, CompoundTag hiddenSlots)
      implements CustomPacketPayload {
    private static final Type<Snapshot> TYPE =
        new Type<>(ResourceLocation.parse("aeroscapes_reimagine:corpse_accessories"));
    private static final StreamCodec<RegistryFriendlyByteBuf, Snapshot> CODEC =
        StreamCodec.composite(
            ByteBufCodecs.VAR_INT,
            Snapshot::menuId,
            ItemStack.STREAM_CODEC.apply(ByteBufCodecs.list(MAX_PREVIEW_ITEMS)),
            Snapshot::items,
            ByteBufCodecs.COMPOUND_TAG,
            Snapshot::hiddenSlots,
            Snapshot::new);

    @Override
    public Type<Snapshot> type() {
      return TYPE;
    }
  }
}
