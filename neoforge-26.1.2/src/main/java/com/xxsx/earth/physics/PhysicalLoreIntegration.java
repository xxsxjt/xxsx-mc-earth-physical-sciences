package com.xxsx.earth.physics;

import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.fml.ModList;

public final class PhysicalLoreIntegration {
    public static final Identifier K_PHY_00 = node("phy/physics_basics");
    public static final Identifier K_PHY_01 = node("phy/classical_mechanics");
    public static final Identifier K_PHY_02 = node("phy/acoustics");
    public static final Identifier K_PHY_03 = node("phy/optics");
    public static final Identifier K_PHY_04 = node("phy/electromagnetism");
    public static final Identifier K_PHY_05 = node("phy/quantum_mechanics");
    public static final Identifier K_PHY_06 = node("phy/vacuum_technology");
    public static final Identifier K_PHY_07 = node("phy/xray_physics");
    public static final Identifier K_PHY_08 = node("phy/nuclear_physics");
    public static final Identifier K_PHY_09 = node("phy/condensed_matter");
    public static final Identifier K_PHY_10 = node("phy/cryogenics");
    public static final Identifier K_PHY_11 = node("phy/superconductivity");
    public static final Identifier K_PHY_12 = node("phy/plasma_physics");
    public static final Identifier K_PHY_13 = node("phy/lasers");
    public static final Identifier K_PHY_14 = node("phy/particle_acceleration");
    public static final Identifier K_PHY_15 = node("phy/high_energy_batteries");
    public static final Identifier K_PHY_16 = node("phy/controlled_fusion");
    public static final Identifier K_PHY_17 = node("phy/relativity");
    public static final Identifier K_PHY_18 = node("phy/precision_metrology");
    public static final Identifier K_PHY_19 = node("phy/physics_mastery");

    public static final Identifier K_CMP_00 = node("cmp/electronics_basics");
    public static final Identifier K_CMP_01 = node("cmp/circuit_theory");
    public static final Identifier K_CMP_02 = node("cmp/vacuum_electronics");
    public static final Identifier K_CMP_03 = node("cmp/semiconductor_physics");
    public static final Identifier K_CMP_04 = node("cmp/transistors");
    public static final Identifier K_CMP_05 = node("cmp/integrated_circuits");
    public static final Identifier K_CMP_06 = node("cmp/silicon_refining");
    public static final Identifier K_CMP_07 = node("cmp/digital_computing");
    public static final Identifier K_CMP_08 = node("cmp/software");
    public static final Identifier K_CMP_09 = node("cmp/radio_communication");
    public static final Identifier K_CMP_10 = node("cmp/radar_and_sensing");
    public static final Identifier K_CMP_11 = node("cmp/photonic_computing");
    public static final Identifier K_CMP_12 = node("cmp/quantum_computing");
    public static final Identifier K_CMP_13 = node("cmp/artificial_intelligence");
    public static final Identifier K_CMP_14 = node("cmp/automation_networks");
    public static final Identifier K_CMP_15 = node("cmp/computing_mastery");

    public static final Identifier K_AST_00 = node("ast/astronomy_basics");
    public static final Identifier K_AST_01 = node("ast/positional_astronomy");
    public static final Identifier K_AST_02 = node("ast/telescopic_astronomy");
    public static final Identifier K_AST_03 = node("ast/celestial_mechanics");
    public static final Identifier K_AST_04 = node("ast/astrophysics");
    public static final Identifier K_AST_05 = node("ast/rocket_propulsion");
    public static final Identifier K_AST_06 = node("ast/thermal_protection");
    public static final Identifier K_AST_07 = node("ast/spacecraft_structures");
    public static final Identifier K_AST_08 = node("ast/launch_operations");
    public static final Identifier K_AST_09 = node("ast/satellites");
    public static final Identifier K_AST_10 = node("ast/life_support");
    public static final Identifier K_AST_11 = node("ast/space_station");
    public static final Identifier K_AST_12 = node("ast/orbital_mechanics");
    public static final Identifier K_AST_13 = node("ast/deep_space_exploration");
    public static final Identifier K_AST_14 = node("ast/astronautics_mastery");

