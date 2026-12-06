package dev.aeroscapes.mixin.husbandry;

import java.util.UUID;
import net.minecraft.world.entity.animal.Animal;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(Animal.class)
public interface HusbandryLoveCauseAccess {
  @Accessor("loveCause")
  UUID aeroscapes$loveCause();
}
