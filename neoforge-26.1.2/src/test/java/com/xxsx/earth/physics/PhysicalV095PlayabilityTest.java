package com.xxsx.earth.physics;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.xxsx.earth.physics.PhysicalMachineMechanics.GuideEntry;
import com.xxsx.earth.physics.PhysicalMachineRecipeCatalog.MachineCategory;
import com.xxsx.earth.physics.PhysicalRadiationEngine.HazardBand;
import com.xxsx.earth.physics.PhysicalRadiationEngine.ItemSample;
import com.xxsx.earth.physics.PhysicalRadiationEngine.RadiationReading;
import com.xxsx.earth.physics.PhysicalRadiationEngine.SourceSample;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Automated v0.9.5 playability verification gate for Earth: Physical Sciences.
 * Covers dynamic Geiger readings, zero hardcoded fake readout / zero chat spam,
 * 6 differentiated machine mechanisms, strict WorldlyContainer hopper filtering,
 * complete 38-item [?] visual guide coverage, bilingual symmetry, and GitHub CI.
 */
class PhysicalV095PlayabilityTest {

    @Test
    void noHardcodedGeigerFakeReadingAndZeroChatSpamInMainSources() throws IOException {
        try (Stream<Path> s = Files.walk(Path.of("src/main/java"))) {
            for (Path p : s.filter(f -> f.toString().endsWith(".java")).toList()) {
                String src = Files.readString(p, StandardCharsets.UTF_8);
                assertFalse(src.contains("12 CPM (0.08 uSv/h)"),
                        "Hardcoded fake Geiger reading must be removed: " + p);
                assertFalse(src.contains("sendSystemMessage("),
                        "Chat spam sendSystemMessage forbidden in v0.9.5: " + p);
            }
        }
        String itemsSrc = Files.readString(
                Path.of("src/main/java/com/xxsx/earth/physics/PhysicalItems.java"), StandardCharsets.UTF_8);
        assertTrue(itemsSrc.contains("PhysicalRadiationEngine.evaluate("),
                "GeigerCounterItem must evaluate live dynamic radiation");
        assertTrue(itemsSrc.contains("phys.earth_physical_sciences.fail."),
                "PhysicalItems failMsg must match lang prefix phys.earth_physical_sciences.fail.*");
        assertTrue(itemsSrc.contains("phys.earth_physical_sciences.info."),
                "PhysicalItems infoMsg must match lang prefix phys.earth_physical_sciences.info.*");
    }

    @Test
    void geigerCounterDynamicallyRespondsToDimensionBiomeAltitudeBlocksAndCargo() {
        RadiationReading calmPlains = PhysicalRadiationEngine.evaluate(
                "minecraft:overworld", "minecraft:plains", 64, List.of(), List.of());
        RadiationReading highAltitude = PhysicalRadiationEngine.evaluate(
                "minecraft:overworld", "minecraft:jagged_peaks", 240, List.of(), List.of());
        RadiationReading deepUnderground = PhysicalRadiationEngine.evaluate(
                "minecraft:overworld", "minecraft:deep_dark", -52, List.of(), List.of());
        RadiationReading netherBasalt = PhysicalRadiationEngine.evaluate(
                "minecraft:the_nether", "minecraft:basalt_deltas", 64, List.of(), List.of());
        RadiationReading endHighlands = PhysicalRadiationEngine.evaluate(
                "minecraft:the_end", "minecraft:end_highlands", 70, List.of(), List.of());

        assertEquals(HazardBand.QUIET, calmPlains.band());
        assertTrue(highAltitude.cpm() > calmPlains.cpm() + 30, "High altitude peaks must elevate cosmic rays");
        assertEquals("cosmic", highAltitude.dominantSource());
        assertTrue(deepUnderground.cpm() > calmPlains.cpm() + 30, "Deep dark underground must elevate radon/anomaly");
        assertTrue(netherBasalt.cpm() > calmPlains.cpm() + 50, "Nether basalt deltas must be significantly hotter");
        assertTrue(endHighlands.cpm() > netherBasalt.cpm(), "The End highlands must exceed Nether baseline");

        // Nearby running cyclotron vs idle cyclotron & distance attenuation
        RadiationReading nearActiveCyclotron = PhysicalRadiationEngine.evaluate(
                "minecraft:overworld", "minecraft:plains", 64,
                List.of(new SourceSample("earth_physical_sciences:cyclotron", 1.0D, true, true)),
                List.of());
        RadiationReading farActiveCyclotron = PhysicalRadiationEngine.evaluate(
                "minecraft:overworld", "minecraft:plains", 64,
                List.of(new SourceSample("earth_physical_sciences:cyclotron", 49.0D, true, true)),
                List.of());
        RadiationReading nearIdleCyclotron = PhysicalRadiationEngine.evaluate(
                "minecraft:overworld", "minecraft:plains", 64,
                List.of(new SourceSample("earth_physical_sciences:cyclotron", 1.0D, false, true)),
                List.of());
        assertTrue(nearActiveCyclotron.cpm() > farActiveCyclotron.cpm() * 4, "Distance attenuation must apply");
        assertTrue(nearActiveCyclotron.cpm() > nearIdleCyclotron.cpm() * 3, "Running cyclotron must emit far more radiation than standby");
        assertEquals("machine", nearActiveCyclotron.dominantSource());

        // Held tritium vs backpack tritium
        RadiationReading backpackTritium = PhysicalRadiationEngine.evaluate(
                "minecraft:overworld", "minecraft:plains", 64, List.of(),
                List.of(new ItemSample("earth_physical_sciences:tritium", 1, false)));
        RadiationReading heldTritium = PhysicalRadiationEngine.evaluate(
                "minecraft:overworld", "minecraft:plains", 64, List.of(),
                List.of(new ItemSample("earth_physical_sciences:tritium", 1, true)));
        assertTrue(heldTritium.cpm() > backpackTritium.cpm(), "Held radioactive source must read higher than backpack");
        assertEquals(HazardBand.CRITICAL, heldTritium.band());
        assertEquals("cargo", heldTritium.dominantSource());
        assertNotEquals("12 CPM (0.08 uSv/h)", heldTritium.formatPrecise());
        assertTrue(heldTritium.microSievertPerHour() > 1.0D);
    }

