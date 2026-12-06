package dev.aeroscapes.equipment.workshop;

import java.util.Locale;
import java.util.function.Supplier;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.betterx.bclib.util.BCLDataComponents;

public final class EndForge {
  private static final String MOD_ID = "aeroscapes_reimagine";
  private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MOD_ID);
  private static final DeferredRegister<MenuType<?>> MENUS =
      DeferredRegister.create(Registries.MENU, MOD_ID);
  public static final Supplier<MenuType<EndForgeMenu>> MENU =
      MENUS.register(
          "end_forge", () -> new MenuType<>(EndForgeMenu::new, FeatureFlags.DEFAULT_FLAGS));

  private EndForge() {}

  public static void register(IEventBus modBus) {
    for (Tooling tooling : Tooling.values()) {
      var properties = new Item.Properties().durability(tooling.wear());
      if (tooling == Tooling.AETERNIUM) properties.fireResistant();
      ITEMS.registerSimpleItem(tooling.itemId().getPath(), properties);
    }
    ITEMS.register(modBus);
    MENUS.register(modBus);
    modBus.addListener(EndForge::registerPackets);
    NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, EndForge::onBlockUse);
  }

  private static void registerPackets(RegisterPayloadHandlersEvent event) {
    event
        .registrar("1")
        .playToServer(
            Open.TYPE,
            Open.CODEC,
            (message, context) -> {
              if (context.player() instanceof ServerPlayer player)
                openFromWorkshop(player, message.container());
            });
  }

  static boolean openFromWorkshop(ServerPlayer player, int container) {
    var menu = player.containerMenu;
    if (menu.containerId != container) return false;
    var anchor = UnifiedAnvil.forgingAnchor(menu);
    if (anchor == null || !UnifiedAnvil.canUse(player, anchor) || !menu.stillValid(player))
      return false;
    var pos = anchor.getBlockPos();
    return player
        .openMenu(
            new SimpleMenuProvider(
                (id, inventory, actor) ->
                    new EndForgeMenu(
                        id, inventory, ContainerLevelAccess.create(player.level(), pos)),
                Component.translatable("container.aeroscapes_reimagine.end_forge")))
        .isPresent();
  }

  public record Open(int container) implements CustomPacketPayload {
    public static final Type<Open> TYPE = new Type<>(id("open_end_forge"));
    static final StreamCodec<RegistryFriendlyByteBuf, Open> CODEC =
        StreamCodec.of(
            (buffer, value) -> buffer.writeVarInt(value.container()),
            buffer -> new Open(buffer.readVarInt()));

    @Override
    public Type<Open> type() {
      return TYPE;
    }
  }

  static int toolingLevel(ItemStack stack) {
    ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
    for (Tooling tooling : Tooling.values()) {
      if (tooling.itemId().equals(id)) return tooling.level();
    }
    return 0;
  }

  public static ItemStack toolingForLevel(int level) {
    for (Tooling tooling : Tooling.values()) {
      if (tooling.level() >= level) return tooling.stack();
    }
    return ItemStack.EMPTY;
  }

  private static void onBlockUse(PlayerInteractEvent.RightClickBlock event) {
    var level = event.getLevel();
    var pos = event.getPos();
    var state = level.getBlockState(pos);
    Tooling placed = Tooling.fromLegacy(BuiltInRegistries.BLOCK.getKey(state.getBlock()));
    ItemStack held = event.getItemStack();
    Tooling carried = Tooling.fromLegacy(BuiltInRegistries.ITEM.getKey(held.getItem()));
    if (placed == null && carried == null) return;

    event.setCancellationResult(InteractionResult.sidedSuccess(level.isClientSide()));
    event.setCanceled(true);
    if (!(event.getEntity() instanceof ServerPlayer player)
        || player.isSpectator()
        || !player.mayBuild()
        || !level.mayInteract(player, pos)) return;
    if (placed != null) {
      ItemStack fitting = placed.stack();
      fitting.setDamageValue(placed.wearFromState(state));
      if (level.removeBlock(pos, false)) player.getInventory().placeItemBackInInventory(fitting);
    } else if (carried != null) {
      ItemStack fitting = carried.stack();
      var saved = held.getOrDefault(BCLDataComponents.ANVIL_ENTITY_DATA, CustomData.EMPTY);
      int oldWear = Math.max(0, saved.copyTag().getInt("destruction"));
      int ticksPerStage = carried.damagePerStage();
      fitting.setDamageValue(
          Math.min(
              fitting.getMaxDamage() - 1,
              oldWear / ticksPerStage * (ticksPerStage + 1) + oldWear % ticksPerStage));
      var name = held.get(DataComponents.CUSTOM_NAME);
      if (name != null) fitting.set(DataComponents.CUSTOM_NAME, name);
      held.shrink(1);
      player.getInventory().placeItemBackInInventory(fitting);
    }
  }

  private static ResourceLocation id(String path) {
    return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
  }

  private enum Tooling {
    THALLASIUM(2, 5),
    TERMINITE(3, 5),
    AETERNIUM(5, 12);

    private final int level;
    private final int damagePerStage;

    Tooling(int level, int damagePerStage) {
      this.level = level;
      this.damagePerStage = damagePerStage;
    }

    int level() {
      return level;
    }

    int damagePerStage() {
      return damagePerStage;
    }

    int wear() {
      return (damagePerStage + 1) * 3;
    }

    String material() {
      return name().toLowerCase(Locale.ROOT);
    }

    ResourceLocation itemId() {
      return id(material() + "_tooling");
    }

    ItemStack stack() {
      return new ItemStack(BuiltInRegistries.ITEM.get(itemId()));
    }

    int wearFromState(BlockState state) {
      int stage =
          state.getValues().entrySet().stream()
              .filter(entry -> entry.getKey().getName().equals("destruction"))
              .mapToInt(entry -> (Integer) entry.getValue())
              .findFirst()
              .orElse(0);
      int damage =
          state.getValues().entrySet().stream()
              .filter(entry -> entry.getKey().getName().equals("durability"))
              .mapToInt(entry -> (Integer) entry.getValue())
              .findFirst()
              .orElse(0);
      return Math.min(wear() - 1, stage * (damagePerStage + 1) + damage);
    }

    static Tooling fromLegacy(ResourceLocation id) {
      if (!id.getNamespace().equals("betterend")) return null;
      for (Tooling tooling : values()) {
        if (id.getPath().equals(tooling.material() + "_anvil")) return tooling;
      }
      return null;
    }
  }
}
