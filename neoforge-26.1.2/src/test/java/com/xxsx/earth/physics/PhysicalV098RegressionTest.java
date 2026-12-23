package com.xxsx.earth.physics;

import static org.junit.jupiter.api.Assertions.*;

import com.xxsx.earth.core.energy.EnergyRegistry;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

/**
 * v0.9.8 regression tests covering:
 * 1) Machine-type EnergyStorage canInsert/canExtract role separation & enforcement
 * 2) pullAdjacentElectricalCharge source filtering (no cross-draining between consumers)
 * 3) tickCatalogMachine early-return state-change dirty tracking (avoiding redundant sync)
 * 4) Side-docked [?] guide panel X left/right flip + viewport clamping
 * 5) Workflow least-privilege permissions & version sync
 */
final class PhysicalV098RegressionTest {

    private static Path moduleRoot() {
        Path p = Path.of("").toAbsolutePath();
        return Files.exists(p.resolve("src/main/java")) ? p : p.resolve("neoforge-26.1.2");
    }

    @Test
    void energyRoleCapabilitiesMatchGeneratorConduitAndConsumerSemantics() {
        assertFalse(PhysicalMachineMechanics.canMachineInsertEnergy("photovoltaic_panel"));
        assertTrue(PhysicalMachineMechanics.canMachineExtractEnergy("photovoltaic_panel"));

        assertTrue(PhysicalMachineMechanics.canMachineInsertEnergy("superconducting_cable"));
        assertTrue(PhysicalMachineMechanics.canMachineExtractEnergy("superconducting_cable"));

        for (String consumer : List.of(
                "vacuum_pump", "vacuum_furnace", "cryocooler", "zone_refiner",
                "wafer_fab", "isotope_separator", "cyclotron", "electromagnet")) {
            assertTrue(PhysicalMachineMechanics.canMachineInsertEnergy(consumer), consumer + " must accept energy");
            assertFalse(PhysicalMachineMechanics.canMachineExtractEnergy(consumer), consumer + " must not allow external extraction");
        }
    }

    @Test
    void pullAdjacentElectricalChargeAllowsGeneratorsAndCablesButExcludesConsumerBuffers() {
        String elec = EnergyRegistry.ELECTRICAL_CHARGE_ID;
        String thermal = EnergyRegistry.THERMAL_HEAT_ID;

        assertTrue(PhysicalMachineMechanics.canPullElectricalSource(true, elec, elec, "photovoltaic_panel"));
        assertTrue(PhysicalMachineMechanics.canPullElectricalSource(true, elec, elec, "superconducting_cable"));
        assertTrue(PhysicalMachineMechanics.canPullElectricalSource(true, elec, elec, null));

        assertFalse(PhysicalMachineMechanics.canPullElectricalSource(false, elec, elec, "photovoltaic_panel"));
        assertFalse(PhysicalMachineMechanics.canPullElectricalSource(false, elec, elec, null));
        assertFalse(PhysicalMachineMechanics.canPullElectricalSource(true, thermal, elec, null));
        assertFalse(PhysicalMachineMechanics.canPullElectricalSource(false, elec, elec, "vacuum_furnace"));
        assertFalse(PhysicalMachineMechanics.canPullElectricalSource(true, elec, elec, "vacuum_furnace"));
        assertFalse(PhysicalMachineMechanics.canPullElectricalSource(true, elec, elec, "cryocooler"));
    }

    @Test
    void tickCatalogMachineStateChangeDetectorTriggersOnlyOnRealMutations() {
        assertFalse(PhysicalMachineMechanics.didMachineStateChange(0, 0, 2, 2, "no_power", "no_power", 300, 300));
        assertTrue(PhysicalMachineMechanics.didMachineStateChange(15, 0, 1, 0, "", "", 300, 300));
        assertTrue(PhysicalMachineMechanics.didMachineStateChange(0, 0, 0, 2, "", "no_power", 300, 300));
        assertTrue(PhysicalMachineMechanics.didMachineStateChange(0, 0, 3, 3, "", "vacuum_lost", 300, 300));
        assertTrue(PhysicalMachineMechanics.didMachineStateChange(0, 0, 5, 5, "output_full", "output_full", 320, 300));
    }

