package dev.aeroscapes.regression;

import com.mojang.logging.LogUtils;
import dev.aeroscapes.brewing.BrewingProgression;
import dev.aeroscapes.brewing.BrewingRecipes;
import dev.aeroscapes.equipment.combat.PoisonCoating;
import dev.aeroscapes.equipment.combat.Poisoner;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import org.slf4j.Logger;

@EventBusSubscriber(modid = "aeroscapes_regression", value = Dist.DEDICATED_SERVER)
public final class PoisonerRegression {
  private static final Logger LOGGER = LogUtils.getLogger();

  private PoisonerRegression() {}

  @SubscribeEvent
  public static void verify(ServerStartedEvent event) {
    if (!Boolean.getBoolean("aeroscapes.regression.poisoner")) return;
    var level = event.getServer().overworld();
    var dagger =
        new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("wetland_whimsy:dagger")));
    dagger.setDamageValue(3);
    dagger.set(DataComponents.CUSTOM_NAME, Component.literal("Retained dagger"));
    CustomData.update(DataComponents.CUSTOM_DATA, dagger, tag -> tag.putInt("fixture_quality", 7));
    var original = dagger.copy();
    require(PoisonCoating.change(dagger, true) && PoisonCoating.coated(dagger), "Coating applied");
    require(!PoisonCoating.change(dagger, true), "A double coat is refused");
    var copied = dagger.copy();
    require(PoisonCoating.coated(copied), "A traded copy retains the coating");
    require(PoisonCoating.change(copied, false), "Rinsing a coat succeeds");
    require(
        ItemStack.matches(original, copied), "Rinsing preserves the dagger's original components");

    var dartRecipe =
        level
            .getRecipeManager()
            .byKey(ResourceLocation.parse("aeroscapes_reimagine:poison_dart"))
            .orElseThrow();
    require(dartRecipe.value() instanceof CraftingRecipe, "Poison dart recipe loaded");
    var recipe = (CraftingRecipe) dartRecipe.value();
    var inputs =
        CraftingInput.of(
            2,
            2,
            List.of(
                new ItemStack(Items.STICK),
                new ItemStack(Items.FEATHER),
                new ItemStack(Items.SPIDER_EYE),
                ItemStack.EMPTY));
    require(recipe.matches(inputs, level), "Normal dart crafting accepts the three inputs");
    var darts = recipe.assemble(inputs, level.registryAccess());
    require(
        darts.is(Poisoner.DART_ITEM.get()) && darts.getCount() == 4,
        "Normal crafting produces four darts");

    var strong = PotionContents.createItemStack(Items.SPLASH_POTION, Potions.STRONG_POISON);
    var output = level.potionBrewing().mix(new ItemStack(Items.REDSTONE), strong);
    var potion = output.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY);
    require(
        output.is(Items.SPLASH_POTION) && Poisoner.isLongSplash(potion),
        "Redstone extends strong splash poison");
    var nativeEffect = Potions.STRONG_POISON.value().getEffects().getFirst();
    var extendedEffect = potion.potion().orElseThrow().value().getEffects().getFirst();
    require(
        extendedEffect.is(MobEffects.POISON)
            && extendedEffect.getAmplifier() == nativeEffect.getAmplifier()
            && extendedEffect.getDuration() > nativeEffect.getDuration(),
        "The extended brew retains Poison II and lasts longer");
    require(
        BrewingRecipes.mastery(output) > 0 && !BrewingProgression.canBrew(null, output),
        "An actorless stand cannot brew the extended poison");
    require(
        !Poisoner.improvesPoison(extendedEffect, nativeEffect),
        "A worse effect cannot earn practice");
    require(
        Poisoner.improvesPoison(nativeEffect, extendedEffect),
        "An effective extension can earn practice");
    require(
        !Poisoner.improvesPoison(extendedEffect, new MobEffectInstance(extendedEffect)),
        "An identical instance cannot earn practice");
    LOGGER.info("Poisoner crafting, coating and brewing regression passed");
  }

  private static void require(boolean condition, String message) {
    if (!condition) throw new IllegalStateException(message);
  }
}
