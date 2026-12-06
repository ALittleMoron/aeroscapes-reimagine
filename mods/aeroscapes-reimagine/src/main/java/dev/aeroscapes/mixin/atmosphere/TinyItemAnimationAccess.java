package dev.aeroscapes.mixin.atmosphere;

import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Pseudo
@Mixin(targets = "xyz.trivaxy.tia.MixinInjects", remap = false)
interface TinyItemAnimationAccess {
  @Accessor("currentlyRenderingSlot")
  static void aeroscapes$setRenderingSlot(Slot slot) {
    throw new AssertionError();
  }

  @Invoker("postRenderSlot")
  static void aeroscapes$finishSlotAnimation(Slot slot) {
    throw new AssertionError();
  }
}
