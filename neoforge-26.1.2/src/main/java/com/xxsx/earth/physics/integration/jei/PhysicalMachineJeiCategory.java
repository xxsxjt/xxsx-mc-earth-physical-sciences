package com.xxsx.earth.physics.integration.jei;

import com.xxsx.earth.physics.EarthPhysicalSciences;
import com.xxsx.earth.physics.PhysicalBlockEntities;
import com.xxsx.earth.physics.PhysicalMachineRecipeCatalog.IngredientSlot;
import com.xxsx.earth.physics.PhysicalMachineRecipeCatalog.MachineCategory;
import com.xxsx.earth.physics.PhysicalMachineRecipeCatalog.MachineRecipe;
import java.util.List;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.drawable.IDrawableStatic;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.recipe.types.IRecipeType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;

public final class PhysicalMachineJeiCategory implements IRecipeCategory<MachineRecipe> {
    public static final IRecipeType<MachineRecipe> VACUUM_FURNACE_TYPE =
            IRecipeType.create(EarthPhysicalSciences.MOD_ID, "vacuum_furnace", MachineRecipe.class);
    public static final IRecipeType<MachineRecipe> CRYOCOOLER_TYPE =
            IRecipeType.create(EarthPhysicalSciences.MOD_ID, "cryocooler", MachineRecipe.class);
    public static final IRecipeType<MachineRecipe> ZONE_REFINER_TYPE =
            IRecipeType.create(EarthPhysicalSciences.MOD_ID, "zone_refiner", MachineRecipe.class);
    public static final IRecipeType<MachineRecipe> WAFER_FAB_TYPE =
            IRecipeType.create(EarthPhysicalSciences.MOD_ID, "wafer_fab", MachineRecipe.class);
    public static final IRecipeType<MachineRecipe> ISOTOPE_SEPARATOR_TYPE =
            IRecipeType.create(EarthPhysicalSciences.MOD_ID, "isotope_separator", MachineRecipe.class);
    public static final IRecipeType<MachineRecipe> CYCLOTRON_TYPE =
            IRecipeType.create(EarthPhysicalSciences.MOD_ID, "cyclotron", MachineRecipe.class);

    private final MachineCategory category;
    private final IRecipeType<MachineRecipe> recipeType;
    private final IDrawableStatic background;
    private final IDrawable icon;
    private final ItemStack stationStack;

    public PhysicalMachineJeiCategory(IGuiHelper guiHelper, MachineCategory category, ItemLike stationBlock) {
        this.category = category;
        this.recipeType = typeFor(category);
        this.background = guiHelper.createBlankDrawable(172, 64);
        this.icon = guiHelper.createDrawableItemLike(stationBlock);
        this.stationStack = new ItemStack(stationBlock);
    }

    public static IRecipeType<MachineRecipe> typeFor(MachineCategory category) {
        return switch (category) {
            case VACUUM_FURNACE -> VACUUM_FURNACE_TYPE;
            case CRYOCOOLER -> CRYOCOOLER_TYPE;
            case ZONE_REFINER -> ZONE_REFINER_TYPE;
            case WAFER_FAB -> WAFER_FAB_TYPE;
            case ISOTOPE_SEPARATOR -> ISOTOPE_SEPARATOR_TYPE;
            case CYCLOTRON -> CYCLOTRON_TYPE;
        };
    }

    @Override public IRecipeType<MachineRecipe> getRecipeType() { return recipeType; }
    @Override public Component getTitle() { return Component.translatable(category.jeiCategoryKey()); }
    @Override public int getWidth() { return background.getWidth(); }
    @Override public int getHeight() { return background.getHeight(); }
    @Override public IDrawable getIcon() { return icon; }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, MachineRecipe recipe, IFocusGroup focuses) {
        List<IngredientSlot> inputs = recipe.inputs();
        for (int i = 0; i < Math.min(3, inputs.size()); i++) {
            IngredientSlot ing = inputs.get(i);
            builder.addSlot(RecipeIngredientRole.INPUT, 6 + i * 22, 18)
                    .add(PhysicalBlockEntities.stackForId(ing.itemId(), ing.count()))
                    .setStandardSlotBackground();
        }
        builder.addSlot(RecipeIngredientRole.CRAFTING_STATION, 82, 18)
                .add(stationStack)
                .setStandardSlotBackground();
        builder.addSlot(RecipeIngredientRole.OUTPUT, 134, 18)
                .add(PhysicalBlockEntities.stackForId(recipe.outputId(), recipe.outputCount()))
                .setOutputSlotBackground();
    }

    @Override
    public void draw(MachineRecipe recipe, IRecipeSlotsView slots, GuiGraphicsExtractor g, double mouseX, double mouseY) {
        var font = Minecraft.getInstance().font;
        String title = Component.translatable(category.jeiCategoryKey()).getString();
        if (font.width(title) > 164) title = font.plainSubstrByWidth(title, 160) + "...";
        g.text(font, title, 4, 3, 0xFF7CE8FF);
        g.text(font, "->", 110, 23, 0xFFFFD98A);
        String seconds = String.valueOf(Math.max(1, recipe.ticks() / 20));
        String key = recipe.requiresVacuum()
                ? "jei.earth_physical_sciences.note.vacuum"
                : "jei.earth_physical_sciences.note.standard";
        String note = Component.translatable(key, recipe.energyPerTick(), seconds).getString();
        if (font.width(note) > 164) note = font.plainSubstrByWidth(note, 160) + "...";
        g.text(font, note, 4, 48, 0xFFE6E6E6);
    }
}
