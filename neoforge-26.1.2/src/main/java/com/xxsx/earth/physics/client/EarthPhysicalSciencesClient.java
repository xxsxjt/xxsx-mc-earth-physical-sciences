package com.xxsx.earth.physics.client;

import com.xxsx.earth.physics.EarthPhysicalSciences;
import com.xxsx.earth.physics.PhysicalBlockEntities;
import com.xxsx.earth.physics.PhysicalMachineMechanics;
import com.xxsx.earth.physics.PhysicalMachineMechanics.GuideEntry;
import com.xxsx.earth.physics.PhysicalMachineRecipeCatalog.IngredientSlot;
import com.xxsx.earth.physics.PhysicalMenus;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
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
        } else if (stack.is(EarthPhysicalSciences.VACUUM_FURNACE.get().asItem())) {
            event.getToolTip().add(Component.translatable("tooltip.earth_physical_sciences.vacuum_furnace_v095").withStyle(ChatFormatting.GOLD));
            event.getToolTip().add(Component.translatable("tooltip.earth_physical_sciences.hopper_grid").withStyle(ChatFormatting.GRAY));
        } else if (stack.is(EarthPhysicalSciences.ZONE_REFINER.get().asItem())) {
            event.getToolTip().add(Component.translatable("tooltip.earth_physical_sciences.zone_refiner_v095").withStyle(ChatFormatting.AQUA));
            event.getToolTip().add(Component.translatable("tooltip.earth_physical_sciences.hopper_grid").withStyle(ChatFormatting.GRAY));
        } else if (stack.is(EarthPhysicalSciences.WAFER_FAB.get().asItem())) {
            event.getToolTip().add(Component.translatable("tooltip.earth_physical_sciences.wafer_fab_v095").withStyle(ChatFormatting.GREEN));
            event.getToolTip().add(Component.translatable("tooltip.earth_physical_sciences.hopper_grid").withStyle(ChatFormatting.GRAY));
        } else if (stack.is(EarthPhysicalSciences.ISOTOPE_SEPARATOR.get().asItem())) {
            event.getToolTip().add(Component.translatable("tooltip.earth_physical_sciences.isotope_separator_v095").withStyle(ChatFormatting.YELLOW));
            event.getToolTip().add(Component.translatable("tooltip.earth_physical_sciences.hopper_grid").withStyle(ChatFormatting.GRAY));
        } else if (stack.is(EarthPhysicalSciences.GEIGER_COUNTER.get())) {
            event.getToolTip().add(Component.translatable("tooltip.earth_physical_sciences.geiger_counter_v095").withStyle(ChatFormatting.AQUA));
        }
    }

    private static void onRegisterScreens(RegisterMenuScreensEvent event) {
        event.register(EarthPhysicalSciences.PHYSICAL_MACHINE_MENU.get(), PhysicalMachineScreen::new);
    }

    /**
     * Vanilla+ 256x256 Steel & Slate Laboratory GUI screen for Physical Sciences machines (v0.9.5).
     * Includes live physical mechanism telemetry badge, empty-slot tooltips, and click-to-toggle [?]
     * paginated 16x16 visual icon recipe & 38-item tech-chain guide (zero automatic popup spam).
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

        private static final int GUIDE_W = 132;
        private static final int GUIDE_H = 166;
        private static final int ROWS_PER_PAGE = 5;

        private boolean guideOpen = false;
        private boolean showAll38 = false;
        private int guidePage = 0;

        private Button guideToggleBtn;
        private Button guideModeBtn;
        private Button guidePrevBtn;
        private Button guideNextBtn;

        public PhysicalMachineScreen(PhysicalMenus.PhysicalMachineMenu menu, Inventory inventory, Component title) {
            super(menu, inventory, title, 176, 166);
            this.titleLabelX = 8;
            this.titleLabelY = 6;
            this.inventoryLabelX = 8;
            this.inventoryLabelY = 73;
        }

        private int guidePanelX() {
            return PhysicalMachineMechanics.computeGuidePanelX(this.leftPos, this.imageWidth, GUIDE_W, this.width);
        }

        @Override
        protected void init() {
            super.init();
            int gx = guidePanelX();
            int gy = this.topPos;

            this.guideToggleBtn = this.addRenderableWidget(Button.builder(Component.literal("?"), btn -> {
                this.guideOpen = !this.guideOpen;
                this.guidePage = 0;
                updateGuideButtons();
            }).bounds(this.leftPos + 154, this.topPos + 3, 16, 16).build());

            this.guideModeBtn = this.addRenderableWidget(Button.builder(
                    Component.translatable("screen.earth_physical_sciences.guide.mode_machine"), btn -> {
                        this.showAll38 = !this.showAll38;
                        this.guidePage = 0;
                        updateGuideButtons();
                    }).bounds(gx + 6, gy + 16, 56, 14).build());

            this.guidePrevBtn = this.addRenderableWidget(Button.builder(Component.literal("<"), btn -> {
                if (this.guidePage > 0) this.guidePage--;
                updateGuideButtons();
            }).bounds(gx + 80, gy + 16, 18, 14).build());

            this.guideNextBtn = this.addRenderableWidget(Button.builder(Component.literal(">"), btn -> {
                int maxPage = Math.max(0, (currentGuideEntries().size() - 1) / ROWS_PER_PAGE);
                if (this.guidePage < maxPage) this.guidePage++;
                updateGuideButtons();
            }).bounds(gx + 102, gy + 16, 18, 14).build());

            updateGuideButtons();
        }

        private List<GuideEntry> currentGuideEntries() {
            if (showAll38) return PhysicalMachineMechanics.allGuideEntries();
            return PhysicalMachineMechanics.guideEntriesForMachine(this.menu.getMachineKind());
        }

        private void updateGuideButtons() {
            if (guideModeBtn != null) {
                guideModeBtn.visible = guideOpen;
                guideModeBtn.setMessage(Component.translatable(showAll38
                        ? "screen.earth_physical_sciences.guide.mode_all"
                        : "screen.earth_physical_sciences.guide.mode_machine"));
            }
            int totalPages = Math.max(1, (currentGuideEntries().size() + ROWS_PER_PAGE - 1) / ROWS_PER_PAGE);
            if (guidePage >= totalPages) guidePage = totalPages - 1;
            if (guidePrevBtn != null) {
                guidePrevBtn.visible = guideOpen;
                guidePrevBtn.active = guidePage > 0;
            }
            if (guideNextBtn != null) {
                guideNextBtn.visible = guideOpen;
                guideNextBtn.active = guidePage < totalPages - 1;
            }
        }

        private static ItemStack resolveStack(String itemId, int count) {
            Identifier rl = Identifier.tryParse(itemId);
            if (rl == null || !BuiltInRegistries.ITEM.containsKey(rl)) return ItemStack.EMPTY;
            Item item = BuiltInRegistries.ITEM.getValue(rl);
            return item == Items.AIR ? ItemStack.EMPTY : new ItemStack(item, Math.max(1, count));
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

            // Compact mechanism telemetry badge pill at top-right (left of [?])
            int bx = x + 98;
            int by = y + 5;
            g.fill(bx, by, bx + 53, by + 11, 0xCC1B2430);
            g.fill(bx, by, bx + 53, by + 1, 0xFF4F7A94);
            g.fill(bx, by + 10, bx + 53, by + 11, 0xFF4F7A94);

            // Click-to-toggle [?] paginated 16x16 visual icon guide panel (side-docked, flip & viewport-clamped)
            if (guideOpen) {
                int gx = guidePanelX();
                int gy = y;
                g.fill(gx, gy, gx + GUIDE_W, gy + GUIDE_H, 0xEE18202A);
                g.fill(gx, gy, gx + GUIDE_W, gy + 1, 0xFF6AA4C4);
                g.fill(gx, gy + GUIDE_H - 1, gx + GUIDE_W, gy + GUIDE_H, 0xFF6AA4C4);
                g.fill(gx, gy, gx + 1, gy + GUIDE_H, 0xFF6AA4C4);
                g.fill(gx + GUIDE_W - 1, gy, gx + GUIDE_W, gy + GUIDE_H, 0xFF6AA4C4);

                List<GuideEntry> entries = currentGuideEntries();
                int totalPages = Math.max(1, (entries.size() + ROWS_PER_PAGE - 1) / ROWS_PER_PAGE);
                String hdr = Component.translatable("screen.earth_physical_sciences.guide.title",
                        guidePage + 1, totalPages).getString();
                g.text(this.font, hdr, gx + 6, gy + 5, 0xFF9EE7FF, false);

                int start = guidePage * ROWS_PER_PAGE;
                int end = Math.min(entries.size(), start + ROWS_PER_PAGE);
                for (int i = start; i < end; i++) {
                    GuideEntry e = entries.get(i);
                    int ry = gy + 35 + (i - start) * 24;
                    g.fill(gx + 5, ry, gx + GUIDE_W - 5, ry + 21, 0x99232F3E);
                    // Render up to 3 input 16x16 icons
                    List<IngredientSlot> ins = e.inputs();
                    for (int k = 0; k < Math.min(3, ins.size()); k++) {
                        ItemStack is = resolveStack(ins.get(k).itemId(), ins.get(k).count());
                        if (!is.isEmpty()) {
                            int ix = gx + 8 + k * 19;
                            g.item(is, ix, ry + 2);
                            g.itemDecorations(this.font, is, ix, ry + 2);
                        }
                    }
                    g.text(this.font, "->", gx + 68, ry + 6, 0xFF8CC4E0, false);
                    // Render output 16x16 icon
                    ItemStack os = resolveStack(e.outputId(), e.outputCount());
                    if (!os.isEmpty()) {
                        g.item(os, gx + 84, ry + 2);
                        g.itemDecorations(this.font, os, gx + 84, ry + 2);
                    }
                    // Compact EOU/t or workbench tag
                    String tag = e.energyPerTick() > 0
                            ? (e.requiresVacuum() ? "V" : "") + e.energyPerTick()
                            : "3x3";
                    g.text(this.font, tag, gx + 104, ry + 6, e.requiresVacuum() ? 0xFFFFCC66 : 0xFF9ED4B2, false);
                }
            }
        }

        @Override
        protected void extractLabels(GuiGraphicsExtractor g, int mouseX, int mouseY) {
            String titleStr = this.title.getString();
            if (this.font.width(titleStr) > 86) {
                titleStr = this.font.plainSubstrByWidth(titleStr, 82) + "...";
            }
            g.text(this.font, titleStr, this.titleLabelX, this.titleLabelY, INK_TITLE, false);
            g.text(this.font, this.playerInventoryTitle, this.inventoryLabelX, this.inventoryLabelY, INK_TITLE, false);

            // Render live mechanism badge text inside top-right pill
            String kind = this.menu.getMachineKind();
            Component badge = Component.translatable(
                    PhysicalMachineMechanics.mechanismBadgeKey(kind), this.menu.getAuxMetric());
            String bStr = badge.getString();
            if (this.font.width(bStr) > 49) {
                bStr = this.font.plainSubstrByWidth(bStr, 49);
            }
            g.text(this.font, bStr, 100, 7, 0xFF8BE8FF, false);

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
            String kind = this.menu.getMachineKind();

            // 1. Energy capacitor bar tooltip
            if (this.isHovering(9, 17, 12, 52, mouseX, mouseY)) {
                g.setComponentTooltipForNextFrame(this.font, List.of(
                        Component.translatable("screen.earth_physical_sciences.energy.tooltip",
                                this.menu.getEnergy(), this.menu.getMaxEnergy()).withStyle(ChatFormatting.AQUA),
                        Component.translatable("screen.earth_physical_sciences.energy.hint").withStyle(ChatFormatting.GRAY)
                ), mouseX, mouseY);
            }
            // 2. Mechanism badge hover tooltip
            else if (this.isHovering(98, 5, 53, 11, mouseX, mouseY)) {
                g.setComponentTooltipForNextFrame(this.font, List.of(
                        Component.translatable(PhysicalMachineMechanics.mechanismBadgeKey(kind), this.menu.getAuxMetric()).withStyle(ChatFormatting.AQUA),
                        Component.translatable(PhysicalMachineMechanics.mechanismHintKey(kind)).withStyle(ChatFormatting.GRAY)
                ), mouseX, mouseY);
            }
            // 3. [?] Guide button hover tooltip
            else if (this.isHovering(154, 3, 16, 16, mouseX, mouseY)) {
                g.setComponentTooltipForNextFrame(this.font, List.of(
                        Component.translatable("screen.earth_physical_sciences.guide.tooltip").withStyle(ChatFormatting.GOLD),
                        Component.translatable("screen.earth_physical_sciences.guide.tooltip_sub").withStyle(ChatFormatting.GRAY)
                ), mouseX, mouseY);
            }
            // 4. Empty input/output slot tooltips
            else if (this.hoveredSlot != null && !this.hoveredSlot.hasItem() && this.hoveredSlot.index < 6) {
                if (this.hoveredSlot.index < 3) {
                    g.setComponentTooltipForNextFrame(this.font, List.of(
                            Component.translatable("screen.earth_physical_sciences.slot.input_title").withStyle(ChatFormatting.AQUA),
                            Component.translatable("screen.earth_physical_sciences.slot.input_hint").withStyle(ChatFormatting.GRAY)
                    ), mouseX, mouseY);
                } else {
                    g.setComponentTooltipForNextFrame(this.font, List.of(
                            Component.translatable("screen.earth_physical_sciences.slot.output_title").withStyle(ChatFormatting.GREEN),
                            Component.translatable("screen.earth_physical_sciences.slot.output_hint").withStyle(ChatFormatting.GRAY)
                    ), mouseX, mouseY);
                }
            }
            // 5. Hover tooltips inside the side-docked [?] 16x16 visual guide panel
            else if (guideOpen) {
                renderGuideTooltips(g, mouseX, mouseY);
            }

            this.extractTooltip(g, mouseX, mouseY);
        }

        private void renderGuideTooltips(GuiGraphicsExtractor g, int mouseX, int mouseY) {
            int gx = guidePanelX();
            int gy = this.topPos;
            if (mouseX < gx || mouseX > gx + GUIDE_W || mouseY < gy + 35 || mouseY > gy + GUIDE_H) return;

            List<GuideEntry> entries = currentGuideEntries();
            int start = guidePage * ROWS_PER_PAGE;
            int end = Math.min(entries.size(), start + ROWS_PER_PAGE);
            for (int i = start; i < end; i++) {
                GuideEntry e = entries.get(i);
                int ry = gy + 35 + (i - start) * 24;
                if (mouseY < ry || mouseY > ry + 21) continue;

                // Check input icons
                List<IngredientSlot> ins = e.inputs();
                for (int k = 0; k < Math.min(3, ins.size()); k++) {
                    int ix = gx + 8 + k * 19;
                    if (mouseX >= ix && mouseX <= ix + 16 && mouseY >= ry + 2 && mouseY <= ry + 18) {
                        ItemStack is = resolveStack(ins.get(k).itemId(), ins.get(k).count());
                        if (!is.isEmpty()) {
                            g.setComponentTooltipForNextFrame(this.font, List.of(
                                    is.getHoverName().copy().append(" x" + ins.get(k).count()).withStyle(ChatFormatting.WHITE),
                                    Component.translatable("screen.earth_physical_sciences.guide.input_tag").withStyle(ChatFormatting.GRAY)
                            ), mouseX, mouseY);
                            return;
                        }
                    }
                }
                // Check output icon or whole row
                ItemStack os = resolveStack(e.outputId(), e.outputCount());
                List<Component> lines = new ArrayList<>();
                if (!os.isEmpty()) {
                    lines.add(os.getHoverName().copy().append(" x" + e.outputCount()).withStyle(ChatFormatting.GOLD));
                }
                Component stationName = "crafting_table".equals(e.stationKind())
                        ? Component.translatable("block.minecraft.crafting_table")
                        : Component.translatable("block.earth_physical_sciences." + e.stationKind());
                lines.add(Component.translatable("screen.earth_physical_sciences.guide.station", stationName).withStyle(ChatFormatting.AQUA));
                if (e.energyPerTick() > 0) {
                    lines.add(Component.translatable(
                            e.requiresVacuum() ? "jei.earth_physical_sciences.note.vacuum" : "jei.earth_physical_sciences.note.standard",
                            e.energyPerTick(), Math.max(1, e.ticks() / 20)).withStyle(ChatFormatting.YELLOW));
                }
                lines.add(Component.translatable(e.noteKey()).withStyle(ChatFormatting.GRAY));
                g.setComponentTooltipForNextFrame(this.font, lines, mouseX, mouseY);
                return;
            }
        }
    }
}
