package dev.aeroscapes.clientregression;

import dev.aeroscapes.quests.keepers.LandingKeepers.Directions;
import dev.aeroscapes.quests.keepers.client.KeeperWaypoints;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import net.minecraft.client.CameraType;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.inventory.MerchantScreen;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import xaero.hud.HudSession;
import xaero.hud.minimap.BuiltInHudModules;
import xaero.hud.minimap.waypoint.set.WaypointSet;

final class KeeperClientScenario {
  private static final String TITLE = "aeroscapes_reimagine.keeper.title";
  private static final String TRADE = "aeroscapes_reimagine.keeper.trade";
  private static final String ADD_WAYPOINT = "aeroscapes_reimagine.keeper.add_waypoint";
  private static final String REMOTE_STOP = "keeper-no-destination";
  private static final String VILLAGE_STOP = "keeper-destination";
  private static final UUID ASTA = UUID.fromString("5fc6158f-1014-4968-b5a6-2a4c4b86a8b1");
  private static final Field DIRECTIONS = screenField("directions");
  private static final Field STATUS = screenField("status");

  private final ClientTest test;
  private BlockPos keeperFeet;
  private Vec3 standing;
  private Villager keeper;
  private WaypointKey destination;
  private List<WaypointKey> before;
  private boolean stageLightcoast;

  private KeeperClientScenario(ClientTest test) {
    this.test = test;
  }

  static void addNoDestination(ClientTest test) {
    new KeeperClientScenario(test).noDestination();
  }

  static void addDestination(ClientTest test) {
    new KeeperClientScenario(test).saveAndRejoin();
  }

  static void addPersistence(ClientTest test) {
    new KeeperClientScenario(test).persisted();
  }

  static void addObserver(ClientTest test) {
    new KeeperClientScenario(test).observer();
  }

  private void noDestination() {
    load(REMOTE_STOP, false);
    openKeeper();
    test.check("isolated keeper shows ordinary trade", () -> test.hasButton(TRADE));
    test.check(
        "isolated keeper has no destination and offers no waypoint action",
        () -> directions().destination().isEmpty() && !test.hasButton(ADD_WAYPOINT));
    test.check(
        "asking for directions leaves Xaero waypoints unchanged", () -> before.equals(waypoints()));
    test.step("open the keeper's trade button", () -> test.click(TRADE));
    test.await("native keeper trade menu contains paper and a lead", 30, this::cartographyTrade);
  }

  private void saveAndRejoin() {
    load(VILLAGE_STOP, true);
    test.check("fresh profile contains no destination waypoint", () -> matchingDestination() == 0);
    openKeeper();
    test.check(
        "village keeper offers explicit waypoint action for the stated village and coordinates",
        () -> correctDirections() && test.hasButton(ADD_WAYPOINT));
    test.check("opening the dialog does not save a waypoint", () -> before.equals(waypoints()));
    test.step("choose Add Waypoint", () -> test.click(ADD_WAYPOINT));
    test.await(
        "explicit action creates one normal named Xaero waypoint",
        () -> matchingDestination() == 1);
    test.check(
        "successful save confirms the action and disables its button",
        () ->
            translated(
                    (Component) screenValue(STATUS), "aeroscapes_reimagine.keeper.waypoint_saved")
                && waypointButtonDisabled());
    test.check(
        "the only new waypoint is the stated named destination",
        () -> {
          var markers = waypoints();
          return markers.size() == before.size() + 1 && markers.containsAll(before);
        });
    load(VILLAGE_STOP, true);
    test.check(
        "saved destination remains after leaving and rejoining the same world",
        () -> matchingDestination() == 1);
    openKeeper();
    test.step("choose Add Waypoint after rejoining", () -> test.click(ADD_WAYPOINT));
    test.check(
        "requesting the same destination again leaves exactly one marker",
        () -> matchingDestination() == 1);
  }

  private void observer() {
    load(VILLAGE_STOP, true);
    test.check(
        "independent client profile does not receive the first client's marker",
        () -> matchingDestination() == 0);
    openKeeper();
    test.check(
        "same world still reaches the destination for the second client",
        () -> correctDirections() && test.hasButton(ADD_WAYPOINT));
    test.check(
        "the observer still has no marker without choosing Add Waypoint",
        () -> matchingDestination() == 0);
  }

