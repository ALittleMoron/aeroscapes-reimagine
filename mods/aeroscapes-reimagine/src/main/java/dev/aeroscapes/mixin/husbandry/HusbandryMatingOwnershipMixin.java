package dev.aeroscapes.mixin.husbandry;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.player.Player;
import org.athisworkshop.animalhusbandry.registry.ModAttachments;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = Animal.class, priority = 1100)
abstract class HusbandryMatingOwnershipMixin {
  @Shadow private UUID loveCause;

  @Inject(method = "setInLove", at = @At("HEAD"))
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private void aeroscapes$clearPersonalSelectionOnNaturalMating(
      Player player, CallbackInfo callback) {
    // The vanilla setter keeps the old UUID when Animal Husbandry starts natural mating.
    if (player == null && aeroscapes$isHusbandryStock((Animal) (Object) this)) loveCause = null;
  }

  @Inject(method = "canMate", at = @At("RETURN"), cancellable = true)
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private void aeroscapes$respectPartnerOwnership(
      Animal other, CallbackInfoReturnable<Boolean> callback) {
    if (callback.getReturnValueZ() && !aeroscapes$canPair((Animal) (Object) this, other))
      callback.setReturnValue(false);
  }

  @WrapMethod(method = "spawnChildFromBreeding")
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private void aeroscapes$recheckPartnerOwnership(
      ServerLevel level, Animal other, Operation<Void> original) {
    // Animal Husbandry starts pregnancy in its own cancellable method-head injection.
    if (aeroscapes$canPair((Animal) (Object) this, other)) original.call(level, other);
  }

  @Unique
  private static boolean aeroscapes$canPair(Animal first, Animal second) {
    if (!aeroscapes$isHusbandryStock(first) || first.getType() != second.getType()) return true;
    var firstCause = ((HusbandryLoveCauseAccess) first).aeroscapes$loveCause();
    var secondCause = ((HusbandryLoveCauseAccess) second).aeroscapes$loveCause();
    return aeroscapes$allowed(first, firstCause)
        && aeroscapes$allowed(second, firstCause)
        && aeroscapes$allowed(first, secondCause)
        && aeroscapes$allowed(second, secondCause);
  }

  @Unique
  private static boolean aeroscapes$allowed(Animal animal, UUID breeder) {
    if (breeder == null) return true;
    var care = ModAttachments.getCareData(animal);
    return !care.isDomesticated
        || care.ownerUUID == null
        || care.ownerUUID.equals(breeder)
        || care.coOwners.contains(breeder);
  }

  @Unique
  private static boolean aeroscapes$isHusbandryStock(Animal animal) {
    var type = animal.getType();
    return type == EntityType.COW
        || type == EntityType.SHEEP
        || type == EntityType.PIG
        || type == EntityType.CHICKEN
        || type == EntityType.GOAT
        || type == EntityType.RABBIT;
  }
}
