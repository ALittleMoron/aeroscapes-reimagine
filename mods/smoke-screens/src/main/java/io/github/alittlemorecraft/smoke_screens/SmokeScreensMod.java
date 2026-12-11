package io.github.alittlemorecraft.smoke_screens;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;

@Mod(SmokeScreensMod.ID)
public final class SmokeScreensMod {
  public static final String ID = "smoke_screens";

  public SmokeScreensMod(IEventBus modBus) {
    SmokeItems.register(modBus);
    SmokeArrows.registerContent(modBus);
    SmokeBowAmmo.register(modBus);
  }
}