    @Test
    void allSixProductionMachinesHaveDistinctOperableMechanics() {
        // 1. Vacuum Furnace: heats from 300K to >=1200K under vacuum -> +25% speed
        int temp = PhysicalMachineMechanics.FURNACE_AMBIENT_K;
        for (int i = 0; i < 200; i++) temp = PhysicalMachineMechanics.stepFurnaceTemp(temp, true, true);
        assertTrue(temp >= PhysicalMachineMechanics.FURNACE_OPTIMAL_K);
        assertTrue(PhysicalMachineMechanics.effectiveRecipeTicks("vacuum_furnace", 200, temp, 0)
                < PhysicalMachineMechanics.effectiveRecipeTicks("vacuum_furnace", 200, 300, 0));

        // 2. Cryocooler: cools to <=40K; adjacent ice heat sink speeds up cooling & liquefaction
        int coldNoIce = PhysicalMachineMechanics.stepCryoTemp(200, true, 0);
        int coldWithIce = PhysicalMachineMechanics.stepCryoTemp(200, true, 3);
        assertTrue(coldWithIce < coldNoIce);
        assertTrue(PhysicalMachineMechanics.effectiveRecipeTicks("cryocooler", 200, 20, 2)
                < PhysicalMachineMechanics.effectiveRecipeTicks("cryocooler", 200, 280, 0));

        // 3. Zone Refiner: multi-pass cycling 1..5 increases purity nines & output grade
        assertEquals(2, PhysicalMachineMechanics.nextPasses(1));
        assertEquals(1, PhysicalMachineMechanics.nextPasses(5));
        assertTrue(PhysicalMachineMechanics.zoneRefinerPurityNines(5, "masterwork")
                > PhysicalMachineMechanics.zoneRefinerPurityNines(1, "masterwork"));
        assertTrue(PhysicalMachineMechanics.effectiveRecipeTicks("zone_refiner", 240, 4, 0)
                > PhysicalMachineMechanics.effectiveRecipeTicks("zone_refiner", 240, 1, 0));

        // 4. Wafer Fab: Cleanroom ISO 0..4 gives speed bonus at ISO>=2 & deterministic bonus output every 3 batches at ISO>=3
        assertEquals(0, PhysicalMachineMechanics.computeCleanroomTier(10, 3));
        assertEquals(3, PhysicalMachineMechanics.computeCleanroomTier(12, 0));
        assertTrue(PhysicalMachineMechanics.effectiveRecipeTicks("wafer_fab", 200, 3, 0)
                < PhysicalMachineMechanics.effectiveRecipeTicks("wafer_fab", 200, 0, 0));
        assertFalse(PhysicalMachineMechanics.grantsWaferCleanroomBonus(2, 3));
        assertTrue(PhysicalMachineMechanics.grantsWaferCleanroomBonus(3, 3));
        assertFalse(PhysicalMachineMechanics.grantsWaferCleanroomBonus(3, 2));

        // 5. Isotope Separator: Centrifuge RPM spin-up & boost -> >=8000 RPM speeds up +35% and cuts power -15%
        int rpm = PhysicalMachineMechanics.boostCentrifugeRpm(PhysicalMachineMechanics.boostCentrifugeRpm(1500));
        assertTrue(rpm >= PhysicalMachineMechanics.CENTRIFUGE_RESONANT_RPM);
        assertTrue(PhysicalMachineMechanics.effectiveRecipeTicks("isotope_separator", 200, rpm, 0)
                < PhysicalMachineMechanics.effectiveRecipeTicks("isotope_separator", 200, 500, 0));
        assertTrue(PhysicalMachineMechanics.effectiveEnergyPerTick("isotope_separator", 40, rpm) < 40);

        // 6. Cyclotron: Magnetic resonance accelerated by adjacent electromagnets/superconducting cables -> +25% speed
        int resBase = PhysicalMachineMechanics.stepCyclotronResonance(0, true, 0);
        int resMag = PhysicalMachineMechanics.stepCyclotronResonance(0, true, 2);
        assertTrue(resMag > resBase);
        assertTrue(PhysicalMachineMechanics.effectiveRecipeTicks("cyclotron", 340, 80, 1)
                < PhysicalMachineMechanics.effectiveRecipeTicks("cyclotron", 340, 0, 0));
    }

