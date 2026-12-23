package com.xxsx.earth.physics;

import com.xxsx.earth.physics.PhysicalMachineRecipeCatalog.IngredientSlot;
import com.xxsx.earth.physics.PhysicalMachineRecipeCatalog.MachineCategory;
import com.xxsx.earth.physics.PhysicalMachineRecipeCatalog.MachineRecipe;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Pure-Java differentiated physical machine mechanics, strict hopper filter,
 * and complete 38-item [?] visual guide catalog for Earth: Physical Sciences v0.9.5.
 */
public final class PhysicalMachineMechanics {
    private PhysicalMachineMechanics() {}

    public static final int KIND_VACUUM_FURNACE = 0;
    public static final int KIND_CRYOCOOLER = 1;
    public static final int KIND_ZONE_REFINER = 2;
    public static final int KIND_WAFER_FAB = 3;
    public static final int KIND_ISOTOPE_SEPARATOR = 4;
    public static final int KIND_CYCLOTRON = 5;
    public static final int KIND_PHOTOVOLTAIC_PANEL = 6;
    public static final int KIND_VACUUM_PUMP = 7;
    public static final int KIND_ELECTROMAGNET = 8;
    public static final int KIND_SUPERCONDUCTING_CABLE = 9;

    public static final int FURNACE_AMBIENT_K = 300;
    public static final int FURNACE_OPTIMAL_K = 1200;
    public static final int FURNACE_MAX_K = 1800;

    public static final int CRYO_AMBIENT_K = 290;
    public static final int CRYO_OPTIMAL_K = 40;
    public static final int CRYO_MIN_K = 4;

    public static final int CENTRIFUGE_RESONANT_RPM = 8000;
    public static final int CENTRIFUGE_MAX_RPM = 12000;

    public static final int CYCLOTRON_RESONANT_PCT = 60;
    public static final int CYCLOTRON_MAX_PCT = 100;

    private static final List<String> KIND_ORDER = List.of(
            "vacuum_furnace",
            "cryocooler",
            "zone_refiner",
            "wafer_fab",
            "isotope_separator",
            "cyclotron",
            "photovoltaic_panel",
            "vacuum_pump",
            "electromagnet",
            "superconducting_cable"
    );

    public static int kindToId(String kind) {
        if (kind == null) return KIND_VACUUM_FURNACE;
        int idx = KIND_ORDER.indexOf(kind);
        return idx >= 0 ? idx : KIND_VACUUM_FURNACE;
    }

    public static String idToKind(int id) {
        if (id < 0 || id >= KIND_ORDER.size()) return "vacuum_furnace";
        return KIND_ORDER.get(id);
    }

    public static boolean isProductionMachine(String kind) {
        return MachineCategory.byKind(kind).isPresent();
    }

    // --- 1. Strict recipe-aware hopper & slot input filtering ---
    private static final Map<String, Set<String>> ACCEPTED_INPUTS = buildAcceptedInputs();

    private static Map<String, Set<String>> buildAcceptedInputs() {
        Map<String, Set<String>> map = new LinkedHashMap<>();
        for (MachineCategory cat : MachineCategory.values()) {
            Set<String> ids = new LinkedHashSet<>();
            for (MachineRecipe r : PhysicalMachineRecipeCatalog.forCategory(cat)) {
                for (IngredientSlot slot : r.inputs()) {
                    ids.add(slot.itemId());
                }
            }
            if (cat == MachineCategory.ZONE_REFINER) {
                ids.add("earth_core:polysilicon");
            }
            map.put(cat.machineKind(), Collections.unmodifiableSet(ids));
        }
        return Collections.unmodifiableMap(map);
    }

    public static Set<String> acceptedInputIds(String machineKind) {
        if (machineKind == null) return Set.of();
        return ACCEPTED_INPUTS.getOrDefault(machineKind, Set.of());
    }

    public static boolean isValidInputForMachine(String machineKind, String itemId) {
        if (machineKind == null || itemId == null || itemId.isBlank()) return false;
        Set<String> allowed = ACCEPTED_INPUTS.get(machineKind);
        return allowed != null && allowed.contains(itemId);
    }

    // --- 2. Six Differentiated Physical Machine Mechanics ---