  private void persisted() {
    load(VILLAGE_STOP, true);
    test.check(
        "the named waypoint loads in a new process with the same client data",
        () -> matchingDestination() == 1);
  }

  private void load(String fixture, boolean positive) {
    test.fixture(fixture);
    test.step(
        "read the keeper fixture positions",
        () -> {
          var prefix = fixture + ".keeper.";
          keeperFeet = position(prefix + "feet");
          standing = Vec3.atBottomCenterOf(position(prefix + "stand"));
          keeper = null;
          stageLightcoast = "lightcoast".equals(test.optionalFixtureValue(prefix + "setup"));
          if (positive) {
            destination =
                new WaypointKey(
                    test.fixtureValue(prefix + "destination.name"),
                    position(prefix + "destination.feet"));
          }
          if (stageLightcoast) test.command("tp @s 8251.5 179 2415.5");
        });
    test.await(
        "the real Lightcoast resident loads if using the prepared route",
        60,
        () -> !stageLightcoast || lightcoastResidentLoaded());
    test.step(
        "prepare the optional controlled native route and stand by the keeper",
        () -> {
          if (stageLightcoast) prepareLightcoast();
          test.command("tp @s " + standing.x + " " + standing.y + " " + standing.z);
        });
    test.await("Xaero current world and waypoint set loaded", 60, () -> waypointSet() != null);
    test.step("remember current Xaero waypoints", () -> before = waypoints());
  }

  private boolean lightcoastResidentLoaded() {
    if (test.game.level == null || test.game.player == null) return false;
    return !test.game
        .level
        .getEntitiesOfClass(
            Villager.class,
            test.game.player.getBoundingBox().inflate(56),
            entity -> entity.getUUID().equals(ASTA))
        .isEmpty();
  }

  private void prepareLightcoast() {
    test.command("fill 8259 181 2402 8261 181 2404 minecraft:oak_planks");
    test.command("data merge entity " + ASTA + " {NoAI:1b}");
    test.command("tp " + ASTA + " 8259.5 182 2403.5");
    test.command(
        "execute unless entity @e[tag=aeroscapes_keeper_client_fixture,distance=..32] run summon "
            + "mca:female_villager 8261.5 182 2404.5 {NoAI:1b,PersistenceRequired:1b,"
            + "Tags:[\"aeroscapes_keeper_client_fixture\"],"
            + "NeoForgeData:{aeroscapes_keeper_scene:\"cartography_shelter\"}}");
  }

  private void openKeeper() {
    test.await(
        "player standing on the keeper fixture's approach",
        60,
        () -> test.game.player != null && test.game.player.position().distanceTo(standing) < 1.0);
    test.await(
        "native MCA keeper is present near its station",
        60,
        () -> {
          if (test.game.level == null) return false;
          var keepers =
              test.game.level.getEntitiesOfClass(
                  Villager.class,
                  new AABB(keeperFeet).inflate(1.0),
                  villager ->
                      villager.getCustomName() != null
                          && villager.getCustomName().getContents()
                              instanceof TranslatableContents contents
                          && contents.getKey().equals(TITLE));
          if (keepers.size() != 1) return false;
          keeper = keepers.getFirst();
          return true;
        });
    test.step(
        "face the keeper and hold the crouch key",
        () -> {
          test.game.options.setCameraType(CameraType.FIRST_PERSON);
          test.game.options.keyShift.setDown(true);
        });
    test.await(
        "player is crouching with the keeper under the crosshair",
        20,
        () -> {
          test.game.player.lookAt(
              EntityAnchorArgument.Anchor.EYES,
              new Vec3(keeper.getX(), keeper.getY() + keeper.getBbHeight() * 0.72, keeper.getZ()));
          return test.game.player.isShiftKeyDown()
              && test.game.hitResult instanceof EntityHitResult hit
              && hit.getEntity() == keeper;
        });
    test.step("interact with the keeper while crouching", test::use);
    test.await(
        "native keeper interaction opens its client dialog",
        30,
        () -> test.game.screen instanceof KeeperWaypoints);
    test.step("release the crouch key", () -> test.game.options.keyShift.setDown(false));
    test.check(
        "cartography keeper shows its native role dialogue",
        () ->
            translated(
                directions().line(), "aeroscapes_reimagine.keeper.role.cartography_shelter"));
  }

