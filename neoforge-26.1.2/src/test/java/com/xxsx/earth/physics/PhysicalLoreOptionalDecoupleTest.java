package com.xxsx.earth.physics;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/**
 * Verifies Plan A (earth_lore optional decoupling) for earth_physical_sciences v0.9.6:
 * 1) neoforge.mods.toml declares earth_lore as optional and preserves earth_core as required
 * 2) ONLY compat/PhysicalLoreCompat.java references com.xxsx.earth.lore.*
 * 3) Safe standalone degradation when earth_lore is absent (all physics unlocked, never locked)
 */
class PhysicalLoreOptionalDecoupleTest {

    @AfterEach
    void resetOverride() {
        PhysicalLoreIntegration.setTestLoreLoadedOverride(null);
    }

    @Test
    void modsTomlDeclaresEarthLoreOptionalAndCoreRequired() throws IOException {
        String toml = Files.readString(Path.of("src/main/resources/META-INF/neoforge.mods.toml"), StandardCharsets.UTF_8);
        assertTrue(toml.contains("version = \"0.9.6\""));
        assertTrue(toml.matches("(?s).*modId=\"earth_lore\"\\s+type=\"optional\".*"),
                "earth_lore must be declared type=\"optional\"");
        assertTrue(toml.matches("(?s).*modId=\"earth_core\"\\s+type=\"required\".*"),
                "earth_core must remain type=\"required\"");
    }

    @Test
    void onlyIsolatedCompatClassImportsEarthLore() throws IOException {
        Path srcRoot = Path.of("src/main/java/com/xxsx/earth/physics");
        List<String> importers;
        try (Stream<Path> s = Files.walk(srcRoot)) {
            importers = s.filter(p -> p.toString().endsWith(".java"))
                    .filter(p -> {
                        try {
                            return Files.readString(p, StandardCharsets.UTF_8).contains("import com.xxsx.earth.lore.");
                        } catch (IOException e) {
                            return false;
                        }
                    })
                    .map(p -> srcRoot.relativize(p).toString().replace('\\', '/'))
                    .sorted()
                    .toList();
        }
        assertEquals(List.of("compat/PhysicalLoreCompat.java"), importers,
                "All com.xxsx.earth.lore.* imports must be isolated strictly in compat/PhysicalLoreCompat.java");
    }

    @Test
    void gracefulDegradationWhenEarthLoreAbsent() {
        PhysicalLoreIntegration.setTestLoreLoadedOverride(false);
        assertFalse(PhysicalLoreIntegration.isLoreLoaded());
        assertTrue(PhysicalLoreIntegration.hasNode(null, PhysicalLoreIntegration.K_PHY_01));
        assertTrue(PhysicalLoreIntegration.canRead(null, PhysicalLoreIntegration.K_PHY_08));
        assertFalse(PhysicalLoreIntegration.isMachineLocked(null, null));
        assertDoesNotThrow(() -> PhysicalLoreIntegration.setMachineOwner(null, null));
        assertTrue(PhysicalLoreIntegration.makeResearchNote(PhysicalLoreIntegration.K_PHY_01, "Physicist").isEmpty());
    }
}
