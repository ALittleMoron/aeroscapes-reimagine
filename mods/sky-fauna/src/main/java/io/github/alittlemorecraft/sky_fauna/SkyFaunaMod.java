package io.github.alittlemorecraft.sky_fauna;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;

@Mod(SkyFaunaMod.ID)
public final class SkyFaunaMod {
  public static final String ID = "sky_fauna";

  public SkyFaunaMod(IEventBus modBus) {
    AeroFauna.register(modBus);
  }
}
