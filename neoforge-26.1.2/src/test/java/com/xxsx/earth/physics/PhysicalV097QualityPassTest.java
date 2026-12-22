package com.xxsx.earth.physics;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

final class PhysicalV097QualityPassTest {
    private static final Pattern MC_FORMAT = Pattern.compile("%(?:(\\d+)\\$)?([A-Za-z%]|$)");

    private static Path moduleRoot() {
        Path p = Path.of("").toAbsolutePath();
        return Files.exists(p.resolve("src/main/java")) ? p : p.resolve("neoforge-26.1.2");
    }

    @Test
    void multimeterModesCycleAndComputeRealTelemetry() {
        assertEquals("capacity", PhysicalMachineMechanics.nextMultimeterMode("flow"));
        assertEquals("loss", PhysicalMachineMechanics.nextMultimeterMode("capacity"));
        assertEquals("flow", PhysicalMachineMechanics.nextMultimeterMode("loss"));
        assertEquals(50, PhysicalMachineMechanics.multimeterChargePercent(200000, 400000));
        assertEquals(0, PhysicalMachineMechanics.multimeterChargePercent(0, 400000));
        assertEquals(100, PhysicalMachineMechanics.multimeterEfficiencyPercent("S", 1));
        assertEquals(75, PhysicalMachineMechanics.multimeterEfficiencyPercent("S", 2));
        assertTrue(PhysicalMachineMechanics.multimeterEfficiencyPercent("A", 0)
                > PhysicalMachineMechanics.multimeterEfficiencyPercent("D", 0));
    }

    @Test
    void multimeterItemLocalizesModesAndCoarseStateAndBranchesOnActiveMode() throws IOException {
        String itemsSrc = Files.readString(
                moduleRoot().resolve("src/main/java/com/xxsx/earth/physics/PhysicalItems.java"),
                StandardCharsets.UTF_8);
        assertFalse(itemsSrc.contains("\"powered\" : \"unpowered\""),
                "Multimeter coarse readout must not pass raw English strings");
        assertTrue(itemsSrc.contains("multimeterModeLangKey(next)"),
                "Multimeter mode switch must localize mode labels");
        assertTrue(itemsSrc.contains("\"capacity\".equals(mode)") && itemsSrc.contains("\"loss\".equals(mode)"),
                "Multimeter must branch on flow/capacity/loss modes");
    }

    @Test
    void guideToggleButtonUsesStandard16x16BoundsAndSyncedHitbox() throws IOException {
        String cli = Files.readString(
                moduleRoot().resolve("src/main/java/com/xxsx/earth/physics/client/EarthPhysicalSciencesClient.java"),
                StandardCharsets.UTF_8);
        assertTrue(cli.contains(".bounds(this.leftPos + 154, this.topPos + 3, 16, 16)"));
        assertTrue(cli.contains("this.isHovering(154, 3, 16, 16, mouseX, mouseY)"));
    }

    @Test
    void langFilesHaveValidMinecraftFormatSpecifiersAndPlaceholderParity() throws IOException {
        JsonObject en = JsonParser.parseString(Files.readString(
                moduleRoot().resolve("src/main/resources/assets/earth_physical_sciences/lang/en_us.json"),
                StandardCharsets.UTF_8)).getAsJsonObject();
        JsonObject zh = JsonParser.parseString(Files.readString(
                moduleRoot().resolve("src/main/resources/assets/earth_physical_sciences/lang/zh_cn.json"),
                StandardCharsets.UTF_8)).getAsJsonObject();
        assertEquals(en.keySet(), zh.keySet());
        for (Map.Entry<String, JsonElement> e : en.entrySet()) {
            String k = e.getKey();
            assertEquals(validateMcFormat(k, "en_us", e.getValue().getAsString()),
                    validateMcFormat(k, "zh_cn", zh.get(k).getAsString()),
                    "Placeholder count mismatch for " + k);
        }
    }

    private static int validateMcFormat(String key, String lang, String val) {
        Matcher m = MC_FORMAT.matcher(val);
        int idx = 0, max = 0;
        while (m.find()) {
            String pos = m.group(1);
            String spec = m.group(2);
            if ("%".equals(spec)) continue;
            assertEquals("s", spec, "Invalid MC specifier '" + m.group(0) + "' in " + lang + " " + key);
            if (pos != null) max = Math.max(max, Integer.parseInt(pos));
            else max = Math.max(max, ++idx);
        }
        return max;
    }
}
