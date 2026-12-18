package com.xxsx.earth.physics;

import java.util.List;
import java.util.Locale;

/**
 * Pure-Java dynamic radiation calculator for the Geiger Counter (v0.9.5).
 * Replaces the legacy hardcoded fake reading with live environmental flux
 * from dimension, biome, altitude (cosmic rays & deep radon), nearby blocks/machines,
 * and carried/held radioactive items.
 */
public final class PhysicalRadiationEngine {
    public static final double CPM_TO_USV_PER_HOUR = 0.0065D;

    private PhysicalRadiationEngine() {}

    public enum HazardBand {
        QUIET("quiet"),
        ELEVATED("elevated"),
        HIGH("high"),
        CRITICAL("critical");

        private final String key;
        HazardBand(String key) { this.key = key; }
        public String key() { return key; }
    }

    public record SourceSample(String id, double distSq, boolean active, boolean machine) {}

    public record ItemSample(String id, int count, boolean held) {}

    public record RadiationReading(
            int cpm,
            double microSievertPerHour,
            HazardBand band,
            String dominantSource,
            String hottestSourceId,
            int envCpm,
            int nearbyCpm,
            int cargoCpm
    ) {
        public String formatPrecise() {
            return String.format(Locale.ROOT, "%d CPM (%.2f uSv/h)", cpm, microSievertPerHour);
        }

        public float clickPitch() {
            double norm = Math.min(1.0D, cpm / 320.0D);
            return (float) (0.80D + norm * 1.10D);
        }

        public int clickBurstCount() {
            if (cpm >= 300) return 4;
            if (cpm >= 100) return 3;
            if (cpm >= 25) return 2;
            return 1;
        }
    }

    public static double dimensionBaselineCpm(String dimensionId) {
        if (dimensionId == null) return 10.0D;
        String d = dimensionId.toLowerCase(Locale.ROOT);
        if (d.contains("the_nether") || d.endsWith(":nether")) return 42.0D;
        if (d.contains("the_end") || d.endsWith(":end")) return 78.0D;
        if (d.contains("overworld")) return 10.0D;
        return 24.0D;
    }

    public static double biomeDeltaCpm(String biomeId) {
        if (biomeId == null || biomeId.isBlank()) return 0.0D;
        String b = biomeId.toLowerCase(Locale.ROOT);
        if (b.contains("basalt_deltas") || b.contains("soul_sand_valley")) return 28.0D;
        if (b.contains("crimson_forest") || b.contains("warped_forest") || b.contains("nether_wastes")) return 14.0D;
        if (b.contains("end_highlands") || b.contains("end_midlands") || b.contains("end_barrens") || b.contains("the_end")) return 22.0D;
        if (b.contains("deep_dark")) return 26.0D;
        if (b.contains("mushroom")) return 16.0D;
        if (b.contains("badlands") || b.contains("stony_peaks") || b.contains("jagged_peaks") || b.contains("frozen_peaks")) return 12.0D;
        if (b.contains("dripstone") || b.contains("lush_caves")) return 8.0D;
        if (b.contains("ocean") || b.contains("river") || b.contains("beach")) return -2.0D;
        return 0.0D;
    }

    public static double altitudeCosmicCpm(int y) {
        if (y > 64) {
            return Math.min(45.0D, (y - 64) * 0.18D);
        }
        if (y < 0) {
            return Math.min(20.0D, (-y) * 0.25D);
        }
        return 0.0D;
    }

    public static double blockOrMachineBaseCpm(String id, boolean active) {
        if (id == null || id.isBlank()) return 0.0D;
        return switch (id.toLowerCase(Locale.ROOT)) {
            case "earth_physical_sciences:cyclotron" -> active ? 320.0D : 45.0D;
            case "earth_physical_sciences:isotope_separator" -> active ? 160.0D : 25.0D;
            case "earth_physical_sciences:wafer_fab" -> active ? 48.0D : 8.0D;
            case "earth_physical_sciences:vacuum_furnace",
                 "earth_physical_sciences:zone_refiner" -> active ? 24.0D : 4.0D;
            case "earth_physical_sciences:electromagnet" -> active ? 18.0D : 3.0D;
            case "minecraft:end_portal_frame", "minecraft:respawn_anchor" -> 70.0D;
            case "minecraft:beacon" -> 65.0D;
            case "minecraft:ancient_debris" -> 55.0D;
            case "minecraft:sculk_catalyst", "minecraft:sculk_shrieker" -> 40.0D;
            case "minecraft:crying_obsidian" -> 30.0D;
            case "minecraft:shroomlight" -> 18.0D;
            case "minecraft:amethyst_cluster", "minecraft:budding_amethyst" -> 16.0D;
            case "minecraft:magma_block" -> 14.0D;
            case "minecraft:redstone_ore", "minecraft:deepslate_redstone_ore" -> 12.0D;
            case "minecraft:nether_quartz_ore" -> 10.0D;
            default -> 0.0D;
        };
    }