    public static final Identifier K_FUT_01 = node("fut/axiom_primer");
    public static final Identifier K_FUT_02 = node("fut/nanofabrication");
    public static final Identifier K_FUT_03 = node("fut/metamaterials");
    public static final Identifier K_FUT_04 = node("fut/antimatter_containment");
    public static final Identifier K_FUT_05 = node("fut/antimatter_energy");
    public static final Identifier K_FUT_06 = node("fut/warp_theory");
    public static final Identifier K_FUT_07 = node("fut/warp_drive");
    public static final Identifier K_FUT_08 = node("fut/interstellar_materials");
    public static final Identifier K_FUT_09 = node("fut/megastructures");
    public static final Identifier K_FUT_10 = node("fut/machine_society");
    public static final Identifier K_FUT_11 = node("fut/future_mastery");

    public interface LoreHooks {
        boolean knows(ServerPlayer sp, Identifier nodeId);
        boolean canRead(ServerPlayer sp, Identifier contentId);
        boolean isMachineLocked(BlockEntity be, Block block);
        void setMachineOwner(BlockEntity be, ServerPlayer sp);
        ItemStack makeResearchNote(Identifier nodeId, String author);
    }

    private static final String COMPAT_CLASS = "com.xxsx.earth.physics.compat.PhysicalLoreCompat";
    private static volatile Boolean testOverrideLoreLoaded;
    private static volatile boolean initialized;
    private static volatile LoreHooks hooks;

    private PhysicalLoreIntegration() {}

    public static Identifier node(String path) {
        return Identifier.fromNamespaceAndPath(EarthPhysicalSciences.MOD_ID, path);
    }

    static void setTestLoreLoadedOverride(Boolean override) {
        testOverrideLoreLoaded = override;
        initialized = false;
        hooks = null;
    }

    public static boolean isLoreLoaded() {
        Boolean ov = testOverrideLoreLoaded;
        if (ov != null) return ov;
        try {
            ModList list = ModList.get();
            if (list != null) {
                return list.isLoaded("earth_lore");
            }
        } catch (Throwable ignored) {
        }
        try {
            Class.forName("com.xxsx.earth.lore.api.LoreApi", false, PhysicalLoreIntegration.class.getClassLoader());
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static LoreHooks resolveHooks() {
        if (!isLoreLoaded()) {
            return null;
        }
        if (!initialized) {
            synchronized (PhysicalLoreIntegration.class) {
                if (!initialized) {
                    try {
                        Class<?> cls = Class.forName(COMPAT_CLASS, true, PhysicalLoreIntegration.class.getClassLoader());
                        hooks = (LoreHooks) cls.getDeclaredConstructor().newInstance();
                    } catch (Throwable ignored) {
                        hooks = null;
                    }
                    initialized = true;
                }
            }
        }
        return hooks;
    }

    /** When earth_lore is absent, all physics nodes are unlocked by default. */
    public static boolean hasNode(Player player, Identifier nodeId) {
        LoreHooks h = resolveHooks();
        if (h == null) return true;
        if (player instanceof ServerPlayer sp) {
            return h.knows(sp, nodeId);
        }
        return false;
    }

    /** When earth_lore is absent, content reading is unlocked by default. */
    public static boolean canRead(Player player, Identifier contentId) {
        LoreHooks h = resolveHooks();
        if (h == null) return true;
        if (player instanceof ServerPlayer sp) {
            return h.canRead(sp, contentId);
        }
        return false;
    }

    /** When earth_lore is absent, machines are never lore-locked. */
    public static boolean isMachineLocked(BlockEntity be, Block block) {
        LoreHooks h = resolveHooks();
        if (h == null || be == null || block == null) return false;
        return h.isMachineLocked(be, block);
    }

    /** No-op when earth_lore is absent. */
    public static void setMachineOwner(BlockEntity be, ServerPlayer sp) {
        LoreHooks h = resolveHooks();
        if (h == null || be == null || sp == null) return;
        h.setMachineOwner(be, sp);
    }

    /** Returns ItemStack.EMPTY when earth_lore is absent so villager trades degrade cleanly. */
    public static ItemStack makeResearchNote(Identifier nodeId, String author) {
        LoreHooks h = resolveHooks();
        if (h == null) return ItemStack.EMPTY;
        return h.makeResearchNote(nodeId, author);
    }
}
