package dev.aeroscapes.mixin;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.ZombieVillager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(ZombieVillager.class)
abstract class McaVillagerCureMixin {
  @Unique
  private static final ResourceLocation AEROSCAPES_MALE =
      ResourceLocation.fromNamespaceAndPath("mca", "male_villager");

  @Unique
  private static final ResourceLocation AEROSCAPES_FEMALE =
      ResourceLocation.fromNamespaceAndPath("mca", "female_villager");

  @ModifyArg(
      method = "finishConversion",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/world/entity/monster/ZombieVillager;convertTo(Lnet/minecraft/world/entity/EntityType;Z)Lnet/minecraft/world/entity/Mob;"),
      index = 0)
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private EntityType<?> aeroscapes$cureDirectlyToResident(EntityType<?> target) {
    var zombie = (ZombieVillager) (Object) this;
    // Direct conversion preserves the gossip and offers written by vanilla after spawning.
    if (zombie.getType() != EntityType.ZOMBIE_VILLAGER || target != EntityType.VILLAGER)
      return target;
    var resident = zombie.getRandom().nextBoolean() ? AEROSCAPES_MALE : AEROSCAPES_FEMALE;
    return BuiltInRegistries.ENTITY_TYPE.getOptional(resident).orElse(target);
  }
}
