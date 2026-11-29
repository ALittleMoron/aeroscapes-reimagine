package dev.aeroscapes.lighting;

import net.minecraft.world.level.block.Block;

/** Avoids resolving the client-only model signatures while ScalableLux builds its block cache. */
public final class BclibModelLighting {
  private static final String MODEL_PROVIDER =
      "org.betterx.bclib.interfaces.RuntimeBlockModelProvider";
  private static final ClassValue<Boolean> MODEL_BLOCKS =
      new ClassValue<>() {
        @Override
        protected Boolean computeValue(Class<?> type) {
          return implementsModelProvider(type);
        }
      };

  private BclibModelLighting() {}

  public static boolean requiresDynamicLight(Block block) {
    return MODEL_BLOCKS.get(block.getClass());
  }

  private static boolean implementsModelProvider(Class<?> type) {
    if (MODEL_PROVIDER.equals(type.getName())) return true;
    for (Class<?> contract : type.getInterfaces()) {
      if (implementsModelProvider(contract)) return true;
    }
    Class<?> parent = type.getSuperclass();
    return parent != null && implementsModelProvider(parent);
  }
}
