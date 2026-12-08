package com.xxsx.earth.physics;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.xxsx.earth.physics.PhysicalMachineRecipeCatalog.MachineCategory;
import com.xxsx.earth.physics.PhysicalMachineRecipeCatalog.MachineRecipe;
import com.xxsx.earth.physics.client.EarthPhysicalSciencesClient;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;
import org.anti_ad.mc.ipn.api.IPNPlayerSideOnly;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Automated Stage 10 §7.1-7.3 compliance gate for Earth: Physical Sciences v0.3.0.
 */
class PhysicalSciencesStage10ComplianceTest {

    @Test
    void section71VanillaPlus256GuiTextureAndIpnGuardsExist() throws IOException {
        Path guiTex = Path.of("src/main/resources/assets/earth_physical_sciences/textures/gui/physics_machine_gui.png");
        assertTrue(Files.isRegularFile(guiTex), "Missing 256x256 Vanilla+ GUI atlas texture");
        byte[] bytes = Files.readAllBytes(guiTex);
        assertTrue(bytes.length > 24, "PNG too small");
        int w = ByteBuffer.wrap(bytes, 16, 4).getInt();
        int h = ByteBuffer.wrap(bytes, 20, 4).getInt();
        assertEquals(256, w, "GUI atlas width must be 256");
        assertEquals(256, h, "GUI atlas height must be 256");

        assertTrue(PhysicalMenus.PhysicalMachineMenu.class.isAnnotationPresent(IPNPlayerSideOnly.class));
        assertTrue(EarthPhysicalSciencesClient.PhysicalMachineScreen.class.isAnnotationPresent(IPNPlayerSideOnly.class));

        String blocksSrc = Files.readString(Path.of("src/main/java/com/xxsx/earth/physics/PhysicalBlocks.java"), StandardCharsets.UTF_8);
        assertTrue(blocksSrc.contains("super(p, \"crew_capsule\", true)"), "Crew capsule must open its GUI for tile loading");

        String toml = Files.readString(Path.of("src/main/resources/META-INF/neoforge.mods.toml"), StandardCharsets.UTF_8);
        assertTrue(toml.contains("version = \"0.3.0\""), "neoforge.mods.toml must declare version 0.3.0");
    }

    @Test
    void section72ZeroForbiddenShortcutsAndZeroCraftingTableOverlap() throws IOException {
        Path recipeDir = Path.of("src/main/resources/data/earth_physical_sciences/recipe");
        Set<String> craftingOutputs = new HashSet<>();
        List<String> forbiddenHits = new ArrayList<>();

        try (Stream<Path> s = Files.walk(recipeDir)) {
            for (Path p : s.filter(f -> f.toString().endsWith(".json")).toList()) {
                String txt = Files.readString(p, StandardCharsets.UTF_8);
                for (String bad : List.of("minecraft:redstone", "minecraft:glowstone", "minecraft:blaze_")) {
                    if (txt.contains(bad)) {
                        forbiddenHits.add(p.getFileName() + " -> " + bad);
                    }
                }
                JsonObject obj = JsonParser.parseString(txt).getAsJsonObject();
                JsonObject inner = obj.has("recipe") ? obj.getAsJsonObject("recipe") : obj;
                if (inner.has("result") && inner.getAsJsonObject("result").has("id")) {
                    craftingOutputs.add(inner.getAsJsonObject("result").get("id").getAsString());
                }
            }
        }
        assertTrue(forbiddenHits.isEmpty(), "Forbidden redstone/glowstone/blaze shortcuts found: " + forbiddenHits);

        List<MachineRecipe> catalog = PhysicalMachineRecipeCatalog.all();
        assertTrue(catalog.size() >= 25, "Expected rich machine catalog, got " + catalog.size());
        for (MachineCategory cat : MachineCategory.values()) {
            assertFalse(PhysicalMachineRecipeCatalog.forCategory(cat).isEmpty(), "Empty category: " + cat);
        }

        List<String> overlaps = new ArrayList<>();
        for (MachineRecipe r : catalog) {
            if (craftingOutputs.contains(r.outputId())) {
                overlaps.add(r.id() + " -> " + r.outputId());
            }
        }
        assertTrue(overlaps.isEmpty(), "Machine recipe overlaps 3x3 crafting table output: " + overlaps);
    }

    @Test
    void section73ThreeSyncLangZeroDupAndJeiCoverage() throws IOException {
        for (String lang : List.of("en_us", "zh_cn")) {
            Path lp = Path.of("src/main/resources/assets/earth_physical_sciences/lang/" + lang + ".json");
            JsonObject obj = JsonParser.parseString(Files.readString(lp, StandardCharsets.UTF_8)).getAsJsonObject();
            Map<String, List<String>> seen = new HashMap<>();
            for (Map.Entry<String, JsonElement> e : obj.entrySet()) {
                String k = e.getKey();
                if (k.startsWith("item.earth_physical_sciences.") || k.startsWith("block.earth_physical_sciences.")) {
                    seen.computeIfAbsent(e.getValue().getAsString(), x -> new ArrayList<>()).add(k);
                }
            }
            List<String> dups = seen.entrySet().stream()
                    .filter(e -> e.getValue().size() > 1)
                    .map(e -> e.getKey() + "=" + e.getValue())
                    .toList();
            assertTrue(dups.isEmpty(), "[LANG-DUP-NAME] detected in " + lang + ": " + dups);

            for (MachineCategory cat : MachineCategory.values()) {
                assertTrue(obj.has(cat.jeiCategoryKey()), lang + " missing JEI key: " + cat.jeiCategoryKey());
            }
            assertTrue(obj.has("screen.earth_physical_sciences.energy.tooltip"), lang + " missing GUI energy tooltip");
            assertTrue(obj.has("jei.earth_physical_sciences.info.vacuum_furnace"), lang + " missing JEI info");
        }
    }
}