    /** 1) Vacuum Furnace: thermal chamber 300K -> 1800K; >=1200K boosts sintering speed +25%. */
    public static int stepFurnaceTemp(int currentK, boolean active, boolean hasVacuum) {
        int clamped = Math.max(FURNACE_AMBIENT_K, Math.min(FURNACE_MAX_K, currentK));
        if (active && hasVacuum) {
            return Math.min(FURNACE_MAX_K, clamped + 6);
        }
        return Math.max(FURNACE_AMBIENT_K, clamped - 2);
    }

    /** 2) Cryocooler: cryogenic reservoir 290K -> 4K; adjacent ice heat sink speeds cooling & gives +20% liquefaction speed. */
    public static int stepCryoTemp(int currentK, boolean active, int adjacentIceBlocks) {
        int clamped = Math.max(CRYO_MIN_K, Math.min(CRYO_AMBIENT_K, currentK));
        int sinkBonus = Math.min(4, Math.max(0, adjacentIceBlocks));
        if (active) {
            return Math.max(CRYO_MIN_K, clamped - (3 + sinkBonus));
        }
        int warmRate = sinkBonus > 0 ? 1 : 2;
        return Math.min(CRYO_AMBIENT_K, clamped + warmRate);
    }

    /** 3) Zone Refiner: multi-pass crystal pulling (1..5 passes -> 5N..9N target purity). */
    public static int clampPasses(int passes) {
        return Math.max(1, Math.min(5, passes));
    }

    public static int nextPasses(int currentPasses) {
        int c = clampPasses(currentPasses);
        return c >= 5 ? 1 : c + 1;
    }

    public static double zoneRefinerPurityNines(int passes, String machineGrade) {
        double maxNines = PhysicalScienceMath.zoneRefinerMaxNines(machineGrade);
        double target = 4.5D + clampPasses(passes) * 1.0D;
        return Math.min(maxNines, target);
    }

    public static String zoneRefinerOutputGrade(int passes, String machineGrade) {
        return PhysicalScienceMath.deriveGrade("purity_nines", zoneRefinerPurityNines(passes, machineGrade));
    }

    /** 4) Wafer Fab: Cleanroom ISO Tier 0..4 computed from clean vs dusty enclosure blocks. */
    public static int computeCleanroomTier(int cleanShellBlocks, int contaminatedBlocks) {
        if (contaminatedBlocks >= 3) return 0;
        int effective = Math.max(0, cleanShellBlocks - contaminatedBlocks * 3);
        if (effective >= 18) return 4;
        if (effective >= 12) return 3;
        if (effective >= 7) return 2;
        if (effective >= 3) return 1;
        return 0;
    }

    public static boolean grantsWaferCleanroomBonus(int cleanroomTier, int completedBatchNumber) {
        return cleanroomTier >= 3 && completedBatchNumber > 0 && (completedBatchNumber % 3 == 0);
    }

    /** 5) Isotope Separator: Gas Centrifuge Rotor 0..12000 RPM; >=8000 RPM boosts speed +35% and cuts power -15%. */
    public static int stepCentrifugeRpm(int currentRpm, boolean active) {
        int clamped = Math.max(0, Math.min(CENTRIFUGE_MAX_RPM, currentRpm));
        if (active) {
            return Math.min(CENTRIFUGE_MAX_RPM, clamped + 45);
        }
        return Math.max(0, clamped - 25);
    }

    public static int boostCentrifugeRpm(int currentRpm) {
        return Math.min(CENTRIFUGE_MAX_RPM, Math.max(0, currentRpm) + 3500);
    }

    /** 6) Cyclotron: Magnetic Resonance 0..100%; adjacent electromagnets or cooled superconducting cables amplify field. */
    public static int stepCyclotronResonance(int currentPct, boolean active, int adjacentMagnets) {
        int clamped = Math.max(0, Math.min(CYCLOTRON_MAX_PCT, currentPct));
        int boost = Math.min(3, Math.max(0, adjacentMagnets));
        if (active) {
            return Math.min(CYCLOTRON_MAX_PCT, clamped + 2 + boost);
        }
        return Math.max(0, clamped - 1);
    }

