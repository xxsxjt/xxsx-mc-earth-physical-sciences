package com.xxsx.earth.physics;

import java.util.List;
import java.util.Optional;

/**
 * Pure-Java catalog of dedicated laboratory machine recipes for Earth: Physical Sciences.
 * Zero overlap with 3x3 crafting table recipes (§7.2); shared by BlockEntity ticking and optional JEI plugin (§7.3).
 */
public final class PhysicalMachineRecipeCatalog {

    private PhysicalMachineRecipeCatalog() {}

    public enum MachineCategory {
        VACUUM_FURNACE("vacuum_furnace", "jei.earth_physical_sciences.category.vacuum_furnace"),
        CRYOCOOLER("cryocooler", "jei.earth_physical_sciences.category.cryocooler"),
        ZONE_REFINER("zone_refiner", "jei.earth_physical_sciences.category.zone_refiner"),
        WAFER_FAB("wafer_fab", "jei.earth_physical_sciences.category.wafer_fab"),
        ISOTOPE_SEPARATOR("isotope_separator", "jei.earth_physical_sciences.category.isotope_separator"),
        CYCLOTRON("cyclotron", "jei.earth_physical_sciences.category.cyclotron");

        private final String machineKind;
        private final String jeiCategoryKey;

        MachineCategory(String machineKind, String jeiCategoryKey) {
            this.machineKind = machineKind;
            this.jeiCategoryKey = jeiCategoryKey;
        }

        public String machineKind() { return machineKind; }
        public String jeiCategoryKey() { return jeiCategoryKey; }

        public static Optional<MachineCategory> byKind(String kind) {
            for (MachineCategory c : values()) {
                if (c.machineKind.equals(kind)) return Optional.of(c);
            }
            return Optional.empty();
        }
    }

    public record IngredientSlot(String itemId, int count) {}

    public record MachineRecipe(
            String id,
            MachineCategory category,
            List<IngredientSlot> inputs,
            String outputId,
            int outputCount,
            int ticks,
            int energyPerTick,
            boolean requiresVacuum
    ) {}

