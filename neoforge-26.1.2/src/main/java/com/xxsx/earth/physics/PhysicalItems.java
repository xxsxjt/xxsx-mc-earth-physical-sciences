package com.xxsx.earth.physics;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public final class PhysicalItems {
    private PhysicalItems() {}

    public static Component failMsg(String key, Object... args) {
        return Component.translatable("message.earth_physical_sciences.fail." + key, args).withStyle(ChatFormatting.RED);
    }

    public static Component infoMsg(String key, Object... args) {
        return Component.translatable("message.earth_physical_sciences.info." + key, args).withStyle(ChatFormatting.AQUA);
    }

    public static PhysicalComponents.DeviceQualityData getQuality(ItemStack stack, String defaultKind) {
        PhysicalComponents.DeviceQualityData d = stack.get(EarthPhysicalSciences.DEVICE_QUALITY.get());
        if (d != null) return d;
        double defMetric = PhysicalScienceMath.metricBoundaryForCap(defaultKind, "common");
        return new PhysicalComponents.DeviceQualityData(1, "common", defaultKind, defMetric, "");
    }

    public static class QualityDeviceItem extends Item {
        private final String metricKind;

        public QualityDeviceItem(Properties properties, String metricKind) {
            super(properties);
            this.metricKind = metricKind;
        }

        public String getMetricKind() { return metricKind; }
    }

    public static class EchoSounderItem extends QualityDeviceItem {
        public EchoSounderItem(Properties properties) {
            super(properties.component(EarthPhysicalSciences.CHARGE.get(), 1000), "accuracy");
        }

        @Override
        public InteractionResult use(Level level, Player player, InteractionHand hand) {
            ItemStack stack = player.getItemInHand(hand);
            if (level.isClientSide() || !(player instanceof ServerPlayer sp)) return InteractionResult.SUCCESS;
            int charge = stack.getOrDefault(EarthPhysicalSciences.CHARGE.get(), 1000);
            int cost = player.isShiftKeyDown() ? 20 : 10;
            if (charge < cost) {
                sp.sendOverlayMessage(failMsg("no_charge"));
                return InteractionResult.FAIL;
            }
            stack.set(EarthPhysicalSciences.CHARGE.get(), charge - cost);
            BlockPos pos = player.blockPosition();
            int depth = 0;
            for (int dy = 1; dy <= 24; dy++) {
                if (level.getBlockState(pos.below(dy)).isAir() == player.isShiftKeyDown()) {
                    depth = dy;
                    break;
                }
            }
            if (depth == 0) sp.sendOverlayMessage(failMsg("nothing_detected"));
            else sp.sendOverlayMessage(infoMsg("echo_depth", depth));
            return InteractionResult.SUCCESS;
        }
    }

    public static class MultimeterItem extends QualityDeviceItem {
        public MultimeterItem(Properties properties) {
            super(properties.component(EarthPhysicalSciences.VARIANT_KIND.get(), "flow"), "accuracy");
        }

        @Override
        public InteractionResult useOn(UseOnContext context) {
            Level level = context.getLevel();
            Player player = context.getPlayer();
            if (level.isClientSide() || !(player instanceof ServerPlayer sp)) return InteractionResult.SUCCESS;
            ItemStack stack = context.getItemInHand();
            if (player.isShiftKeyDown()) {
                String cur = stack.getOrDefault(EarthPhysicalSciences.VARIANT_KIND.get(), "flow");
                String next = switch (cur) {
                    case "flow" -> "capacity";
                    case "capacity" -> "loss";
                    default -> "flow";
                };
                stack.set(EarthPhysicalSciences.VARIANT_KIND.get(), next);
                sp.sendOverlayMessage(infoMsg("multimeter_mode", next));
                return InteractionResult.SUCCESS;
            }
            BlockEntity be = level.getBlockEntity(context.getClickedPos());
            if (be instanceof PhysicalBlockEntities.PhysicalMachineBlockEntity mbe) {
                boolean learned = PhysicalLoreIntegration.hasNode(sp, PhysicalLoreIntegration.K_CMP_01);
                if (!learned) {
                    sp.sendOverlayMessage(infoMsg("multimeter_coarse", mbe.getEnergyStored() > 0 ? "powered" : "unpowered"));
                } else {
                    sp.sendOverlayMessage(infoMsg("multimeter_precise", mbe.getEnergyStored(), mbe.getMaxEnergy()));
                }
                return InteractionResult.SUCCESS;
            }
            sp.sendOverlayMessage(failMsg("no_energy_port"));
            return InteractionResult.FAIL;
        }
    }

    public static class GroundLensItem extends QualityDeviceItem {
        public GroundLensItem(Properties properties) {
            super(properties.component(EarthPhysicalSciences.VARIANT_KIND.get(), "convex"), "accuracy");
        }
    }

    public static class GeigerCounterItem extends QualityDeviceItem {
        public GeigerCounterItem(Properties properties) {
            super(properties.component(EarthPhysicalSciences.CHARGE.get(), 1000), "accuracy");
        }

        @Override
        public InteractionResult use(Level level, Player player, InteractionHand hand) {
            if (level.isClientSide() || !(player instanceof ServerPlayer sp)) return InteractionResult.SUCCESS;
            ItemStack stack = player.getItemInHand(hand);
            int charge = stack.getOrDefault(EarthPhysicalSciences.CHARGE.get(), 1000);
            if (charge <= 0) {
                sp.sendOverlayMessage(failMsg("no_charge"));
                return InteractionResult.FAIL;
            }
            stack.set(EarthPhysicalSciences.CHARGE.get(), charge - 1);
            boolean learned = PhysicalLoreIntegration.hasNode(sp, PhysicalLoreIntegration.K_PHY_08);
            if (!learned) sp.sendOverlayMessage(infoMsg("geiger_coarse", "quiet"));
            else sp.sendOverlayMessage(infoMsg("geiger_precise", "12 CPM (0.08 uSv/h)"));
            return InteractionResult.SUCCESS;
        }
    }

    public static class DewarFlaskItem extends QualityDeviceItem {
        public DewarFlaskItem(Properties properties) {
            super(properties.component(EarthPhysicalSciences.DEWAR_CONTENTS.get(), PhysicalComponents.DewarContentsData.EMPTY), "integrity");
        }

        public static int maxCapacity(ItemStack flask) {
            PhysicalComponents.DeviceQualityData q = getQuality(flask, "integrity");
            return (int) Math.floor(8.0 * PhysicalScienceMath.capacityMultiplier(q.grade()));
        }

        @Override
        public InteractionResult use(Level level, Player player, InteractionHand hand) {
            if (level.isClientSide() || !(player instanceof ServerPlayer sp)) return InteractionResult.SUCCESS;
            ItemStack flask = player.getItemInHand(hand);
            InteractionHand otherHand = hand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
            ItemStack other = player.getItemInHand(otherHand);
            PhysicalComponents.DewarContentsData data = flask.getOrDefault(EarthPhysicalSciences.DEWAR_CONTENTS.get(), PhysicalComponents.DewarContentsData.EMPTY);
            int cap = maxCapacity(flask);
            if (other.getItem() instanceof CryogenItem cryo) {
                String kind = cryo.getCryoKind();
                if (!"empty".equals(data.contents()) && !data.contents().equals(kind)) {
                    sp.sendOverlayMessage(failMsg("wrong_contents"));
                    return InteractionResult.FAIL;
                }
                if (data.count() >= cap) {
                    sp.sendOverlayMessage(failMsg("flask_full"));
                    return InteractionResult.FAIL;
                }
                other.shrink(1);
                flask.set(EarthPhysicalSciences.DEWAR_CONTENTS.get(), new PhysicalComponents.DewarContentsData(kind, data.count() + 1));
                return InteractionResult.SUCCESS;
            }
            return InteractionResult.PASS;
        }
    }

    public static class CryogenItem extends Item {
        private final String cryoKind;

        public CryogenItem(Properties properties, String cryoKind) {
            super(properties);
            this.cryoKind = cryoKind;
        }

        public String getCryoKind() { return cryoKind; }

        @Override
        public InteractionResult useOn(UseOnContext context) {
            Level level = context.getLevel();
            BlockPos pos = context.getClickedPos();
            BlockState state = level.getBlockState(pos);
            if (state.getBlock() instanceof PhysicalBlocks.SuperconductingCableBlock
                    && !state.getValue(PhysicalBlocks.SuperconductingCableBlock.COOLED)) {
                if (!level.isClientSide()) {
                    level.setBlockAndUpdate(pos, state.setValue(PhysicalBlocks.SuperconductingCableBlock.COOLED, true));
                    context.getItemInHand().shrink(1);
                }
                return InteractionResult.SUCCESS;
            }
            return InteractionResult.PASS;
        }

        @Override
        public void inventoryTick(ItemStack stack, ServerLevel level, Entity entity, EquipmentSlot slot) {
            if (level.getGameTime() % PhysicalScienceMath.CRYO_BOILOFF_TICKS == 0 && stack.getCount() > 0) {
                stack.shrink(1);
            }
        }
    }

    public static class SuperconductorCoilItem extends QualityDeviceItem {
        public SuperconductorCoilItem(Properties properties) {
            super(properties, "rating");
        }
    }

    public static class HighDensityCellItem extends QualityDeviceItem {
        public HighDensityCellItem(Properties properties) {
            super(properties.component(EarthPhysicalSciences.CHARGE.get(), 40000), "capacity");
        }

        @Override
        public InteractionResult useOn(UseOnContext context) {
            Level level = context.getLevel();
            if (level.isClientSide()) return InteractionResult.SUCCESS;
            BlockEntity be = level.getBlockEntity(context.getClickedPos());
            if (be instanceof PhysicalBlockEntities.PhysicalMachineBlockEntity mbe) {
                ItemStack stack = context.getItemInHand();
                int charge = stack.getOrDefault(EarthPhysicalSciences.CHARGE.get(), 0);
                if (charge > 0) {
                    int moved = mbe.receiveEnergy(Math.min(charge, 10000), false);
                    if (moved > 0) {
                        stack.set(EarthPhysicalSciences.CHARGE.get(), charge - moved);
                        return InteractionResult.SUCCESS;
                    }
                }
            }
            return InteractionResult.PASS;
        }
    }

    public static class VacuumTubeItem extends QualityDeviceItem {
        public VacuumTubeItem(Properties properties) {
            super(properties, "reliability");
        }
    }

    public static class TritiumCellItem extends Item {
        public TritiumCellItem(Properties properties) { super(properties); }

        @Override
        public InteractionResult useOn(UseOnContext context) {
            Level level = context.getLevel();
            if (level.isClientSide()) return InteractionResult.SUCCESS;
            BlockEntity be = level.getBlockEntity(context.getClickedPos());
            if (be instanceof PhysicalBlockEntities.PhysicalMachineBlockEntity mbe) {
                int added = mbe.receiveEnergy(8000, false);
                if (added > 0) {
                    context.getItemInHand().shrink(1);
                    if (context.getPlayer() instanceof ServerPlayer sp) {
                        sp.sendOverlayMessage(Component.translatable("message.earth_physical_sciences.tritium_charge").withStyle(ChatFormatting.AQUA));
                    }
                    return InteractionResult.SUCCESS;
                }
            }
            return InteractionResult.PASS;
        }
    }

    public static class QuantumCoreItem extends Item {
        public QuantumCoreItem(Properties properties) { super(properties); }

        @Override
        public InteractionResult useOn(UseOnContext context) {
            Level level = context.getLevel();
            if (level.isClientSide()) return InteractionResult.SUCCESS;
            BlockEntity be = level.getBlockEntity(context.getClickedPos());
            if (be instanceof PhysicalBlockEntities.PhysicalMachineBlockEntity mbe) {
                mbe.setDeviceQuality(new PhysicalComponents.DeviceQualityData(1, "masterwork", "rating", 1.25, ""));
                context.getItemInHand().shrink(1);
                if (context.getPlayer() instanceof ServerPlayer sp) {
                    sp.sendOverlayMessage(Component.translatable("message.earth_physical_sciences.quantum_overclock").withStyle(ChatFormatting.GOLD));
                }
                return InteractionResult.SUCCESS;
            }
            return InteractionResult.PASS;
        }
    }
}
