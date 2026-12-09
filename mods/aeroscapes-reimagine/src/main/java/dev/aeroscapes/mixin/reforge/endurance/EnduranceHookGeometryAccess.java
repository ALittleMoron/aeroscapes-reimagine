package dev.aeroscapes.mixin.reforge.endurance;

import io.github.alittlemorecraft.endurance.hook.Hooks;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(value = Hooks.class, remap = false)
public interface EnduranceHookGeometryAccess {
  @Invoker("eye")
  static Vec3 aeroscapes$worldEye(Player player) {
    throw new AssertionError();
  }
}
