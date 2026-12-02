package com.xxsx.earth.physics;

import com.xxsx.earth.core.api.v1.EarthCoreApi;
import com.xxsx.earth.core.energy.ContextualEnergyInteraction;
import com.xxsx.earth.core.energy.EnergyConservationPolicy;
import com.xxsx.earth.core.energy.EnergyDomain;
import com.xxsx.earth.core.energy.EnergyRegistry;
import com.xxsx.earth.core.energy.EnergyTypeSpec;

import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Registers thermodynamic steam enthalpy, Carnot-bounded steam turbine conversion, and
 * Faraday electromagnetic dynamo induction via {@code earth_core v0.7.0}.
 */
public final class PhysicsEnergyBridge {

    public static final String STEAM_ENTHALPY_ID = "earth_physical_sciences:steam_enthalpy";
    public static final String STEAM_TURBINE_WORK_ID = "earth_physical_sciences:steam_turbine_work";
    public static final String DYNAMO_INDUCTION_ID = "earth_physical_sciences:faraday_dynamo_induction";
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
    }
}
