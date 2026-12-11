package dev.aeroscapes.regression;

import com.mojang.logging.LogUtils;
import dev.aeroscapes.races.CharacterClass;
import dev.aeroscapes.races.Profession;
import dev.aeroscapes.races.Race;
import dev.aeroscapes.races.RaceIdentity;
import io.github.alittlemorecraft.smoke_screens.SmokeArrows;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Skeleton;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Observes native combat against two connected real clients in a disposable world. */
final class SmokeNetworkRegression {
  private static final int BASE_CLOUD_TICKS = 160;
  private final MinecraftServer server;
  private final ServerLevel level;
  private final Path exchange;
  private ServerPlayer archer;
  private ServerPlayer retreat;
  private Skeleton skeleton;
  private Zombie zombie;
  private AbstractArrow hostile;
  private Vec3 stand;
  private Vec3 coveredPosition;
  private long impact;
  private int phase;
  private int elapsed;
  private boolean finished;

  private SmokeNetworkRegression(MinecraftServer server, Path exchange) {
    this.server = server;
    level = server.overworld();
    this.exchange = exchange;
  }

  static void start(MinecraftServer server, Path exchange) {
    require(
        server.isDedicatedServer() && !server.usesAuthentication(),
        "Use an offline disposable server");
    require(server.getLocalIp().equals("127.0.0.1"), "Bind the smoke fixture to loopback");
    require(
        exchange.isAbsolute() && Files.isDirectory(exchange), "Missing smoke exchange directory");
    require(
        !Files.exists(exchange.resolve("archer")) && !Files.exists(exchange.resolve("retreat")),
        "Use an empty smoke exchange directory");
    var fixture = new SmokeNetworkRegression(server, exchange);
    NeoForge.EVENT_BUS.addListener(EventPriority.LOW, fixture::bootstrap);
    NeoForge.EVENT_BUS.addListener(fixture::tick);
  }

  private void tick(ServerTickEvent.Post event) {
    if (finished || event.getServer() != server) return;
    try {
      if (++elapsed > (phase < 2 ? 9600 : 600))
        throw new IllegalStateException("Timed out waiting for smoke phase " + phase);
      if (phase > 0)
        require(
            server.getPlayerList().getPlayer(archer.getUUID()) == archer
                && server.getPlayerList().getPlayer(retreat.getUUID()) == retreat
                && archer.level() == level
                && retreat.level() == level,
            "Both native fixture connections must remain in the active world");
      switch (phase) {
        case 0 -> findPlayers();
        case 1 -> startPursuit();
        case 2 -> observePursuit();
        case 3 -> observeImpact();
        case 4 -> observeInFlightArrow();
        case 5 -> observeClearRoute();
        case 6 -> observeExpiry();
        default -> throw new IllegalStateException("Unexpected smoke phase " + phase);
      }
    } catch (RuntimeException failure) {
      finished = true;
      report("failure", failure.toString());
      throw failure;
    }
  }

  private void findPlayers() {
    archer = server.getPlayerList().getPlayerByName("AeroscapesProbe");
    retreat = server.getPlayerList().getPlayerByName("AeroRetreat");
    if (archer == null || retreat == null) return;
    require(server.getPlayerList().getPlayerCount() == 2, "Use only the two fixture peers");
    var center = level.getSharedSpawnPos().offset(32, 0, 32);
    var origin = center.atY(Math.min(level.getMaxBuildHeight() - 10, center.getY() + 32));
    stand = Vec3.atBottomCenterOf(origin);
    coveredPosition = stand.add(1.5, 0, 0);
    level.setDayTime(18000);
    server.setDifficulty(Difficulty.NORMAL, true);
    for (var pos : BlockPos.betweenClosed(origin.offset(-2, -1, -2), origin.offset(12, 2, 17))) {
      var state = pos.getY() == origin.getY() - 1 ? Blocks.STONE : Blocks.AIR;
      level.setBlockAndUpdate(pos, state.defaultBlockState());
    }
    level.setBlockAndUpdate(
        BlockPos.containing(stand.add(0, 1.6, 6)), Blocks.STONE.defaultBlockState());
    prepare(archer, stand);
    prepare(retreat, coveredPosition);
    MartialClassRegression.learnSmokeArrow(archer);
    archer.setItemInHand(InteractionHand.MAIN_HAND, Items.BOW.getDefaultInstance());
    archer.setItemInHand(InteractionHand.OFF_HAND, MartialClassRegression.craftSmokeArrow(level));
    advance();
  }

  private void bootstrap(PlayerEvent.PlayerLoggedInEvent event) {
    if (!(event.getEntity() instanceof ServerPlayer player) || player.getServer() != server) return;
    String name = player.getGameProfile().getName();
    if (!name.equals("AeroscapesProbe") && !name.equals("AeroRetreat")) return;
    if (!RaceIdentity.awaitingChoice(player)) return;
    var role = CharacterClass.RANGER;
    // RaceNetwork sends its normal identity snapshot later in the same login event.
    require(
        RaceIdentity.choose(
            player,
            Race.HUMAN,
            0,
            role,
            role.starters().getFirst(),
            Profession.BLACKSMITH,
            "material_repair"),
        "Bootstrap the disposable player");
  }

