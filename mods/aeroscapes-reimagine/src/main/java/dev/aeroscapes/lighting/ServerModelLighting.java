package dev.aeroscapes.lighting;

import net.minecraft.world.level.block.Block;

/** Avoids resolving the client-only model signatures while ScalableLux builds its block cache. */
public final class ServerModelLighting {
  private static final ClassValue<Boolean> MODEL_BLOCKS =
      new ClassValue<>() {
        @Override
        protected Boolean computeValue(Class<?> type) {
          return requiresConservativeLighting(type);
        }
      };

  private ServerModelLighting() {}

  public static boolean requiresDynamicLight(Block block) {
    return MODEL_BLOCKS.get(block.getClass());
  }

  private static boolean requiresConservativeLighting(Class<?> type) {
    switch (type.getName()) {
      case "org.betterx.bclib.interfaces.RuntimeBlockModelProvider",
          "com.minecolonies.api.blocks.AbstractBlockHut",
          "com.ldtteam.structurize.blocks.interfaces.IRequirementsBlueprintAnchorBlock" -> {
        return true;
      }
      default -> {}
    }
    for (Class<?> contract : type.getInterfaces()) {
      if (requiresConservativeLighting(contract)) return true;
    }
    Class<?> parent = type.getSuperclass();
    return parent != null && requiresConservativeLighting(parent);
  }
}