    @Test
    void strictHopperFilteringBlocksJunkAndCrossMachineWrongSlots() throws IOException {
        // Vacuum Furnace accepts coal & ybco_precursor, rejects dirt & deuterium
        assertTrue(PhysicalMachineMechanics.isValidInputForMachine("vacuum_furnace", "minecraft:coal"));
        assertTrue(PhysicalMachineMechanics.isValidInputForMachine("vacuum_furnace", "earth_physical_sciences:ybco_precursor"));
        assertFalse(PhysicalMachineMechanics.isValidInputForMachine("vacuum_furnace", "minecraft:dirt"));
        assertFalse(PhysicalMachineMechanics.isValidInputForMachine("vacuum_furnace", "earth_physical_sciences:deuterium"));

        // Cryocooler accepts dewar_flask & helium_gas, rejects quartz
        assertTrue(PhysicalMachineMechanics.isValidInputForMachine("cryocooler", "earth_physical_sciences:dewar_flask"));
        assertTrue(PhysicalMachineMechanics.isValidInputForMachine("cryocooler", "earth_physical_sciences:helium_gas"));
        assertFalse(PhysicalMachineMechanics.isValidInputForMachine("cryocooler", "minecraft:quartz"));

        // Zone Refiner accepts quartz, deepslate, and earth_core:polysilicon
        assertTrue(PhysicalMachineMechanics.isValidInputForMachine("zone_refiner", "minecraft:quartz"));
        assertTrue(PhysicalMachineMechanics.isValidInputForMachine("zone_refiner", "earth_core:polysilicon"));
        assertFalse(PhysicalMachineMechanics.isValidInputForMachine("zone_refiner", "minecraft:cobblestone"));

        // Non-recipe utility machines reject all hopper item insertions
        assertFalse(PhysicalMachineMechanics.isValidInputForMachine("photovoltaic_panel", "minecraft:coal"));
        assertFalse(PhysicalMachineMechanics.isValidInputForMachine("vacuum_pump", "minecraft:coal"));
        assertFalse(PhysicalMachineMechanics.isValidInputForMachine("electromagnet", "minecraft:coal"));

        // Source-level verification that PhysicalBlockEntities implements strict WorldlyContainer filtering
        String beSrc = Files.readString(
                Path.of("src/main/java/com/xxsx/earth/physics/PhysicalBlockEntities.java"), StandardCharsets.UTF_8);
        assertTrue(beSrc.contains("public boolean canPlaceItem(int index, ItemStack stack)"));
        assertTrue(beSrc.contains("PhysicalMachineMechanics.isValidInputForMachine(getMachineKind(), itemId)"));
        assertTrue(beSrc.contains("return direction != Direction.DOWN && canPlaceItem(index, stack);"));
        assertTrue(beSrc.contains("return direction == Direction.DOWN && index >= 3 && index < 6 && !stack.isEmpty();"));

        String menuSrc = Files.readString(
                Path.of("src/main/java/com/xxsx/earth/physics/PhysicalMenus.java"), StandardCharsets.UTF_8);
        assertTrue(menuSrc.contains("return container.canPlaceItem(slotIdx, stack);"));
    }

