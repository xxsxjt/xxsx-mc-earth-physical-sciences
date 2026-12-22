package com.xxsx.earth.physics;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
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
        return Component.translatable("phys.earth_physical_sciences.fail." + key, args).withStyle(ChatFormatting.RED);
    }

    public static Component infoMsg(String key, Object... args) {
        return Component.translatable("phys.earth_physical_sciences.info." + key, args).withStyle(ChatFormatting.AQUA);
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
            if (level instanceof ServerLevel sl) {
                sl.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.55F, 1.35F);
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
                String next = PhysicalMachineMechanics.nextMultimeterMode(cur);
                stack.set(EarthPhysicalSciences.VARIANT_KIND.get(), next);
                sp.sendOverlayMessage(infoMsg("multimeter_mode",
                        Component.translatable(PhysicalMachineMechanics.multimeterModeLangKey(next))));
                return InteractionResult.SUCCESS;
            }
            BlockEntity be = level.getBlockEntity(context.getClickedPos());
            if (be instanceof PhysicalBlockEntities.PhysicalMachineBlockEntity mbe) {
                boolean learned = PhysicalLoreIntegration.hasNode(sp, PhysicalLoreIntegration.K_CMP_01);
                if (level instanceof ServerLevel sl) {
                    sl.playSound(null, context.getClickedPos(), SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.PLAYERS, 0.5F, 1.6F);
                }
                if (!learned) {
                    Component powerState = Component.translatable(
                            mbe.getEnergyStored() > 0
                                    ? "phys.earth_physical_sciences.multimeter.state.powered"
                                    : "phys.earth_physical_sciences.multimeter.state.unpowered");
                    sp.sendOverlayMessage(infoMsg("multimeter_coarse", powerState));
                } else {
                    String mode = PhysicalMachineMechanics.normalizeMultimeterMode(
                            stack.getOrDefault(EarthPhysicalSciences.VARIANT_KIND.get(), "flow"));
                    if ("capacity".equals(mode)) {
                        int pct = PhysicalMachineMechanics.multimeterChargePercent(mbe.getEnergyStored(), mbe.getMaxEnergy());
                        sp.sendOverlayMessage(Component.translatable(
                                "phys.earth_physical_sciences.info.multimeter_capacity",
                                mbe.getEnergyStored(), mbe.getMaxEnergy(), pct).withStyle(ChatFormatting.AQUA));
                    } else if ("loss".equals(mode)) {
                        String grade = mbe.getDeviceQuality().grade();
                        int eff = PhysicalMachineMechanics.multimeterEfficiencyPercent(grade, mbe.getFaultCode());
                        Component status = Component.translatable(PhysicalMachineMechanics.faultStatusLangKey(mbe.getFaultCode()));
                        sp.sendOverlayMessage(Component.translatable(
                                "phys.earth_physical_sciences.info.multimeter_loss",
                                grade, eff, status).withStyle(ChatFormatting.GOLD));
                    } else {
                        Component badge = Component.translatable(
                                PhysicalMachineMechanics.mechanismBadgeKey(mbe.getMachineKind()),
                                mbe.getAuxMetric());
                        sp.sendOverlayMessage(Component.translatable(
                                "phys.earth_physical_sciences.info.multimeter_telemetry",
                                mbe.getEnergyStored(), mbe.getMaxEnergy(), badge).withStyle(ChatFormatting.AQUA));
                    }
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
        private static final int SCAN_RADIUS = 8;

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

            ServerLevel sl = (ServerLevel) level;
            BlockPos origin = player.blockPosition();
            String dimId = sl.dimension().identifier().toString();
            String biomeId = sl.getBiome(origin).unwrapKey().map(k -> k.identifier().toString()).orElse("minecraft:plains");

            // 1. Scan real nearby blocks & running machines within radius 8
            List<PhysicalRadiationEngine.SourceSample> nearbySources = new ArrayList<>();
            BlockPos hottestPos = null;
            double hottestFlux = 0.0D;
            for (BlockPos bp : BlockPos.betweenClosed(
                    origin.offset(-SCAN_RADIUS, -4, -SCAN_RADIUS),
                    origin.offset(SCAN_RADIUS, 4, SCAN_RADIUS))) {
                BlockState st = sl.getBlockState(bp);
                if (st.isAir()) continue;
                String blockId = BuiltInRegistries.BLOCK.getKey(st.getBlock()).toString();
                boolean isMachine = false;
                boolean active = false;
                if (st.getBlock() instanceof PhysicalBlocks.BaseMachineBlock) {
                    isMachine = true;
                    BlockEntity be = sl.getBlockEntity(bp);
                    if (be instanceof PhysicalBlockEntities.PhysicalMachineBlockEntity mbe) {
                        active = mbe.getProgressValue() > 0 || mbe.getFaultCode() == PhysicalBlockEntities.FAULT_RUNNING;
                    }
                }
                double base = PhysicalRadiationEngine.blockOrMachineBaseCpm(blockId, active);
                if (base <= 0.0D) continue;
                double distSq = bp.distSqr(origin);
                nearbySources.add(new PhysicalRadiationEngine.SourceSample(blockId, distSq, active, isMachine));
                double flux = base / (1.0D + 0.35D * distSq);
                if (flux > hottestFlux) {
                    hottestFlux = flux;
                    hottestPos = bp.immutable();
                }
            }

            // 2. Scan carried & held radioactive items
            List<PhysicalRadiationEngine.ItemSample> carriedItems = new ArrayList<>();
            Inventory inv = sp.getInventory();
            int selected = inv.getSelectedSlot();
            for (int i = 0; i < inv.getContainerSize(); i++) {
                ItemStack invStack = inv.getItem(i);
                if (invStack.isEmpty()) continue;
                String itemId = BuiltInRegistries.ITEM.getKey(invStack.getItem()).toString();
                if (PhysicalRadiationEngine.itemBaseCpm(itemId) <= 0.0D) continue;
                boolean held = (i == selected) || (invStack == sp.getOffhandItem());
                carriedItems.add(new PhysicalRadiationEngine.ItemSample(itemId, invStack.getCount(), held));
            }

            PhysicalRadiationEngine.RadiationReading reading = PhysicalRadiationEngine.evaluate(
                    dimId, biomeId, origin.getY(), nearbySources, carriedItems);

            // 3. Authentic audio clicks + subtle directional particle toward hottest source
            sl.playSound(null, origin, SoundEvents.WOODEN_BUTTON_CLICK_ON, SoundSource.PLAYERS, 0.55F, reading.clickPitch());
            if (hottestPos != null && hottestFlux >= 8.0D) {
                double sx = player.getX();
                double sy = player.getEyeY() - 0.15D;
                double sz = player.getZ();
                double dx = (hottestPos.getX() + 0.5D) - sx;
                double dy = (hottestPos.getY() + 0.6D) - sy;
                double dz = (hottestPos.getZ() + 0.5D) - sz;
                double len = Math.max(0.5D, Math.sqrt(dx * dx + dy * dy + dz * dz));
                int steps = Math.min(8, Math.max(3, (int) Math.round(len)));
                for (int i = 1; i <= steps; i++) {
                    double t = (double) i / (steps + 1.0D);
                    sl.sendParticles(
                            reading.cpm() >= 100 ? ParticleTypes.END_ROD : ParticleTypes.ELECTRIC_SPARK,
                            sx + dx * t, sy + dy * t, sz + dz * t,
                            1, 0.04D, 0.04D, 0.04D, 0.0D);
                }
            }

            // 4. Compact ActionBar readout (ZERO chat spam)
            boolean learned = PhysicalLoreIntegration.hasNode(sp, PhysicalLoreIntegration.K_PHY_08);
            ChatFormatting color = switch (reading.band()) {
                case CRITICAL -> ChatFormatting.RED;
                case HIGH -> ChatFormatting.GOLD;
                case ELEVATED -> ChatFormatting.YELLOW;
                case QUIET -> ChatFormatting.AQUA;
            };
            Component bandLabel = Component.translatable("phys.earth_physical_sciences.rad.band." + reading.band().key());
            Component srcLabel = Component.translatable("phys.earth_physical_sciences.rad.source." + reading.dominantSource());
            if (!learned) {
                sp.sendOverlayMessage(Component.translatable(
                        "phys.earth_physical_sciences.info.geiger_coarse_detail",
                        bandLabel, srcLabel).withStyle(color));
            } else {
                sp.sendOverlayMessage(Component.translatable(
                        "phys.earth_physical_sciences.info.geiger_precise_detail",
                        reading.formatPrecise(), bandLabel, srcLabel).withStyle(color));
            }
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
                        if (context.getPlayer() instanceof ServerPlayer sp) {
                            sp.sendOverlayMessage(Component.translatable(
                                    "phys.earth_physical_sciences.info.cell_transfer", moved, mbe.getEnergyStored())
                                    .withStyle(ChatFormatting.AQUA));
                        }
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
