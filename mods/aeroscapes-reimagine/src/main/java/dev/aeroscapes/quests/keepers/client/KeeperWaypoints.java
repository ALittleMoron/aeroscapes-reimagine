package dev.aeroscapes.quests.keepers.client;

import dev.aeroscapes.quests.keepers.LandingKeepers;
import dev.aeroscapes.quests.keepers.LandingKeepers.Destination;
import dev.aeroscapes.quests.keepers.LandingKeepers.Directions;
import dev.aeroscapes.quests.keepers.LandingKeepers.Trade;
import java.io.IOException;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.network.PacketDistributor;
import xaero.common.minimap.waypoints.Waypoint;
import xaero.hud.HudSession;
import xaero.hud.minimap.BuiltInHudModules;
import xaero.hud.minimap.waypoint.WaypointColor;
import xaero.hud.minimap.waypoint.WaypointPurpose;

public final class KeeperWaypoints extends Screen {
  private final Directions directions;
  private Component status = Component.empty();

  private KeeperWaypoints(Directions directions) {
    super(LandingKeepers.text("title"));
    this.directions = directions;
  }

  public static void open(Directions directions) {
    Minecraft.getInstance().setScreen(new KeeperWaypoints(directions));
  }

  @Override
  protected void init() {
    int y = height / 2 + 44;
    boolean hasWaypoint = directions.destination().isPresent();
    addRenderableWidget(
        Button.builder(
                LandingKeepers.text("trade"),
                button -> {
                  PacketDistributor.sendToServer(new Trade(directions.keeperId()));
                  onClose();
                })
            .bounds(width / 2 - (hasWaypoint ? 104 : 50), y, 100, 20)
            .build());
    directions
        .destination()
        .ifPresent(
            site ->
                addRenderableWidget(
                    Button.builder(
                            LandingKeepers.text("add_waypoint"),
                            button -> {
                              boolean saved = ModList.get().isLoaded("xaerominimap") && save(site);
                              status =
                                  LandingKeepers.text(saved ? "waypoint_saved" : "waypoint_failed");
                              if (saved) button.active = false;
                            })
                        .bounds(width / 2 + 4, y, 100, 20)
                        .build()));
  }

  @Override
  public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
    super.renderBackground(graphics, mouseX, mouseY, partialTick);
    int textWidth = Math.min(284, width - 32);
    int x = (width - textWidth) / 2;
    int y = height / 2 - 64;
    graphics.fill(x - 8, y - 8, x + textWidth + 8, height / 2 + 74, 0xe720291f);
    graphics.drawCenteredString(font, title, width / 2, y, 0xffeee6c9);
    graphics.drawWordWrap(font, directions.line(), x, y + 19, textWidth, 0xffeee6c9);
    var description =
        directions
            .destination()
            .map(
                site -> {
                  var feet = site.feet();
                  return LandingKeepers.text(
                      "directions",
                      site.name(),
                      LandingKeepers.text("direction." + site.direction()),
                      feet.getX(),
                      feet.getY(),
                      feet.getZ());
                })
            .orElseGet(() -> LandingKeepers.text("no_village"));
    graphics.drawWordWrap(font, description, x, y + 53, textWidth, 0xffeee6c9);
    graphics.drawCenteredString(font, status, width / 2, height / 2 + 30, 0xffeee6c9);
  }

  private static boolean save(Destination site) {
    var client = Minecraft.getInstance();
    var hud = HudSession.getCurrentSession();
    if (client.level == null || hud == null) return false;
    var minimap = hud.getSession(BuiltInHudModules.MINIMAP);
    if (minimap == null) return false;
    var world = minimap.getWorldManager().getCurrentWorld();
    if (world == null || !world.getDimId().equals(client.level.dimension())) return false;
    var set = world.getCurrentWaypointSet();
    if (set == null) return false;
    var feet = site.feet();
    String name = site.name().replace('\n', ' ').replace('\r', ' ').strip();
    if (name.isEmpty()) return false;
    var waypoint =
        new Waypoint(
            feet.getX(),
            feet.getY(),
            feet.getZ(),
            name,
            "V",
            WaypointColor.GOLD,
            WaypointPurpose.NORMAL);
    for (var existing : set.getWaypoints()) {
      if (!existing.isTemporary()
          && existing.getX() == feet.getX()
          && existing.getY() == feet.getY()
          && existing.getZ() == feet.getZ()
          && existing.getName().equals(name)) return true;
    }
    set.add(waypoint);
    try {
      minimap.getWorldManagerIO().saveWorld(world);
      return true;
    } catch (IOException exception) {
      set.remove(waypoint);
      return false;
    }
  }
}
