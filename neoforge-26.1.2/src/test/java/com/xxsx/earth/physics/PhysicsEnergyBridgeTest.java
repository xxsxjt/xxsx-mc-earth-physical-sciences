package com.xxsx.earth.physics;

import com.xxsx.earth.core.api.v1.EarthCoreApi;
import com.xxsx.earth.core.energy.EnergyInteractionContext;
import com.xxsx.earth.core.energy.EnergyRegistry;
import com.xxsx.earth.core.energy.EnergyTransferResult;
import com.xxsx.earth.core.energy.SimpleEnergyStorage;
import com.xxsx.earth.physics.client.EarthPhysicalSciencesClient;
import java.util.Map;
import java.util.Set;
import org.anti_ad.mc.ipn.api.IPNPlayerSideOnly;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PhysicsEnergyBridgeTest {
    @Test
    void thermalToMechanicalToElectricalRequiresMultiStagePhysicalChain() {
        PhysicsEnergyBridge.register();

        SimpleEnergyStorage boiler = new SimpleEnergyStorage(EnergyRegistry.THERMAL_HEAT_ID, 1000, 1000, 1000, 1000);
        SimpleEnergyStorage shaft = new SimpleEnergyStorage(EnergyRegistry.MECHANICAL_WORK_ID, 1000, 1000, 1000, 0);
        SimpleEnergyStorage grid = new SimpleEnergyStorage(EnergyRegistry.ELECTRICAL_CHARGE_ID, 1000, 1000, 1000, 0);

        // Stage 1: Heat -> Mechanical via Carnot-limited Steam Turbine (T_hot=600K, T_cold=300K => carnot=0.5)
        EnergyInteractionContext turbine = new EnergyInteractionContext(
                "steam_turbine", 600.0D, 0.80D, Set.of(), Map.of("condenser_temp_k", 300.0D));
        EnergyTransferResult stage1 = EarthCoreApi.energyTransfer().interactContextually(boiler, shaft, 500, turbine, false);
        assertTrue(stage1.allowed());
        assertEquals(200, stage1.targetInserted());

        // Stage 2: Mechanical -> Electrical via Copper Dynamo Rotor (eff=0.9 * 1.0 = 0.9)
        EnergyTransferResult stage2 = EarthCoreApi.energyTransfer().interactContextually(
                shaft, grid, 200, EnergyInteractionContext.simple("copper_dynamo_rotor", 1.0D), false);
        assertTrue(stage2.allowed());
        assertEquals(180, stage2.targetInserted());
    }

    @Test
    void queriesVanillaAnomaliesAndRegistersCreateAndGregTechCompat() {
        PhysicsEnergyBridge.register();

        assertTrue(PhysicsEnergyBridge.nominalThermalOutputForBlock("minecraft:campfire") >= 100.0D);
        assertTrue(PhysicsEnergyBridge.nominalThermalOutputForBlock("minecraft:magma_block") >= 200.0D);
        assertEquals(0.0D, PhysicsEnergyBridge.nominalThermalOutputForBlock("minecraft:redstone_torch"), 1e-6);
        assertTrue(PhysicsEnergyBridge.queryVanillaAnomaly("minecraft:redstone_torch").isPresent());

        assertTrue(EarthCoreApi.thirdPartyCompat().find(PhysicsEnergyBridge.COMPAT_CREATE_KINETICS_ID).isPresent());
        assertTrue(EarthCoreApi.thirdPartyCompat().find(PhysicsEnergyBridge.COMPAT_GREGTECH_VOLTAGE_ID).isPresent());
        assertFalse(EarthCoreApi.thirdPartyCompat().findByTargetMod("create").isEmpty());
        assertFalse(EarthCoreApi.thirdPartyCompat().findByTargetMod("gregtech").isEmpty());
        assertTrue(EarthCoreApi.thirdPartyCompat().find(PhysicsEnergyBridge.COMPAT_AE2_NETWORK_ID).isPresent());
        assertTrue(EarthCoreApi.thirdPartyCompat().find(PhysicsEnergyBridge.COMPAT_REFINED_STORAGE_ID).isPresent());
        assertFalse(EarthCoreApi.thirdPartyCompat().findByTargetMod("ae2").isEmpty());
        assertFalse(EarthCoreApi.thirdPartyCompat().findByTargetMod("refinedstorage").isEmpty());
    }

    @Test
    void machineMenuAndScreenCarryCompileOnlyIpnPlayerSideOnly() {
        assertTrue(PhysicalMenus.PhysicalMachineMenu.class.isAnnotationPresent(IPNPlayerSideOnly.class));
        assertTrue(EarthPhysicalSciencesClient.PhysicalMachineScreen.class.isAnnotationPresent(IPNPlayerSideOnly.class));
    }
}
