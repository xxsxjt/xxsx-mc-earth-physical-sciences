package com.xxsx.earth.physics;

import com.xxsx.earth.core.api.v1.EarthCoreApi;
import com.xxsx.earth.core.compat.ThirdPartyCompatSpec;
import com.xxsx.earth.core.energy.ContextualEnergyInteraction;
import com.xxsx.earth.core.energy.EnergyConservationPolicy;
import com.xxsx.earth.core.energy.EnergyDomain;
import com.xxsx.earth.core.energy.EnergyRegistry;
import com.xxsx.earth.core.energy.EnergyTypeSpec;
import com.xxsx.earth.core.energy.VanillaAnomalySpec;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Registers thermodynamic steam enthalpy, Carnot-bounded steam turbine conversion,
 * Faraday electromagnetic dynamo induction, vanilla anomaly physical catalog queries,
 * and opt-in third-party tech ecosystem soft-compat profiles (Create / GregTech)
 * via {@code earth_core v0.7.1+}.
 */
public final class PhysicsEnergyBridge {
    public static final String STEAM_ENTHALPY_ID = "earth_physical_sciences:steam_enthalpy";
    public static final String STEAM_TURBINE_WORK_ID = "earth_physical_sciences:steam_turbine_work";
    public static final String DYNAMO_INDUCTION_ID = "earth_physical_sciences:faraday_dynamo_induction";
    public static final String COMPAT_CREATE_KINETICS_ID = "earth_physical_sciences:compat_create_kinetics";
    public static final String COMPAT_GREGTECH_VOLTAGE_ID = "earth_physical_sciences:compat_gregtech_voltage";
    public static final String COMPAT_AE2_NETWORK_ID = "earth_physical_sciences:compat_ae2_network";
    public static final String COMPAT_REFINED_STORAGE_ID = "earth_physical_sciences:compat_refined_storage";

    private static final AtomicBoolean REGISTERED = new AtomicBoolean(false);

    private PhysicsEnergyBridge() {}

    public static void register() {
        if (!REGISTERED.compareAndSet(false, true)) {
            return;
        }
        EarthCoreApi.energies().registerType(new EnergyTypeSpec(
                STEAM_ENTHALPY_ID,
                EnergyDomain.THERMAL,
                "J(steam)",
                EnergyConservationPolicy.DISSIPATIVE,
                0xCFD8DC,
                "energy.earth_physical_sciences.steam_enthalpy",
                Set.of("physical", "thermal", "pressurized_steam")
        ));

        EarthCoreApi.energyInteractions().register(new ContextualEnergyInteraction(
                STEAM_TURBINE_WORK_ID,
                EnergyRegistry.THERMAL_HEAT_ID,
                EnergyRegistry.MECHANICAL_WORK_ID,
                "steam_turbine",
                "energy_interaction.earth_physical_sciences.steam_turbine",
                (consumed, ctx) -> {
                    double tHot = Math.max(373.0D, ctx.ambientTemperatureK());
                    double tCold = Math.max(273.0D, ctx.parameterOrDefault("condenser_temp_k", 300.0D));
                    double carnot = Math.max(0.0D, Math.min(0.65D, 1.0D - (tCold / tHot)));
                    return Math.max(0L, Math.round(consumed * carnot * ctx.couplingEfficiency()));
                }
        ));

        EarthCoreApi.energyInteractions().register(new ContextualEnergyInteraction(
                DYNAMO_INDUCTION_ID,
                EnergyRegistry.MECHANICAL_WORK_ID,
                EnergyRegistry.ELECTRICAL_CHARGE_ID,
                "copper_dynamo_rotor",
                "energy_interaction.earth_physical_sciences.faraday_dynamo",
                (consumed, ctx) -> Math.max(0L, Math.round(consumed * 0.90D * ctx.couplingEfficiency()))
        ));

        // Opt-in third-party tech ecosystem soft-compat profiles (zero hard dependencies)
        EarthCoreApi.thirdPartyCompat().register(new ThirdPartyCompatSpec(
                COMPAT_CREATE_KINETICS_ID,
                "create",
                "earth_physical_sciences",
                "mechanical",
                "compat.earth_physical_sciences.create_kinetics",
                Set.of("rotational_stress_units", "mechanical_work_bridge", "boiler_steam_coupling")
        ));
        EarthCoreApi.thirdPartyCompat().register(new ThirdPartyCompatSpec(
                COMPAT_GREGTECH_VOLTAGE_ID,
                "gregtech",
                "earth_physical_sciences",
                "electrical",
                "compat.earth_physical_sciences.gregtech_voltage",
                Set.of("eu_voltage_tier_mapping", "amperage_conservation", "cable_loss_bridge")
        ));
        EarthCoreApi.thirdPartyCompat().register(new ThirdPartyCompatSpec(
                COMPAT_AE2_NETWORK_ID,
                "ae2",
                "earth_physical_sciences",
                "electrical",
                "compat.earth_physical_sciences.ae2_network",
                Set.of("ae_grid_energy_bridge", "silicon_wafer_interchange", "quartz_harmonic_clock")
        ));
        EarthCoreApi.thirdPartyCompat().register(new ThirdPartyCompatSpec(
                COMPAT_REFINED_STORAGE_ID,
                "refinedstorage",
                "earth_physical_sciences",
                "electrical",
                "compat.earth_physical_sciences.refined_storage",
                Set.of("rs_controller_power_bridge", "quartz_enriched_alloy_interchange")
        ));
    }

    /**
     * Looks up a Vanilla Minecraft persistent/anomalous energy source (campfire, soul campfire,
     * magma block, netherrack fire, redstone torch) from {@code earth_core}'s open catalog.
     */
    public static Optional<VanillaAnomalySpec> queryVanillaAnomaly(String blockId) {
        return EarthCoreApi.vanillaAnomalies().findByBlockId(blockId);
    }

    /**
     * Returns nominal thermal output per second for a recognized vanilla heat anomaly block, or 0.0.
     */
    public static double nominalThermalOutputForBlock(String blockId) {
        return queryVanillaAnomaly(blockId)
                .filter(spec -> EnergyRegistry.THERMAL_HEAT_ID.equals(spec.manifestedEnergyTypeId()))
                .map(VanillaAnomalySpec::nominalOutputPerSecond)
                .orElse(0.0D);
    }
}
