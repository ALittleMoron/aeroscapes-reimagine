package dev.aeroscapes.mixin.brewing;

import cc.cassian.cauldrons.Platform;
import cc.cassian.cauldrons.blocks.entity.BrewingResult;
import cc.cassian.cauldrons.blocks.entity.CauldronBlockEntity;
import cc.cassian.cauldrons.core.CauldronContents;
import cc.cassian.cauldrons.core.CauldronModRecipes;
import cc.cassian.cauldrons.core.CauldronModTags;
import cc.cassian.cauldrons.recipe.BrewingRecipeInput;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.aeroscapes.brewing.BrewingAttribution;
import dev.aeroscapes.brewing.BrewingProgression;
import dev.aeroscapes.brewing.BrewingRecipes;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = CauldronBlockEntity.class, remap = false)
abstract class ToilBrewingPracticeMixin implements BrewingAttribution.ToilCauldron {
  @Unique private final BrewingAttribution aeroscapes$attribution = new BrewingAttribution();

  @Unique private boolean aeroscapes$hintShown;

  @Override
  public void aeroscapes$recordBrewActor(ServerPlayer player) {
    var cauldron = (CauldronBlockEntity) (Object) this;
    aeroscapes$attribution.claim(player, aeroscapes$batch(cauldron));
    aeroscapes$hintShown = false;
    cauldron.setChanged();
  }

  @Unique
  private static List<ItemStack> aeroscapes$batch(CauldronBlockEntity cauldron) {
    var batch = new ArrayList<>(cauldron.getItems());
    while (batch.size() < cauldron.getContainerSize()) batch.add(ItemStack.EMPTY);
    var potion = CauldronContents.createItemStack(Items.POTION, cauldron.getContents());
    batch.add(potion.copyWithCount(Math.max(1, cauldron.getFillLevel())));
    return batch;
  }

  @WrapMethod(method = "brew")
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private BrewingResult aeroscapes$personalBrew(
      BlockState state, boolean heated, Operation<BrewingResult> original) {
    var cauldron = (CauldronBlockEntity) (Object) this;
    if (!(cauldron.getLevel() instanceof ServerLevel level)) return original.call(state, heated);
    var actor = aeroscapes$attribution.actor(level, aeroscapes$batch(cauldron));
    var previous = cauldron.getContents();
    int mastery = aeroscapes$masteryForNextResult(cauldron, level, heated);
    if (!BrewingProgression.canBrew(actor, mastery)) {
      if (actor != null && !aeroscapes$hintShown) {
        actor.displayClientMessage(
            Component.translatable("aeroscapes_reimagine.brewing.mastery_required", mastery), true);
        aeroscapes$hintShown = true;
      }
      return new BrewingResult(state, false);
    }
    var result = original.call(state, heated);
    if (result.success()) {
      aeroscapes$attribution.clear();
      var current = cauldron.getContents();
      if (actor != null && !previous.equals(current) && current.toPotionContents().hasEffects())
        BrewingProgression.award(actor);
      cauldron.setChanged();
    }
    return result;
  }

  @Unique
  private static int aeroscapes$masteryForNextResult(
      CauldronBlockEntity cauldron, ServerLevel level, boolean heated) {
    var items = cauldron.getItems();
    var contents = cauldron.getContents();
    var input = new BrewingRecipeInput(items, contents, heated);
    var nativeRecipe = Platform.getFirstRecipe(CauldronModRecipes.BREWING, input, level);
    if (nativeRecipe.isPresent()) {
      return BrewingRecipes.mastery(
          nativeRecipe.get().value().getResultPotion().toPotionContents());
    }
    if (items.size() != 1
        || Platform.getFirstRecipe(CauldronModRecipes.ALCHEMY, input, level).isPresent()) return 0;
    var ingredient = items.getFirst();
    if (contents.isPotion()
        && (ingredient.is(CauldronModTags.CREATES_SPLASH_POTIONS)
            || ingredient.is(CauldronModTags.CREATES_LINGERING_POTIONS))) {
      return BrewingRecipes.mastery(contents.toPotionContents());
    }
    var potion = CauldronContents.createItemStack(Items.POTION, contents);
    var recipes = level.potionBrewing();
    return recipes.hasMix(potion, ingredient)
        ? BrewingRecipes.mastery(recipes.mix(ingredient, potion))
        : 0;
  }

  @Inject(method = "saveAdditional", at = @At("TAIL"))
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private void aeroscapes$saveClaim(
      CompoundTag tag, HolderLookup.Provider lookup, CallbackInfo callback) {
    aeroscapes$attribution.save(tag, lookup);
  }

  @Inject(method = "loadAdditional", at = @At("TAIL"))
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private void aeroscapes$loadClaim(
      CompoundTag tag, HolderLookup.Provider lookup, CallbackInfo callback) {
    aeroscapes$attribution.load(tag, lookup);
  }
}