    @Test
    void visualGuideCatalogCoversAll38RegisteredItemsAndAll6Machines() throws IOException {
        String mainSrc = Files.readString(
                Path.of("src/main/java/com/xxsx/earth/physics/EarthPhysicalSciences.java"), StandardCharsets.UTF_8);
        Set<String> registeredItems = new HashSet<>();
        Matcher m = Pattern.compile("register(?:MainItem|CryogenItem)\\(\"([^\"]+)\"").matcher(mainSrc);
        while (m.find()) {
            registeredItems.add("earth_physical_sciences:" + m.group(1));
        }
        assertEquals(38, registeredItems.size(), "Expected 38 registered physics items/intermediates");

        Set<String> covered = PhysicalMachineMechanics.allGuideCoveredItemIds();
        Set<String> missing = new HashSet<>();
        for (String id : registeredItems) {
            if (!covered.contains(id)) missing.add(id);
        }
        assertTrue(missing.isEmpty(), "All 38 items must be covered in the [?] 16x16 visual guide, missing: " + missing);

        for (MachineCategory cat : MachineCategory.values()) {
            List<GuideEntry> list = PhysicalMachineMechanics.guideEntriesForMachine(cat.machineKind());
            assertFalse(list.isEmpty(), "Guide entries missing for machine: " + cat.machineKind());
        }
    }

    @Test
    void clientScreenHasVisualGuideButtonDirectFeedAndNoAutoPopup() throws IOException {
        String screenSrc = Files.readString(
                Path.of("src/main/java/com/xxsx/earth/physics/client/EarthPhysicalSciencesClient.java"), StandardCharsets.UTF_8);
        assertTrue(screenSrc.contains("private boolean guideOpen = false;"), "Guide must default closed (zero auto popup)");
        assertTrue(screenSrc.contains("Component.literal(\"?\")"), "Screen must provide [?] guide toggle button");
        assertTrue(screenSrc.contains("g.item("), "Guide must render 16x16 item icons");
        assertTrue(screenSrc.contains("PhysicalMachineMechanics.allGuideEntries()"), "Guide must expose all 38 items");

        String blocksSrc = Files.readString(
                Path.of("src/main/java/com/xxsx/earth/physics/PhysicalBlocks.java"), StandardCharsets.UTF_8);
        assertTrue(blocksSrc.contains("mbe.tryDirectFeed(sp, stack)"), "BaseMachineBlock must support physical direct feeding");
        assertTrue(blocksSrc.contains("\"vacuum_furnace\".equals(machineKind)"));
        assertTrue(blocksSrc.contains("\"zone_refiner\".equals(machineKind)"));
        assertTrue(blocksSrc.contains("\"wafer_fab\".equals(machineKind)"));
        assertTrue(blocksSrc.contains("\"isotope_separator\".equals(machineKind)"));
    }

    @Test
    void newV095LangKeysAreSymmetricBetweenZhCnAndEnUs() throws IOException {
        JsonObject zh = JsonParser.parseString(Files.readString(
                Path.of("src/main/resources/assets/earth_physical_sciences/lang/zh_cn.json"), StandardCharsets.UTF_8)).getAsJsonObject();
        JsonObject en = JsonParser.parseString(Files.readString(
                Path.of("src/main/resources/assets/earth_physical_sciences/lang/en_us.json"), StandardCharsets.UTF_8)).getAsJsonObject();

        for (String key : List.of(
                "phys.earth_physical_sciences.info.geiger_precise_detail",
                "phys.earth_physical_sciences.info.geiger_coarse_detail",
                "msg.earth_physical_sciences.direct_feed",
                "msg.earth_physical_sciences.vf_quench",
                "msg.earth_physical_sciences.zone_passes",
                "msg.earth_physical_sciences.wafer_iso",
                "msg.earth_physical_sciences.iso_spin_boost",
                "screen.earth_physical_sciences.guide.title",
                "screen.earth_physical_sciences.guide.mode_all",
                "screen.earth_physical_sciences.slot.input_title")) {
            assertTrue(zh.has(key), "zh_cn.json missing key: " + key);
            assertTrue(en.has(key), "en_us.json missing key: " + key);
        }
        for (MachineCategory cat : MachineCategory.values()) {
            String mk = PhysicalMachineMechanics.mechanismBadgeKey(cat.machineKind());
            String hk = PhysicalMachineMechanics.mechanismHintKey(cat.machineKind());
            assertTrue(zh.has(mk) && en.has(mk), "Missing mechanism badge key: " + mk);
            assertTrue(zh.has(hk) && en.has(hk), "Missing mechanism hint key: " + hk);
        }
    }

    @Test
    void githubActionsWorkflowExistsAndVerifiesDependenciesAndBuild() throws IOException {
        Path wf = Path.of("../.github/workflows/build.yml");
        assertTrue(Files.isRegularFile(wf), "Missing .github/workflows/build.yml");
        String yaml = Files.readString(wf, StandardCharsets.UTF_8);
        assertTrue(yaml.contains("earth-core-neoforge-26.1.2-beta.jar"));
        assertTrue(yaml.contains("earth-lore-neoforge-26.1.2-beta.jar"));
        assertTrue(yaml.contains("sha256sum -c"));
        assertTrue(yaml.contains("gradle check build"));
        assertTrue(yaml.contains("earth-physical-sciences-neoforge-26.1.2-beta.jar"));
    }
}
