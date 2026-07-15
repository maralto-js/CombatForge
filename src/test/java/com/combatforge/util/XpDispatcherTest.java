package com.combatforge.util;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests the mode parsing and command rendering of XpDispatcher (no Bukkit needed).
 */
class XpDispatcherTest {

    @Test
    void parseMode_knownValues() {
        assertEquals(XpDispatcher.Mode.MMOCORE, XpDispatcher.parseMode("mmocore"));
        assertEquals(XpDispatcher.Mode.COMMAND, XpDispatcher.parseMode("command"));
        assertEquals(XpDispatcher.Mode.VANILLA, XpDispatcher.parseMode("vanilla"));
        assertEquals(XpDispatcher.Mode.NONE, XpDispatcher.parseMode("none"));
    }

    @Test
    void parseMode_isCaseInsensitiveAndTrimmed() {
        assertEquals(XpDispatcher.Mode.COMMAND, XpDispatcher.parseMode("  COMMAND  "));
        assertEquals(XpDispatcher.Mode.VANILLA, XpDispatcher.parseMode("Vanilla"));
    }

    @Test
    void parseMode_unknownOrNull_defaultsToMmocore() {
        assertEquals(XpDispatcher.Mode.MMOCORE, XpDispatcher.parseMode("bogus"));
        assertEquals(XpDispatcher.Mode.MMOCORE, XpDispatcher.parseMode(null));
        assertEquals(XpDispatcher.Mode.MMOCORE, XpDispatcher.parseMode(""));
    }

    @Test
    void renderCommand_replacesBothPlaceholders() {
        assertEquals("mmocore admin exp give Steve main 500",
            XpDispatcher.renderCommand("mmocore admin exp give {player} main {xp}", "Steve", 500));
    }

    @Test
    void renderCommand_aureliumSkillsTemplate() {
        assertEquals("aureliumskills addxp Alex fighting 120",
            XpDispatcher.renderCommand("aureliumskills addxp {player} fighting {xp}", "Alex", 120));
    }

    @Test
    void renderCommand_withoutPlaceholders_isUnchanged() {
        assertEquals("say hi", XpDispatcher.renderCommand("say hi", "Steve", 500));
    }
}