    public static int initialAuxMetric(String kind) {
        if (kind == null) return 0;
        return switch (kind) {
            case "vacuum_furnace" -> FURNACE_AMBIENT_K;
            case "cryocooler" -> CRYO_AMBIENT_K;
            case "zone_refiner" -> 1;
            default -> 0;
        };
    }

    /**
     * Computes effective processing ticks for a recipe given the machine's live physical mechanism state.
     * Guarantees every one of the 6 machines behaves distinctly under real operating conditions.
     */
    public static int effectiveRecipeTicks(String kind, int baseTicks, int auxMetric, int envBonus) {
        int base = Math.max(20, baseTicks);
        if (kind == null) return base;
        return switch (kind) {
            case "vacuum_furnace" -> auxMetric >= FURNACE_OPTIMAL_K
                    ? Math.max(20, (int) Math.round(base * 0.75D))
                    : base;
            case "cryocooler" -> (auxMetric <= CRYO_OPTIMAL_K || envBonus > 0)
                    ? Math.max(20, (int) Math.round(base * (auxMetric <= CRYO_OPTIMAL_K && envBonus > 0 ? 0.70D : 0.80D)))
                    : base;
            case "zone_refiner" -> {
                int p = clampPasses(auxMetric);
                yield Math.max(40, (int) Math.round(base * (1.0D + (p - 1) * 0.25D)));
            }
            case "wafer_fab" -> auxMetric >= 2
                    ? Math.max(20, (int) Math.round(base * 0.85D))
                    : base;
            case "isotope_separator" -> auxMetric >= CENTRIFUGE_RESONANT_RPM
                    ? Math.max(20, (int) Math.round(base * 0.65D))
                    : (auxMetric < 2000 ? (int) Math.round(base * 1.15D) : base);
            case "cyclotron" -> (auxMetric >= CYCLOTRON_RESONANT_PCT || envBonus > 0)
                    ? Math.max(40, (int) Math.round(base * 0.75D))
                    : base;
            default -> base;
        };
    }

    /** Computes effective EOU/t for the machine based on its physical mechanism (e.g. resonant centrifuge saves 15% power). */
    public static int effectiveEnergyPerTick(String kind, int baseEouPerTick, int auxMetric) {
        int base = Math.max(1, baseEouPerTick);
        if ("isotope_separator".equals(kind) && auxMetric >= CENTRIFUGE_RESONANT_RPM) {
            return Math.max(1, (int) Math.round(base * 0.85D));
        }
        return base;
    }

    public static String nextMultimeterMode(String current) {
        if ("flow".equals(current)) return "capacity";
        if ("capacity".equals(current)) return "loss";
        return "flow";
    }

    public static String normalizeMultimeterMode(String mode) {
        if ("capacity".equals(mode) || "loss".equals(mode)) return mode;
        return "flow";
    }

    public static String multimeterModeLangKey(String mode) {
        return "phys.earth_physical_sciences.multimeter.mode." + normalizeMultimeterMode(mode);
    }

    public static int multimeterChargePercent(int stored, int max) {
        if (max <= 0 || stored <= 0) return 0;
        return Math.min(100, (int) Math.round((stored * 100.0D) / max));
    }

    public static int multimeterEfficiencyPercent(String grade, int faultCode) {
        int base = switch (grade == null ? "C" : grade) {
            case "S" -> 100;
            case "A" -> 95;
            case "B" -> 90;
            case "D" -> 72;
            default -> 82;
        };
        if (faultCode == 2 || faultCode == 3 || faultCode == 4 || faultCode == 5) {
            return Math.max(0, base - 25);
        }
        return base;
    }

    public static String faultStatusLangKey(int faultCode) {
        return switch (faultCode) {
            case 1 -> "screen.earth_physical_sciences.status.running_short";
            case 2 -> "screen.earth_physical_sciences.status.no_power";
            case 3 -> "screen.earth_physical_sciences.status.vacuum_lost";
            case 4 -> "screen.earth_physical_sciences.status.lore_locked";
            case 5 -> "screen.earth_physical_sciences.status.output_full";
            default -> "screen.earth_physical_sciences.status.idle";
        };
    }

    public static String mechanismBadgeKey(String kind) {
        if (kind == null) return "screen.earth_physical_sciences.mech.generic";
        return "screen.earth_physical_sciences.mech." + kind;
    }