    @Test
    void guidePanelXFlipsLeftWhenRightOverflowsAndClampsInsideNarrowViewports() {
        assertEquals(412, PhysicalMachineMechanics.computeGuidePanelX(232, 176, 132, 640));

        int flippedLeft = PhysicalMachineMechanics.computeGuidePanelX(180, 176, 132, 420);
        assertEquals(44, flippedLeft);
        assertTrue(flippedLeft >= 4 && flippedLeft + 132 + 4 <= 420);

        int clamped = PhysicalMachineMechanics.computeGuidePanelX(132, 176, 132, 440);
        assertTrue(clamped >= 4, "Clamped X must never go negative");
        assertTrue(clamped + 132 + 4 <= 440, "Clamped panel must fit within screen width");

        assertEquals(4, PhysicalMachineMechanics.computeGuidePanelX(10, 176, 132, 120));
    }

    @Test
    void blockEntityAndClientSourceWireAllV098FixesAndPreserveDirectMethods() throws IOException {
        String be = Files.readString(
                moduleRoot().resolve("src/main/java/com/xxsx/earth/physics/PhysicalBlockEntities.java"),
                StandardCharsets.UTF_8);

        assertTrue(be.contains("public boolean canInsert()"), "Must override canInsert()");
        assertTrue(be.contains("public boolean canExtract()"), "Must override canExtract()");
        assertTrue(be.contains("if (maxAmount <= 0L || !canInsert()) return 0L;"), "insert() must enforce canInsert()");
        assertTrue(be.contains("if (maxAmount <= 0L || !canExtract()) return 0L;"), "extract() must enforce canExtract()");
        assertTrue(be.contains("public int receiveEnergy(int amount, boolean simulate)"), "Direct receiveEnergy must remain intact");
        assertTrue(be.contains("public int extractEnergy(int amount, boolean simulate)"), "Direct extractEnergy must remain intact");
        assertTrue(be.contains("PhysicalMachineMechanics.canPullElectricalSource("), "pullAdjacentElectricalCharge must filter sources");
        assertEquals(5, countMatches(be, "\\bmarkChangedIfStateDiffered\\(prevProgress,"),
                "All 5 tickCatalogMachine early-return branches must call markChangedIfStateDiffered");

        String cli = Files.readString(
                moduleRoot().resolve("src/main/java/com/xxsx/earth/physics/client/EarthPhysicalSciencesClient.java"),
                StandardCharsets.UTF_8);
        assertTrue(cli.contains("PhysicalMachineMechanics.computeGuidePanelX("), "Client must use computeGuidePanelX");
        assertEquals(3, countMatches(cli, "\\bint gx = guidePanelX\\(\\);"),
                "init, extractBackground, and renderGuideTooltips must all use guidePanelX()");
        assertTrue(cli.contains(".bounds(this.leftPos + 154, this.topPos + 3, 16, 16)"), "[?] button bounds must stay synced");
        assertTrue(cli.contains("this.isHovering(154, 3, 16, 16, mouseX, mouseY)"), "[?] button hover hitbox must stay synced");
    }

    @Test
    void workflowUsesLeastPrivilegeTopLevelReadAndVersionSyncedTo098() throws IOException {
        Path root = moduleRoot();
        String wf = Files.readString(root.resolve("../.github/workflows/build.yml"), StandardCharsets.UTF_8);
        int jobsIdx = wf.indexOf("jobs:");
        assertTrue(jobsIdx > 0);
        String topSection = wf.substring(0, jobsIdx);
        assertTrue(topSection.contains("contents: read"), "Top-level workflow permissions must be contents: read");
        assertFalse(topSection.contains("contents: write"), "Top-level workflow permissions must not grant contents: write");
        assertTrue(wf.substring(jobsIdx).contains("contents: write"), "Release job must scope contents: write");

        String gradle = Files.readString(root.resolve("build.gradle"), StandardCharsets.UTF_8);
        String toml = Files.readString(root.resolve("src/main/resources/META-INF/neoforge.mods.toml"), StandardCharsets.UTF_8);
        assertTrue(gradle.contains("version = '0.9.8'"));
        assertTrue(toml.contains("version = \"0.9.8\""));
    }

    private static int countMatches(String text, String regex) {
        Matcher m = Pattern.compile(regex).matcher(text);
        int n = 0;
        while (m.find()) {
            n++;
        }
        return n;
    }
}
