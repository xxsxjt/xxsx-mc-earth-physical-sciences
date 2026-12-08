package com.xxsx.earth.physics.integration.jei;

import com.xxsx.earth.physics.EarthPhysicalSciences;
import com.xxsx.earth.physics.PhysicalMachineRecipeCatalog;
import com.xxsx.earth.physics.PhysicalMachineRecipeCatalog.MachineCategory;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

@JeiPlugin
public final class PhysicalSciencesJeiPlugin implements IModPlugin {

    @Override
    public Identifier getPluginUid() {
        return Identifier.fromNamespaceAndPath(EarthPhysicalSciences.MOD_ID, "jei_plugin");
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        var guiHelper = registration.getJeiHelpers().getGuiHelper();
        registration.addRecipeCategories(
                new PhysicalMachineJeiCategory(guiHelper, MachineCategory.VACUUM_FURNACE, EarthPhysicalSciences.VACUUM_FURNACE.get()),
                new PhysicalMachineJeiCategory(guiHelper, MachineCategory.CRYOCOOLER, EarthPhysicalSciences.CRYOCOOLER.get()),
                new PhysicalMachineJeiCategory(guiHelper, MachineCategory.ZONE_REFINER, EarthPhysicalSciences.ZONE_REFINER.get()),
                new PhysicalMachineJeiCategory(guiHelper, MachineCategory.WAFER_FAB, EarthPhysicalSciences.WAFER_FAB.get()),
                new PhysicalMachineJeiCategory(guiHelper, MachineCategory.ISOTOPE_SEPARATOR, EarthPhysicalSciences.ISOTOPE_SEPARATOR.get()),
                new PhysicalMachineJeiCategory(guiHelper, MachineCategory.CYCLOTRON, EarthPhysicalSciences.CYCLOTRON.get())
        );
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        for (MachineCategory cat : MachineCategory.values()) {
            registration.addRecipes(
                    PhysicalMachineJeiCategory.typeFor(cat),
                    PhysicalMachineRecipeCatalog.forCategory(cat)
            );
        }
        registration.addItemStackInfo(
                new ItemStack(EarthPhysicalSciences.VACUUM_FURNACE.get()),
                Component.translatable("jei.earth_physical_sciences.info.vacuum_furnace").withStyle(ChatFormatting.AQUA)
        );
        registration.addItemStackInfo(
                new ItemStack(EarthPhysicalSciences.CRYOCOOLER.get()),
                Component.translatable("jei.earth_physical_sciences.info.cryocooler").withStyle(ChatFormatting.AQUA)
        );
        registration.addItemStackInfo(
                new ItemStack(EarthPhysicalSciences.WAFER_FAB.get()),
                Component.translatable("jei.earth_physical_sciences.info.wafer_fab").withStyle(ChatFormatting.GOLD)
        );
        registration.addItemStackInfo(
                new ItemStack(EarthPhysicalSciences.CREW_CAPSULE.get()),
                Component.translatable("jei.earth_physical_sciences.info.crew_capsule").withStyle(ChatFormatting.YELLOW)
        );
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        registration.addCraftingStation(PhysicalMachineJeiCategory.VACUUM_FURNACE_TYPE, EarthPhysicalSciences.VACUUM_FURNACE.get());
        registration.addCraftingStation(PhysicalMachineJeiCategory.CRYOCOOLER_TYPE, EarthPhysicalSciences.CRYOCOOLER.get());
        registration.addCraftingStation(PhysicalMachineJeiCategory.ZONE_REFINER_TYPE, EarthPhysicalSciences.ZONE_REFINER.get());
        registration.addCraftingStation(PhysicalMachineJeiCategory.WAFER_FAB_TYPE, EarthPhysicalSciences.WAFER_FAB.get());
        registration.addCraftingStation(PhysicalMachineJeiCategory.ISOTOPE_SEPARATOR_TYPE, EarthPhysicalSciences.ISOTOPE_SEPARATOR.get());
        registration.addCraftingStation(PhysicalMachineJeiCategory.CYCLOTRON_TYPE, EarthPhysicalSciences.CYCLOTRON.get());
    }
}
