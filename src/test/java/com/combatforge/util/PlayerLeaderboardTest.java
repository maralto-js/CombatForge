package com.combatforge.util;

import org.junit.jupiter.api.Test;
import java.util.List;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests the player ranking aggregation and ordering (no Bukkit needed).
 */
class PlayerLeaderboardTest {

    private static final UUID A = UUID.randomUUID();
    private static final UUID B = UUID.randomUUID();
    private static final UUID C = UUID.randomUUID();

    @Test
    void record_accumulatesKillsAndXp() {
        PlayerLeaderboard lb = new PlayerLeaderboard();
        lb.record(A, "Alice", 100, true);
        lb.record(A, "Alice", 50, false);
        assertEquals(1, lb.kills(A));
        assertEquals(150, lb.xp(A));
    }

    @Test
    void topByXp_sortedDescending() {
        PlayerLeaderboard lb = new PlayerLeaderboard();
        lb.record(A, "Alice", 300, true);
        lb.record(B, "Bob", 900, true);
        lb.record(C, "Cara", 600, true);

        List<PlayerLeaderboard.Row> top = lb.topByXp(3);
        assertEquals("Bob", top.get(0).name());
        assertEquals("Cara", top.get(1).name());
        assertEquals("Alice", top.get(2).name());
    }

    @Test
    void topByKills_sortedDescending() {
        PlayerLeaderboard lb = new PlayerLeaderboard();
        for (int i = 0; i < 5; i++) lb.record(A, "Alice", 10, true);
        for (int i = 0; i < 9; i++) lb.record(B, "Bob", 10, true);

        List<PlayerLeaderboard.Row> top = lb.topByKills(2);
        assertEquals("Bob", top.get(0).name());
        assertEquals(9, top.get(0).kills());
        assertEquals("Alice", top.get(1).name());
    }

    @Test
    void topLimit_respected() {
        PlayerLeaderboard lb = new PlayerLeaderboard();
        lb.record(A, "Alice", 10, true);
        lb.record(B, "Bob", 20, true);
        lb.record(C, "Cara", 30, true);
        assertEquals(2, lb.topByXp(2).size());
    }

    @Test
    void rankByXp_isOneBased() {
        PlayerLeaderboard lb = new PlayerLeaderboard();
        lb.record(A, "Alice", 300, true);
        lb.record(B, "Bob", 900, true);
        lb.record(C, "Cara", 600, true);
        assertEquals(1, lb.rankByXp(B));
        assertEquals(2, lb.rankByXp(C));
        assertEquals(3, lb.rankByXp(A));
    }

    @Test
    void rankByKills_unknownPlayerIsZero() {
        PlayerLeaderboard lb = new PlayerLeaderboard();
        lb.record(A, "Alice", 10, true);
        assertEquals(0, lb.rankByKills(UUID.randomUUID()));
    }

    @Test
    void unknownPlayer_returnsZeroTotals() {
        PlayerLeaderboard lb = new PlayerLeaderboard();
        assertEquals(0, lb.kills(UUID.randomUUID()));
        assertEquals(0, lb.xp(UUID.randomUUID()));
    }
}
