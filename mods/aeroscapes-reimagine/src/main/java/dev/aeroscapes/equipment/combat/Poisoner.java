package dev.aeroscapes.equipment.combat;

import dev.aeroscapes.progression.PracticeActions;
import dev.aeroscapes.races.ClassProgression;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.brewing.IBrewingRecipe;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.brewing.RegisterBrewingRecipesEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.jetbrains.annotations.Nullable;

public final class Poisoner {
  public static final String NAMESPACE = "aeroscapes_reimagine";
  public static final String COATING = "poisoner_coating";
  public static final String DART = "poisoner_dart";
  public static final String LONG_SPLASH = "poisoner_long_splash";
  public static final int SPLASH_DURATION = 900;
  private static final int PREPARED_DURATION = 100;
  private static final int COATING_DURATION = 60;
  private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(NAMESPACE);
  private static final DeferredRegister<EntityType<?>> ENTITIES =
      DeferredRegister.create(Registries.ENTITY_TYPE, NAMESPACE);
  private static final DeferredRegister<Potion> POTIONS =
      DeferredRegister.create(Registries.POTION, NAMESPACE);
  public static final DeferredItem<PoisonDart> DART_ITEM =
      ITEMS.registerItem("poison_dart", PoisonDart::new);
  public static final DeferredHolder<EntityType<?>, EntityType<PoisonDartEntity>> DART_ENTITY =
      ENTITIES.register(
          "poison_dart",
          () ->
              EntityType.Builder.<PoisonDartEntity>of(PoisonDartEntity::new, MobCategory.MISC)
                  .sized(0.2F, 0.2F)
                  .noSave()
                  .clientTrackingRange(4)
                  .updateInterval(10)
                  .build(NAMESPACE + ":poison_dart"));
  public static final DeferredHolder<Potion, Potion> LONG_SPLASH_POTION =
      POTIONS.register(
          "long_splash_poison",
          () ->
              new Potion(
                  "long_splash_poison",
                  new MobEffectInstance(MobEffects.POISON, SPLASH_DURATION, 1)));

  private static final Map<ServerPlayer, Long> PREPARED = new WeakHashMap<>();

  private Poisoner() {}

  public static void register(IEventBus modBus) {
    ITEMS.register(modBus);
    ENTITIES.register(modBus);
    POTIONS.register(modBus);
    modBus.addListener(Poisoner::creative);
    NeoForge.EVENT_BUS.addListener(Poisoner::registerBrewing);
    NeoForge.EVENT_BUS.addListener(Poisoner::observePoison);
    NeoForge.EVENT_BUS.addListener(PoisonCoating::interact);
    NeoForge.EVENT_BUS.addListener(PoisonCoating::tooltip);
  }

  private static void creative(BuildCreativeModeTabContentsEvent event) {
    if (event.getTabKey().equals(CreativeModeTabs.COMBAT)) event.accept(DART_ITEM);
  }

  static void prime(ServerPlayer player, long expires) {
    PREPARED.put(player, expires);
  }

  static boolean primed(ServerPlayer player) {
    return PREPARED.getOrDefault(player, 0L) > MartialTechniques.now(player)
        && MartialTechniques.learned(player, MartialTechnique.POISONER_PREPARED_HIT);
  }

  static void clear(ServerPlayer player) {
    PREPARED.remove(player);
  }

  public static void meleeLanded(ServerPlayer actor, LivingEntity target, ItemStack weapon) {
    if (actor.isAutoSpinAttack()) return;
    if (primed(actor)) {
      clear(actor);
      apply(actor, target, PREPARED_DURATION, 1);
    } else if (PoisonCoating.coated(weapon)) {
      apply(actor, target, COATING_DURATION, 0);
    }
  }

  static boolean apply(ServerPlayer actor, LivingEntity target, int duration, int amplifier) {
    return canPoison(actor, target)
        && target.addEffect(new MobEffectInstance(MobEffects.POISON, duration, amplifier), actor);
  }

  private static boolean canPoison(ServerPlayer actor, LivingEntity target) {
    return target.isAlive()
        && !target.isSpectator()
        && target != actor
        && !actor.isAlliedTo(target)
        && (!(target instanceof OwnableEntity pet) || !actor.getUUID().equals(pet.getOwnerUUID()))
        && (!(target instanceof Player player) || actor.canHarmPlayer(player));
  }

  private static void observePoison(MobEffectEvent.Added event) {
    if (!(event.getEffectSource() instanceof ServerPlayer actor)
        || !canPoison(actor, event.getEntity())
        || !MartialTechniques.learned(actor, MartialTechnique.POISONER_PREPARED_HIT)
        || !event.getEffectInstance().is(MobEffects.POISON)
        || !improvesPoison(event.getOldEffectInstance(), event.getEffectInstance())) return;
    PracticeActions.poison(actor, event.getEntity());
  }

  public static boolean improvesPoison(
      @Nullable MobEffectInstance previous, MobEffectInstance added) {
    if (previous == null || added.getAmplifier() > previous.getAmplifier()) return true;
    return added.getAmplifier() == previous.getAmplifier()
        && !previous.isInfiniteDuration()
        && (added.isInfiniteDuration() || added.getDuration() > previous.getDuration());
  }

  public static boolean isLongSplash(PotionContents contents) {
    return contents.is(LONG_SPLASH_POTION);
  }

  public static boolean canBrewLongSplash(@Nullable ServerPlayer actor) {
    return actor != null
        && (actor.hasInfiniteMaterials() || ClassProgression.hasTalent(actor, LONG_SPLASH));
  }

  private static void registerBrewing(RegisterBrewingRecipesEvent event) {
    event
        .getBuilder()
        .addRecipe(
            new IBrewingRecipe() {
              @Override
              public boolean isInput(ItemStack input) {
                return input.is(Items.SPLASH_POTION)
                    && input
                        .getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY)
                        .is(Potions.STRONG_POISON);
              }

              @Override
              public boolean isIngredient(ItemStack ingredient) {
                return ingredient.is(Items.REDSTONE);
              }

              @Override
              public ItemStack getOutput(ItemStack input, ItemStack ingredient) {
                return isInput(input) && isIngredient(ingredient)
                    ? PotionContents.createItemStack(Items.SPLASH_POTION, LONG_SPLASH_POTION)
                    : ItemStack.EMPTY;
              }
            });
  }
}