    private static final List<MachineRecipe> RECIPES = List.of(
            // --- Vacuum Furnace (sintering & vacuum glasswork) ---
            new MachineRecipe("vf_carbon_fiber", MachineCategory.VACUUM_FURNACE,
                    List.of(new IngredientSlot("minecraft:coal", 2), new IngredientSlot("minecraft:clay_ball", 1)),
                    "earth_physical_sciences:carbon_fiber", 2, 200, 20, true),
            new MachineRecipe("vf_carbon_composite", MachineCategory.VACUUM_FURNACE,
                    List.of(new IngredientSlot("earth_physical_sciences:carbon_fiber", 2), new IngredientSlot("minecraft:slime_ball", 1)),
                    "earth_physical_sciences:carbon_composite", 1, 220, 25, true),
            new MachineRecipe("vf_heat_shield_tile", MachineCategory.VACUUM_FURNACE,
                    List.of(new IngredientSlot("earth_physical_sciences:carbon_composite", 2), new IngredientSlot("minecraft:quartz", 2)),
                    "earth_physical_sciences:heat_shield_tile", 2, 240, 30, true),
            new MachineRecipe("vf_dewar_flask", MachineCategory.VACUUM_FURNACE,
                    List.of(new IngredientSlot("minecraft:iron_ingot", 2), new IngredientSlot("minecraft:glass", 2)),
                    "earth_physical_sciences:dewar_flask", 1, 160, 15, true),
            new MachineRecipe("vf_vacuum_tube", MachineCategory.VACUUM_FURNACE,
                    List.of(new IngredientSlot("minecraft:glass", 2), new IngredientSlot("minecraft:copper_ingot", 2), new IngredientSlot("minecraft:iron_ingot", 1)),
                    "earth_physical_sciences:vacuum_tube", 2, 180, 20, true),
            new MachineRecipe("vf_xray_tube", MachineCategory.VACUUM_FURNACE,
                    List.of(new IngredientSlot("earth_physical_sciences:vacuum_tube", 1), new IngredientSlot("minecraft:gold_ingot", 2)),
                    "earth_physical_sciences:xray_tube", 1, 220, 30, true),
            new MachineRecipe("vf_superconductor_coil", MachineCategory.VACUUM_FURNACE,
                    List.of(new IngredientSlot("earth_physical_sciences:ybco_precursor", 2), new IngredientSlot("earth_physical_sciences:silver_sheath", 2)),
                    "earth_physical_sciences:superconductor_coil", 1, 260, 45, true),

            // --- Cryocooler (cryogenic liquefaction into Dewar Flasks) ---
            new MachineRecipe("cryo_liquid_nitrogen", MachineCategory.CRYOCOOLER,
                    List.of(new IngredientSlot("earth_physical_sciences:dewar_flask", 1), new IngredientSlot("minecraft:ice", 2)),
                    "earth_physical_sciences:liquid_nitrogen", 1, 200, 35, false),
            new MachineRecipe("cryo_liquid_oxygen", MachineCategory.CRYOCOOLER,
                    List.of(new IngredientSlot("earth_physical_sciences:dewar_flask", 1), new IngredientSlot("minecraft:packed_ice", 2)),
                    "earth_physical_sciences:liquid_oxygen", 1, 220, 40, false),
            new MachineRecipe("cryo_liquid_hydrogen", MachineCategory.CRYOCOOLER,
                    List.of(new IngredientSlot("earth_physical_sciences:dewar_flask", 1), new IngredientSlot("minecraft:snow_block", 2)),
                    "earth_physical_sciences:liquid_hydrogen", 1, 240, 50, false),
            new MachineRecipe("cryo_liquid_helium", MachineCategory.CRYOCOOLER,
                    List.of(new IngredientSlot("earth_physical_sciences:dewar_flask", 1), new IngredientSlot("earth_physical_sciences:helium_gas", 1)),
                    "earth_physical_sciences:liquid_helium", 1, 260, 60, false),

            // --- Zone Refiner (semiconductor boule & germanium purification) ---
            new MachineRecipe("zr_patterned_wafer", MachineCategory.ZONE_REFINER,
                    List.of(new IngredientSlot("minecraft:quartz", 2)),
                    "earth_physical_sciences:patterned_wafer", 1, 240, 40, false),
            new MachineRecipe("zr_germanium", MachineCategory.ZONE_REFINER,
                    List.of(new IngredientSlot("minecraft:deepslate", 2), new IngredientSlot("minecraft:quartz", 1)),
                    "earth_physical_sciences:germanium", 1, 240, 40, false),

            // --- Wafer Fab (photolithography, semiconductors & photonics) ---
            new MachineRecipe("wf_die", MachineCategory.WAFER_FAB,
                    List.of(new IngredientSlot("earth_physical_sciences:patterned_wafer", 1),
                            new IngredientSlot("earth_physical_sciences:photoresist", 1),
                            new IngredientSlot("earth_physical_sciences:etchant", 1)),
                    "earth_physical_sciences:die", 2, 220, 50, false),
            new MachineRecipe("wf_transistor", MachineCategory.WAFER_FAB,
                    List.of(new IngredientSlot("earth_physical_sciences:germanium", 1),
                            new IngredientSlot("earth_physical_sciences:dopant_n", 1),
                            new IngredientSlot("earth_physical_sciences:dopant_p", 1)),
                    "earth_physical_sciences:transistor", 2, 180, 35, false),
            new MachineRecipe("wf_laser_diode", MachineCategory.WAFER_FAB,
                    List.of(new IngredientSlot("earth_physical_sciences:die", 1),
                            new IngredientSlot("earth_physical_sciences:ground_lens", 1)),
                    "earth_physical_sciences:laser_diode", 2, 200, 45, false),
            new MachineRecipe("wf_solar_cell", MachineCategory.WAFER_FAB,
                    List.of(new IngredientSlot("earth_physical_sciences:patterned_wafer", 1),
                            new IngredientSlot("minecraft:glass_pane", 2)),
                    "earth_physical_sciences:solar_cell", 2, 180, 30, false),
            new MachineRecipe("wf_photonic_waveguide", MachineCategory.WAFER_FAB,
                    List.of(new IngredientSlot("earth_physical_sciences:die", 1),
                            new IngredientSlot("earth_physical_sciences:laser_diode", 2)),
                    "earth_physical_sciences:photonic_waveguide", 1, 240, 60, false),
            new MachineRecipe("wf_photonic_core", MachineCategory.WAFER_FAB,
                    List.of(new IngredientSlot("earth_physical_sciences:photonic_waveguide", 2),
                            new IngredientSlot("earth_physical_sciences:integrated_circuit", 1)),
                    "earth_physical_sciences:photonic_core", 1, 280, 80, false),
            new MachineRecipe("wf_quantum_core", MachineCategory.WAFER_FAB,
                    List.of(new IngredientSlot("earth_physical_sciences:photonic_core", 1),
                            new IngredientSlot("earth_physical_sciences:liquid_helium", 1)),
                    "earth_physical_sciences:quantum_core", 1, 320, 100, false),

            // --- Isotope Separator (gas & isotope centrifugation) ---
            new MachineRecipe("iso_deuterium", MachineCategory.ISOTOPE_SEPARATOR,
                    List.of(new IngredientSlot("minecraft:ice", 4)),
                    "earth_physical_sciences:deuterium", 1, 240, 50, false),
            new MachineRecipe("iso_tritium", MachineCategory.ISOTOPE_SEPARATOR,
                    List.of(new IngredientSlot("earth_physical_sciences:deuterium", 2), new IngredientSlot("minecraft:clay_ball", 1)),
                    "earth_physical_sciences:tritium", 1, 280, 65, false),
            new MachineRecipe("iso_argon", MachineCategory.ISOTOPE_SEPARATOR,
                    List.of(new IngredientSlot("minecraft:gravel", 4)),
                    "earth_physical_sciences:argon", 1, 180, 30, false),
            new MachineRecipe("iso_helium_gas", MachineCategory.ISOTOPE_SEPARATOR,
                    List.of(new IngredientSlot("minecraft:sandstone", 4)),
                    "earth_physical_sciences:helium_gas", 1, 200, 35, false),
            new MachineRecipe("iso_rubidium_salt", MachineCategory.ISOTOPE_SEPARATOR,
                    List.of(new IngredientSlot("minecraft:amethyst_shard", 2), new IngredientSlot("minecraft:quartz", 2)),
                    "earth_physical_sciences:rubidium_salt", 1, 220, 40, false),

            // --- Cyclotron (high-energy exotic synthesis) ---
            new MachineRecipe("cyc_nano_feedstock", MachineCategory.CYCLOTRON,
                    List.of(new IngredientSlot("earth_physical_sciences:carbon_fiber", 2),
                            new IngredientSlot("earth_physical_sciences:germanium", 1)),
                    "earth_physical_sciences:nano_feedstock", 2, 240, 60, false),
            new MachineRecipe("cyc_metamaterial", MachineCategory.CYCLOTRON,
                    List.of(new IngredientSlot("earth_physical_sciences:superconductor_coil", 2),
                            new IngredientSlot("earth_physical_sciences:quantum_core", 1)),
                    "earth_physical_sciences:metamaterial", 1, 360, 120, false),
            new MachineRecipe("cyc_stellar_alloy", MachineCategory.CYCLOTRON,
                    List.of(new IngredientSlot("minecraft:netherite_scrap", 2),
                            new IngredientSlot("earth_physical_sciences:carbon_composite", 1)),
                    "earth_physical_sciences:stellar_alloy", 1, 360, 120, false)
    );

    public static List<MachineRecipe> all() {
        return RECIPES;
    }

    public static List<MachineRecipe> forCategory(MachineCategory category) {
        return RECIPES.stream().filter(r -> r.category() == category).toList();
    }

    public static List<MachineRecipe> forMachineKind(String kind) {
        return MachineCategory.byKind(kind).map(PhysicalMachineRecipeCatalog::forCategory).orElse(List.of());
    }
}