    public static double itemBaseCpm(String id) {
        if (id == null || id.isBlank()) return 0.0D;
        return switch (id.toLowerCase(Locale.ROOT)) {
            case "minecraft:nether_star" -> 260.0D;
            case "earth_physical_sciences:tritium" -> 240.0D;
            case "earth_physical_sciences:quantum_core" -> 180.0D;
            case "earth_physical_sciences:xray_tube" -> 95.0D;
            case "earth_physical_sciences:photonic_core" -> 65.0D;
            case "minecraft:echo_shard" -> 50.0D;
            case "earth_physical_sciences:deuterium" -> 45.0D;
            case "earth_physical_sciences:rubidium_salt" -> 32.0D;
            case "minecraft:ender_eye", "minecraft:ender_pearl" -> 18.0D;
            case "earth_physical_sciences:superconductor_coil" -> 15.0D;
            default -> 0.0D;
        };
    }

    public static HazardBand classifyBand(int cpm) {
        if (cpm >= 300) return HazardBand.CRITICAL;
        if (cpm >= 100) return HazardBand.HIGH;
        if (cpm >= 25) return HazardBand.ELEVATED;
        return HazardBand.QUIET;
    }

    public static RadiationReading evaluate(
            String dimensionId,
            String biomeId,
            int playerY,
            List<SourceSample> nearbySources,
            List<ItemSample> carriedItems
    ) {
        double dimBase = dimensionBaselineCpm(dimensionId);
        double biomeDelta = biomeDeltaCpm(biomeId);
        double altCpm = altitudeCosmicCpm(playerY);
        double envTotal = Math.max(4.0D, dimBase + biomeDelta + altCpm);

        double nearbyTotal = 0.0D;
        double machineContrib = 0.0D;
        double blockContrib = 0.0D;
        double maxSingleNearby = 0.0D;
        String hottestId = "";
        if (nearbySources != null) {
            for (SourceSample s : nearbySources) {
                double base = blockOrMachineBaseCpm(s.id(), s.active());
                if (base <= 0.0D) continue;
                double distSq = Math.max(0.0D, s.distSq());
                double attenuated = base / (1.0D + 0.35D * distSq);
                nearbyTotal += attenuated;
                if (s.machine()) machineContrib += attenuated;
                else blockContrib += attenuated;
                if (attenuated > maxSingleNearby) {
                    maxSingleNearby = attenuated;
                    hottestId = s.id();
                }
            }
        }

        double cargoTotal = 0.0D;
        if (carriedItems != null) {
            for (ItemSample item : carriedItems) {
                if (item.count() <= 0) continue;
                double base = itemBaseCpm(item.id());
                if (base <= 0.0D) continue;
                double countFactor = 1.0D + Math.min(2.0D, 0.25D * Math.max(0, item.count() - 1));
                double handFactor = item.held() ? 2.0D : 1.0D;
                cargoTotal += base * countFactor * handFactor;
            }
        }

        int envInt = (int) Math.round(envTotal);
        int nearbyInt = (int) Math.round(nearbyTotal);
        int cargoInt = (int) Math.round(cargoTotal);
        int totalCpm = Math.max(4, envInt + nearbyInt + cargoInt);
        double uSv = Math.round(totalCpm * CPM_TO_USV_PER_HOUR * 100.0D) / 100.0D;

        String dominant;
        if (cargoTotal >= nearbyTotal && cargoTotal >= envTotal && cargoTotal >= 12.0D) {
            dominant = "cargo";
        } else if (nearbyTotal >= envTotal && nearbyTotal >= 12.0D) {
            dominant = machineContrib >= blockContrib ? "machine" : "block";
        } else if (altCpm >= 12.0D) {
            dominant = playerY > 64 ? "cosmic" : "radon";
        } else {
            dominant = "background";
        }

        return new RadiationReading(
                totalCpm,
                uSv,
                classifyBand(totalCpm),
                dominant,
                hottestId,
                envInt,
                nearbyInt,
                cargoInt
        );
    }
}
