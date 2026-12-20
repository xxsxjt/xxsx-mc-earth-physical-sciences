package com.xxsx.earth.physics;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

public final class PhysicalEvents {
    private PhysicalEvents() {}

    public static void register() {
        NeoForge.EVENT_BUS.addListener(ItemTooltipEvent.class, PhysicalEvents::onItemTooltip);
    }

    public static void onItemTooltip(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();
        PhysicalComponents.DeviceQualityData dq = stack.get(EarthPhysicalSciences.DEVICE_QUALITY.get());
        if (dq != null) {
            event.getToolTip().add(Component.translatable("tooltip.earth_physical_sciences.device_grade", dq.grade(), dq.metricKind(), dq.metric()).withStyle(ChatFormatting.AQUA));
        }
    }

    public static void addProfessionTrades(Villager villager, int level) {
        var prof = villager.getVillagerData().profession();
        MerchantOffers offers = villager.getOffers();
        if (prof.is(EarthPhysicalSciences.PHYSICIST.getId())) {
            switch (level) {
                case 1 -> {
                    ItemStack note = PhysicalLoreIntegration.makeResearchNote(PhysicalLoreIntegration.K_PHY_01, "Physicist");
                    if (!note.isEmpty()) {
                        offers.add(new MerchantOffer(new ItemCost(Items.EMERALD, 12), note, 4, 5, 0.05F));
                    }
                    offers.add(new MerchantOffer(new ItemCost(Items.GLASS, 8), new ItemStack(Items.EMERALD, 1), 16, 2, 0.05F));
                }
                case 3 -> offers.add(new MerchantOffer(new ItemCost(Items.EMERALD, 3), new ItemStack(EarthPhysicalSciences.GROUND_LENS.get(), 1), 12, 10, 0.05F));
                case 4 -> offers.add(new MerchantOffer(new ItemCost(Items.EMERALD, 4), new ItemStack(EarthPhysicalSciences.ARGON.get(), 2), 12, 15, 0.05F));
                case 5 -> {
                    ItemStack flask = new ItemStack(EarthPhysicalSciences.DEWAR_FLASK.get(), 1);
                    flask.set(EarthPhysicalSciences.DEWAR_CONTENTS.get(), new PhysicalComponents.DewarContentsData("liquid_nitrogen", 4));
                    offers.add(new MerchantOffer(new ItemCost(Items.EMERALD, 10), flask, 4, 30, 0.05F));
                }
            }
        } else if (prof.is(EarthPhysicalSciences.ELECTRONICS_ENGINEER.getId())) {
            switch (level) {
                case 2 -> offers.add(new MerchantOffer(new ItemCost(Items.EMERALD, 3), new ItemStack(EarthPhysicalSciences.VACUUM_TUBE.get(), 2), 12, 5, 0.05F));
                case 3 -> offers.add(new MerchantOffer(new ItemCost(Items.EMERALD, 4), new ItemStack(EarthPhysicalSciences.TRANSISTOR.get(), 8), 12, 10, 0.05F));
                case 4 -> offers.add(new MerchantOffer(new ItemCost(Items.EMERALD, 6), new ItemStack(EarthPhysicalSciences.PHOTONIC_WAVEGUIDE.get(), 1), 8, 15, 0.05F));
                case 5 -> offers.add(new MerchantOffer(new ItemCost(Items.EMERALD, 8), new ItemStack(EarthPhysicalSciences.CIRCUIT_BOARD.get(), 2), 8, 30, 0.05F));
            }
        }
    }
}