  private boolean cartographyTrade() {
    if (!(test.game.screen instanceof MerchantScreen merchant)) return false;
    var stock = merchant.getMenu().getOffers();
    if (stock.size() != 2) return false;
    var paper = stock.getFirst();
    var lead = stock.getLast();
    return paper.getBaseCostA().is(Items.EMERALD)
        && paper.getBaseCostA().getCount() == 1
        && paper.getResult().is(Items.PAPER)
        && paper.getResult().getCount() == 4
        && lead.getBaseCostA().is(Items.EMERALD)
        && lead.getBaseCostA().getCount() == 1
        && lead.getResult().is(Items.LEAD)
        && lead.getResult().getCount() == 1;
  }

  private long matchingDestination() {
    return waypoints().stream().filter(destination::equals).count();
  }

  private boolean correctDirections() {
    var source = keeper.blockPosition();
    return directions()
        .destination()
        .filter(
            site ->
                destination.name().equals(site.name())
                    && destination.position().equals(site.feet())
                    && Direction.getNearest(
                            site.feet().getX() - source.getX(),
                            0,
                            site.feet().getZ() - source.getZ())
                        .getName()
                        .equals(site.direction()))
        .isPresent();
  }

  private Directions directions() {
    return (Directions) screenValue(DIRECTIONS);
  }

  private Object screenValue(Field field) {
    try {
      return field.get(test.game.screen);
    } catch (IllegalAccessException failure) {
      throw new IllegalStateException("Cannot inspect the live keeper dialog", failure);
    }
  }

  private static Field screenField(String name) {
    try {
      var field = KeeperWaypoints.class.getDeclaredField(name);
      if (!field.trySetAccessible())
        throw new IllegalStateException("Cannot inspect keeper field " + name);
      return field;
    } catch (NoSuchFieldException failure) {
      throw new IllegalStateException(
          "The keeper dialog no longer exposes expected test data", failure);
    }
  }

  private static boolean translated(Component component, String key) {
    return component.getContents() instanceof TranslatableContents contents
        && contents.getKey().equals(key);
  }

  private boolean waypointButtonDisabled() {
    return test.game.screen instanceof KeeperWaypoints screen
        && screen.children().stream()
            .filter(AbstractWidget.class::isInstance)
            .map(AbstractWidget.class::cast)
            .anyMatch(widget -> !widget.active && translated(widget.getMessage(), ADD_WAYPOINT));
  }

  private List<WaypointKey> waypoints() {
    var markers = new ArrayList<WaypointKey>();
    for (var marker : Objects.requireNonNull(waypointSet(), "Xaero waypoint set").getWaypoints()) {
      if (!marker.isTemporary())
        markers.add(
            new WaypointKey(
                marker.getName(), new BlockPos(marker.getX(), marker.getY(), marker.getZ())));
    }
    return List.copyOf(markers);
  }

  private WaypointSet waypointSet() {
    var hud = HudSession.getCurrentSession();
    if (test.game.level == null || hud == null) return null;
    var minimap = hud.getSession(BuiltInHudModules.MINIMAP);
    if (minimap == null) return null;
    var world = minimap.getWorldManager().getCurrentWorld();
    return world == null || !world.getDimId().equals(test.game.level.dimension())
        ? null
        : world.getCurrentWaypointSet();
  }

  private BlockPos position(String key) {
    var coordinates = test.fixtureValue(key).trim().split("\\s+");
    if (coordinates.length != 3) throw new IllegalArgumentException(key + " must contain x y z");
    return new BlockPos(
        Integer.parseInt(coordinates[0]),
        Integer.parseInt(coordinates[1]),
        Integer.parseInt(coordinates[2]));
  }

  private record WaypointKey(String name, BlockPos position) {}
}