  private void prepare(ServerPlayer player, Vec3 position) {
    require(!RaceIdentity.awaitingChoice(player), "The disposable player must enter ordinary play");
    player.setGameMode(GameType.SURVIVAL);
    player.teleportTo(level, position.x, position.y, position.z, 0, 0);
  }

  private void startPursuit() {
    if (!Files.isRegularFile(exchange.resolve("archer"))
        || !Files.isRegularFile(exchange.resolve("retreat"))) return;
    skeleton = new Skeleton(EntityType.SKELETON, level);
    zombie = new Zombie(EntityType.ZOMBIE, level);
    skeleton.setPos(stand.add(1.25, 0, 13));
    zombie.setPos(stand.add(2, 0, 12));
    skeleton.setItemInHand(InteractionHand.MAIN_HAND, Items.BOW.getDefaultInstance());
    skeleton.setTarget(retreat);
    zombie.setTarget(retreat);
    require(
        level.addFreshEntity(skeleton) && level.addFreshEntity(zombie), "Spawn the native mobs");
    advance();
  }

  private void observePursuit() {
    var path = zombie.getNavigation().getPath();
    if (!skeleton.isUsingItem() || path == null || path.isDone()) return;
    require(
        skeleton.getSensing().hasLineOfSight(retreat)
            && zombie.getSensing().hasLineOfSight(retreat),
        "Both active mobs see the retreating player before smoke");
    report(
        "pursuit", "Native ranged draw and melee path while both mobs see the retreating player");
    advance();
  }

  private void observeImpact() {
    if (!archer.getOffhandItem().isEmpty()) return;
    if (hostile == null) {
      require(
          !SmokeArrows.obscures(skeleton, retreat), "Prime the hostile shot before smoke forms");
      // Seed the existing-projectile control with an ordinary shot before the smoke reaches its
      // catcher.
      skeleton.performRangedAttack(retreat, 1);
      hostile =
          level
              .getEntitiesOfClass(
                  AbstractArrow.class,
                  skeleton.getBoundingBox().inflate(9),
                  arrow ->
                      arrow.getOwner() == skeleton
                          && !arrow.isRemoved()
                          && arrow.getZ() > stand.z + 6)
              .stream()
              .max(java.util.Comparator.comparingInt(AbstractArrow::getId))
              .orElseThrow();
    }
    if (!SmokeArrows.obscures(skeleton, retreat) || !SmokeArrows.obscures(zombie, retreat)) return;
    require(
        skeleton.hasLineOfSight(retreat) && zombie.hasLineOfSight(retreat),
        "No solid block can account for interrupting both mobs' sight");
    require(
        !skeleton.getSensing().hasLineOfSight(retreat)
            && !zombie.getSensing().hasLineOfSight(retreat),
        "Native sensing changes for both pursuing mobs");
    require(
        hostile.tickCount > 0 && hostile.getZ() > stand.z + 6,
        "The hostile arrow must already be in flight approaching the smoke plane");
    impact = level.getGameTime();
    report("impact", "One arrow spent; smoke interrupts both native sensing paths");
    advance();
  }

  private void observeInFlightArrow() {
    if (hostile.getZ() >= stand.z + 6 || hostile.isRemoved() || skeleton.isUsingItem()) return;
    report(
        "retreat-now",
        "The skeleton lowered its bow and an in-flight arrow crossed the smoke plane");
    advance();
  }

  private void observeClearRoute() {
    if (retreat.getX() < stand.x + 5) return;
    require(
        level.getGameTime() - impact < BASE_CLOUD_TICKS,
        "The alternate route was tested before smoke expired");
    require(
        skeleton.getSensing().hasLineOfSight(retreat)
            && zombie.getSensing().hasLineOfSight(retreat),
        "A clear route remains visible while the screen is active");
    report("clear-route", "Both mobs retained sight on the route around an active smoke cloud");
    advance();
  }

  private void observeExpiry() {
    if (level.getGameTime() - impact < BASE_CLOUD_TICKS + 2) return;
    require(
        !SmokeArrows.obscures(skeleton, retreat) && !SmokeArrows.obscures(zombie, retreat),
        "The cloud expired naturally under native level ticks");
    report(
        "passed", "Smoke pursuit network regression passed on two real connected server players");
    finished = true;
  }

  private void advance() {
    phase++;
    elapsed = 0;
  }

  private void report(String name, String evidence) {
    try {
      Files.writeString(
          exchange.resolve(name), "serverTick=" + level.getGameTime() + " " + evidence + "\n");
    } catch (IOException failure) {
      throw new UncheckedIOException(failure);
    }
    LogUtils.getLogger().info("{}", evidence);
  }

  private static void require(boolean condition, String message) {
    if (!condition) throw new IllegalStateException(message);
  }
}
