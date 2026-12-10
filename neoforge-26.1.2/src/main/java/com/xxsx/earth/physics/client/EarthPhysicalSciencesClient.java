package com.xxsx.earth.physics.client;

import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import com.xxsx.earth.physics.EarthPhysicalSciences;
import com.xxsx.earth.physics.PhysicalBlockEntities;
import com.xxsx.earth.physics.PhysicalMenus;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import org.anti_ad.mc.ipn.api.IPNPlayerSideOnly;

public final class EarthPhysicalSciencesClient {
    private EarthPhysicalSciencesClient() {}

    public static void init(IEventBus modBus) {
        modBus.addListener(EarthPhysicalSciencesClient::onRegisterScreens);
        modBus.addListener(EarthPhysicalSciencesClient::onRegisterRenderers);
        NeoForge.EVENT_BUS.addListener(EarthPhysicalSciencesClient::onItemTooltip);
    }

    private static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(EarthPhysicalSciences.PHYSICAL_MACHINE_BE.get(), PhysicsMachineBlockEntityRenderer::new);
    }

    private static void onItemTooltip(ItemTooltipEvent event) {
        var stack = event.getItemStack();
        if (stack.is(EarthPhysicalSciences.ELECTROMAGNET.get().asItem())) {
            event.getToolTip().add(Component.translatable("tooltip.earth_physical_sciences.electromagnet").withStyle(ChatFormatting.AQUA));
            event.getToolTip().add(Component.translatable("tooltip.earth_physical_sciences.hopper_grid").withStyle(ChatFormatting.GRAY));
        } else if (stack.is(EarthPhysicalSciences.CRYOCOOLER.get().asItem())) {
            event.getToolTip().add(Component.translatable("tooltip.earth_physical_sciences.cryocooler").withStyle(ChatFormatting.AQUA));
            event.getToolTip().add(Component.translatable("tooltip.earth_physical_sciences.hopper_grid").withStyle(ChatFormatting.GRAY));
        } else if (stack.is(EarthPhysicalSciences.CYCLOTRON.get().asItem())) {
            event.getToolTip().add(Component.translatable("tooltip.earth_physical_sciences.cyclotron").withStyle(ChatFormatting.LIGHT_PURPLE));
            event.getToolTip().add(Component.translatable("tooltip.earth_physical_sciences.hopper_grid").withStyle(ChatFormatting.GRAY));
        } else if (stack.is(EarthPhysicalSciences.PHOTOVOLTAIC_PANEL.get().asItem())) {
            event.getToolTip().add(Component.translatable("tooltip.earth_physical_sciences.photovoltaic_panel").withStyle(ChatFormatting.GOLD));
        } else if (stack.is(EarthPhysicalSciences.SUPERCONDUCTING_CABLE.get().asItem())) {
            event.getToolTip().add(Component.translatable("tooltip.earth_physical_sciences.superconducting_cable").withStyle(ChatFormatting.AQUA));
        } else if (stack.is(EarthPhysicalSciences.VACUUM_PUMP.get().asItem())) {
            event.getToolTip().add(Component.translatable("tooltip.earth_physical_sciences.vacuum_pump").withStyle(ChatFormatting.GRAY));
        } else if (stack.is(EarthPhysicalSciences.VACUUM_FURNACE.get().asItem()) || stack.is(EarthPhysicalSciences.ZONE_REFINER.get().asItem()) || stack.is(EarthPhysicalSciences.WAFER_FAB.get().asItem()) || stack.is(EarthPhysicalSciences.ISOTOPE_SEPARATOR.get().asItem())) {
            event.getToolTip().add(Component.translatable("tooltip.earth_physical_sciences.hopper_grid").withStyle(ChatFormatting.AQUA));
        }
    }

    private static void onRegisterScreens(RegisterMenuScreensEvent event) {
        event.register(EarthPhysicalSciences.PHYSICAL_MACHINE_MENU.get(), PhysicalMachineScreen::new);
    }


    /**
     * Vanilla+ 256x256 Steel & Slate Laboratory GUI screen for Physical Sciences machines.
     */
    @IPNPlayerSideOnly
    public static class PhysicalMachineScreen extends AbstractContainerScreen<PhysicalMenus.PhysicalMachineMenu> {
        private static final Identifier GUI_TEX = Identifier.fromNamespaceAndPath(
                EarthPhysicalSciences.MOD_ID, "textures/gui/physics_machine_gui.png");
        private static final int ATLAS_SIZE = 256;
        private static final int INK_TITLE = 0xFF28323C;
        private static final int STATUS_OK = 0xFF7CE8FF;
        private static final int STATUS_WARN = 0xFFFFB266;
        private static final int STATUS_IDLE = 0xFFC2CEDB;

        public PhysicalMachineScreen(PhysicalMenus.PhysicalMachineMenu menu, Inventory inventory, Component title) {
            super(menu, inventory, title, 176, 166);
            this.titleLabelX = 8;
            this.titleLabelY = 6;
            this.inventoryLabelX = 8;
            this.inventoryLabelY = 73;
        }

        @Override
        public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
            super.extractBackground(g, mouseX, mouseY, partialTick);
            int x = this.leftPos;
            int y = this.topPos;
            g.blit(RenderPipelines.GUI_TEXTURED, GUI_TEX, x, y, 0.0F, 0.0F,
                    this.imageWidth, this.imageHeight, ATLAS_SIZE, ATLAS_SIZE);

            // Animated progress arrow at (89, 35) -> sprite (176, 0, 22, 15)
            int prog = this.menu.getProgress();
            int maxProg = this.menu.getMaxProgress();
            if (prog > 0 && maxProg > 0) {
                int arrowW = Math.max(1, Math.min(22, (prog * 22) / maxProg));
                g.blit(RenderPipelines.GUI_TEXTURED, GUI_TEX, x + 89, y + 35, 176.0F, 0.0F,
                        arrowW, 15, ATLAS_SIZE, ATLAS_SIZE);
            }

            // Vertical energy capacitor bar at (10, 18, w=10, h=50) -> sprite (176, 16, 10, 50)
            int energy = Math.max(0, this.menu.getEnergy());
            int maxEnergy = this.menu.getMaxEnergy();
            if (energy > 0 && maxEnergy > 0) {
                int fillH = Math.max(1, Math.min(50, (int) (((long) energy * 50L) / maxEnergy)));
                int vOffset = 50 - fillH;
                g.blit(RenderPipelines.GUI_TEXTURED, GUI_TEX, x + 10, y + 18 + vOffset,
                        176.0F, 16.0F + vOffset, 10, fillH, ATLAS_SIZE, ATLAS_SIZE);
            }
        }

        @Override
        protected void extractLabels(GuiGraphicsExtractor g, int mouseX, int mouseY) {
            String titleStr = this.title.getString();
            if (this.font.width(titleStr) > 160) {
                titleStr = this.font.plainSubstrByWidth(titleStr, 156) + "...";
            }
            g.text(this.font, titleStr, this.titleLabelX, this.titleLabelY, INK_TITLE, false);
            g.text(this.font, this.playerInventoryTitle, this.inventoryLabelX, this.inventoryLabelY, INK_TITLE, false);

            int code = this.menu.getFaultCode();
            Component status = switch (code) {
                case PhysicalBlockEntities.FAULT_RUNNING -> {
                    int pct = Math.min(100, (this.menu.getProgress() * 100) / this.menu.getMaxProgress());
                    yield Component.translatable("screen.earth_physical_sciences.status.running", pct);
                }
                case PhysicalBlockEntities.FAULT_NO_POWER ->
                        Component.translatable("screen.earth_physical_sciences.status.no_power");
                case PhysicalBlockEntities.FAULT_VACUUM_LOST ->
                        Component.translatable("screen.earth_physical_sciences.status.vacuum_lost");
                case PhysicalBlockEntities.FAULT_LORE_LOCKED ->
                        Component.translatable("screen.earth_physical_sciences.status.lore_locked");
                case PhysicalBlockEntities.FAULT_OUTPUT_FULL ->
                        Component.translatable("screen.earth_physical_sciences.status.output_full");
                default -> Component.translatable("screen.earth_physical_sciences.status.idle");
            };
            int color = switch (code) {
                case PhysicalBlockEntities.FAULT_RUNNING -> STATUS_OK;
                case PhysicalBlockEntities.FAULT_NO_POWER,
                     PhysicalBlockEntities.FAULT_VACUUM_LOST,
                     PhysicalBlockEntities.FAULT_LORE_LOCKED,
                     PhysicalBlockEntities.FAULT_OUTPUT_FULL -> STATUS_WARN;
                default -> STATUS_IDLE;
            };
            String s = status.getString();
            if (this.font.width(s) > 134) {
                s = this.font.plainSubstrByWidth(s, 130) + "...";
            }
            g.text(this.font, s, 32, 58, color, false);
        }

        @Override
        public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
            super.extractRenderState(g, mouseX, mouseY, partialTick);
            if (this.isHovering(9, 17, 12, 52, mouseX, mouseY)) {
                g.setComponentTooltipForNextFrame(this.font, List.of(
                        Component.translatable("screen.earth_physical_sciences.energy.tooltip",
                                this.menu.getEnergy(), this.menu.getMaxEnergy()).withStyle(ChatFormatting.AQUA),
                        Component.translatable("screen.earth_physical_sciences.energy.hint").withStyle(ChatFormatting.GRAY)
                ), mouseX, mouseY);
            }
            this.extractTooltip(g, mouseX, mouseY);
        }
    }
}
