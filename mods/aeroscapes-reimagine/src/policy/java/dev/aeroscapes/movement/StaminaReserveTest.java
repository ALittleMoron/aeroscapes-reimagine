package dev.aeroscapes.movement;

public final class StaminaReserveTest {
  private StaminaReserveTest() {}

  public static void main(String[] args) {
    var pool = new StaminaReserve.Pool(10, 20, false);
    pool.tick(-5, 10, 1000);
    require(pool.regular == 5 && pool.extra == 20, "sprint spends regular reserve first");
    pool.tick(-6, 10, 1000);
    require(pool.regular == 0 && pool.extra == 19, "regular and bonus reserve stay separate");
    pool.tick(-20, 10, 1000);
    require(pool.depleted && pool.extra == 0, "empty pool latches exhaustion");
    for (int tick = 0; tick < 20; tick++) pool.tick(0, 0, 1000);
    require(pool.regular == 0 && pool.depleted, "freefall cannot recover stamina");
    for (int tick = 0; tick < 49; tick++) pool.tick(20, 0, 1000);
    require(pool.regular == 980 && pool.depleted, "partial recovery does not clear exhaustion");
    pool.tick(20, 0, 1000);
    require(pool.regular == 1000 && !pool.depleted, "full recovery clears exhaustion");

    pool.tick(-5, 10, 1000);
    for (int tick = 0; tick < 10; tick++) pool.tick(20, 0, 1000);
    require(pool.regular == 995, "supported recovery waits for the existing movement delay");
    pool.tick(20, 0, 1000);
    require(pool.regular == 1000, "the next supported tick restores regular reserve");
    pool.extra = 40;
    pool.tick(0, 0, 850);
    require(pool.regular == 850 && pool.extra == 40, "capacity changes never eat elixir reserve");
  }

  private static void require(boolean condition, String message) {
    if (!condition) throw new AssertionError(message);
  }
}