    public static String mechanismHintKey(String kind) {
        if (kind == null) return "screen.earth_physical_sciences.mech_hint.generic";
        return "screen.earth_physical_sciences.mech_hint." + kind;
    }

    // --- 3. Complete [?] 16x16 Visual Icon Guide covering ALL 38 registered items ---

    public record GuideEntry(
            String id,
            String stationKind,
            List<IngredientSlot> inputs,
            String outputId,
            int outputCount,
            int ticks,
            int energyPerTick,
            boolean requiresVacuum,
            String noteKey
    ) {}

    private static final List<GuideEntry> ALL_GUIDE_ENTRIES = buildAllGuideEntries();

    private static List<GuideEntry> buildAllGuideEntries() {
        List<GuideEntry> entries = new ArrayList<>();
        // 24 Machine recipes across all 6 production machines (covers 31/38 items)
        for (MachineRecipe r : PhysicalMachineRecipeCatalog.all()) {
            entries.add(new GuideEntry(
                    r.id(),
                    r.category().machineKind(),
                    r.inputs(),
                    r.outputId(),
                    r.outputCount(),
                    r.ticks(),
                    r.energyPerTick(),
                    r.requiresVacuum(),
                    r.requiresVacuum() ? "guide.earth_physical_sciences.note.vacuum" : "guide.earth_physical_sciences.note.machine"
            ));
        }
        // Remaining 7 workbench-crafted intermediates & instruments (completes 38/38 items!)
        entries.add(new GuideEntry(
                "craft_barium_carbonate", "crafting_table",
                List.of(new IngredientSlot("minecraft:calcite", 2), new IngredientSlot("minecraft:coal", 1)),
                "earth_physical_sciences:barium_carbonate", 2, 0, 0, false,
                "guide.earth_physical_sciences.note.workbench_ybco"
        ));
        entries.add(new GuideEntry(
                "craft_ybco_precursor", "crafting_table",
                List.of(new IngredientSlot("earth_physical_sciences:barium_carbonate", 2), new IngredientSlot("minecraft:copper_ingot", 2)),
                "earth_physical_sciences:ybco_precursor", 2, 0, 0, false,
                "guide.earth_physical_sciences.note.workbench_superconductor"
        ));
        entries.add(new GuideEntry(
                "craft_circuit_board", "crafting_table",
                List.of(new IngredientSlot("earth_physical_sciences:transistor", 2), new IngredientSlot("earth_physical_sciences:integrated_circuit", 1)),
                "earth_physical_sciences:circuit_board", 1, 0, 0, false,
                "guide.earth_physical_sciences.note.workbench_electronics"
        ));
        entries.add(new GuideEntry(
                "craft_power_bus", "crafting_table",
                List.of(new IngredientSlot("minecraft:copper_ingot", 3), new IngredientSlot("minecraft:iron_ingot", 2)),
                "earth_physical_sciences:power_bus", 2, 0, 0, false,
                "guide.earth_physical_sciences.note.workbench_power"
        ));
        entries.add(new GuideEntry(
                "craft_high_density_cell", "crafting_table",
                List.of(new IngredientSlot("earth_physical_sciences:power_bus", 1), new IngredientSlot("earth_physical_sciences:carbon_fiber", 2)),
                "earth_physical_sciences:high_density_cell", 1, 0, 0, false,
                "guide.earth_physical_sciences.note.instrument_cell"
        ));
        entries.add(new GuideEntry(
                "craft_geiger_counter", "crafting_table",
                List.of(new IngredientSlot("earth_physical_sciences:vacuum_tube", 1), new IngredientSlot("earth_physical_sciences:argon", 1), new IngredientSlot("earth_physical_sciences:power_bus", 1)),
                "earth_physical_sciences:geiger_counter", 1, 0, 0, false,
                "guide.earth_physical_sciences.note.instrument_geiger"
        ));
        entries.add(new GuideEntry(
                "craft_multimeter", "crafting_table",
                List.of(new IngredientSlot("minecraft:copper_ingot", 2), new IngredientSlot("minecraft:iron_ingot", 2), new IngredientSlot("minecraft:glass_pane", 1)),
                "earth_physical_sciences:multimeter", 1, 0, 0, false,
                "guide.earth_physical_sciences.note.instrument_multimeter"
        ));
        entries.add(new GuideEntry(
                "craft_echo_sounder", "crafting_table",
                List.of(new IngredientSlot("minecraft:copper_ingot", 2), new IngredientSlot("minecraft:amethyst_shard", 1), new IngredientSlot("minecraft:iron_ingot", 2)),
                "earth_physical_sciences:echo_sounder", 1, 0, 0, false,
                "guide.earth_physical_sciences.note.instrument_echo"
        ));
        return Collections.unmodifiableList(entries);
    }

    public static List<GuideEntry> allGuideEntries() {
        return ALL_GUIDE_ENTRIES;
    }

    public static List<GuideEntry> guideEntriesForMachine(String machineKind) {
        if (machineKind == null) return ALL_GUIDE_ENTRIES;
        List<GuideEntry> matching = ALL_GUIDE_ENTRIES.stream()
                .filter(e -> machineKind.equals(e.stationKind()))
                .toList();
        return matching.isEmpty() ? ALL_GUIDE_ENTRIES : matching;
    }

    public static Set<String> allGuideCoveredItemIds() {
        Set<String> covered = new LinkedHashSet<>();
        for (GuideEntry e : ALL_GUIDE_ENTRIES) {
            covered.add(e.outputId());
            for (IngredientSlot slot : e.inputs()) {
                covered.add(slot.itemId());
            }
        }
        return Collections.unmodifiableSet(covered);
    }

    /**
     * EnergyStorage insert capability by machine kind:
     * photovoltaic_panel is generator-only (canInsert=false); superconducting_cable and consumers accept input.
     */
    public static boolean canMachineInsertEnergy(String machineKind) {
        return !"photovoltaic_panel".equals(machineKind);
    }

    /**
     * EnergyStorage extract capability by machine kind:
     * only photovoltaic_panel (generator) and superconducting_cable (bidirectional conduit) allow external extraction.
     */
    public static boolean canMachineExtractEnergy(String machineKind) {
        return "photovoltaic_panel".equals(machineKind) || "superconducting_cable".equals(machineKind);
    }

    /**
     * Source eligibility check for {@code pullAdjacentElectricalCharge}:
     * requires {@code srcCanExtract}, matching electrical charge type, and excludes non-extractable
     * power-consuming {@code PhysicalMachineBlockEntity} buffers from cross-draining each other.
     */
    public static boolean canPullElectricalSource(
            boolean srcCanExtract,
            String srcEnergyTypeId,
            String electricalChargeId,
            String srcPhysicalMachineKind) {
        if (!srcCanExtract || electricalChargeId == null || !electricalChargeId.equals(srcEnergyTypeId)) {
            return false;
        }
        if (srcPhysicalMachineKind != null) {
            return canMachineExtractEnergy(srcPhysicalMachineKind);
        }
        return true;
    }

    /**
     * Returns true iff a catalog machine tick mutated persisted state (progress, fault, faultCode, or auxMetric),
     * so early-return branches call {@code setChanged()} only on real state transitions without redundant dirtying.
     */
    public static boolean didMachineStateChange(
            int prevProgress, int currProgress,
            int prevFaultCode, int currFaultCode,
            String prevFault, String currFault,
            int prevAux, int currAux) {
        return prevProgress != currProgress
                || prevFaultCode != currFaultCode
                || prevAux != currAux
                || !Objects.equals(prevFault, currFault);
    }

    /**
     * Computes viewport-safe X coordinate for the side-docked [?] visual guide panel:
     * prefers docking right of the machine screen, flips left if right overflows, and clamps within {@code [4, screenWidth - panelWidth - 4]}.
     */
    public static int computeGuidePanelX(int leftPos, int imageWidth, int panelWidth, int screenWidth) {
        int rightX = leftPos + imageWidth + 4;
        if (rightX + panelWidth + 4 <= screenWidth) {
            return rightX;
        }
        int leftX = leftPos - panelWidth - 4;
        if (leftX >= 4) {
            return leftX;
        }
        int maxX = Math.max(4, screenWidth - panelWidth - 4);
        return Math.max(4, Math.min(rightX, maxX));
    }
}
