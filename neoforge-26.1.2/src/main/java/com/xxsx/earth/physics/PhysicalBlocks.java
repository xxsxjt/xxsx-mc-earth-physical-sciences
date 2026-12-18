package com.xxsx.earth.physics;

import com.xxsx.earth.core.energy.EnergyStorage;
import com.xxsx.earth.lore.api.LoreMachines;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class PhysicalBlocks {
    private PhysicalBlocks() {}

    public static abstract class BaseMachineBlock extends Block implements EntityBlock {
        private final String machineKind;
        private final boolean hasMenu;

        protected BaseMachineBlock(BlockBehaviour.Properties properties, String machineKind, boolean hasMenu) {
            super(properties);
            this.machineKind = machineKind;
            this.hasMenu = hasMenu;
        }

        private static final VoxelShape DEFAULT_SHAPE = Block.box(1.0D, 0.0D, 1.0D, 15.0D, 15.0D, 15.0D);
        private static final VoxelShape PANEL_SHAPE = Block.box(0.0D, 0.0D, 0.0D, 16.0D, 6.0D, 16.0D);

        public String getMachineKind() {
            return machineKind;
        }

        @Override
        protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
            return "photovoltaic_panel".equals(machineKind) ? PANEL_SHAPE : DEFAULT_SHAPE;
        }

        @Override
        protected boolean hasAnalogOutputSignal(BlockState state) { return true; }

        @Override
        protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos, Direction direction) {
            BlockEntity be = level.getBlockEntity(pos);
            if (be instanceof PhysicalBlockEntities.PhysicalMachineBlockEntity mbe) {
                int pSig = (int) Math.round((mbe.getProgressValue() / (double) mbe.getMaxProgressValue()) * 15.0D);
                return Math.max(pSig, AbstractContainerMenu.getRedstoneSignalFromBlockEntity(be));
            }
            return 0;
        }

        @Override
        public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
            if (random.nextInt(4) != 0) return;
            if ("cryocooler".equals(machineKind) || "superconducting_cable".equals(machineKind)) {
                level.addParticle(ParticleTypes.SNOWFLAKE, pos.getX() + 0.3 + random.nextDouble() * 0.4, pos.getY() + 0.9, pos.getZ() + 0.3 + random.nextDouble() * 0.4, 0, 0.015, 0);
            } else if ("cyclotron".equals(machineKind) || "wafer_fab".equals(machineKind)) {
                level.addParticle(ParticleTypes.END_ROD, pos.getX() + 0.3 + random.nextDouble() * 0.4, pos.getY() + 0.95, pos.getZ() + 0.3 + random.nextDouble() * 0.4, 0, 0.025, 0);
            } else if ("electromagnet".equals(machineKind) || "isotope_separator".equals(machineKind)) {
                level.addParticle(ParticleTypes.ELECTRIC_SPARK, pos.getX() + 0.5, pos.getY() + 0.75, pos.getZ() + 0.5, 0, 0.02, 0);
            } else if ("vacuum_furnace".equals(machineKind) || "zone_refiner".equals(machineKind)) {
                level.addParticle(ParticleTypes.FLAME, pos.getX() + 0.5, pos.getY() + 0.8, pos.getZ() + 0.5, 0, 0.015, 0);
            }
        }

        @Override
        public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
            return new PhysicalBlockEntities.PhysicalMachineBlockEntity(pos, state);
        }

        @Override
        public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
            if (level.isClientSide() || type != EarthPhysicalSciences.PHYSICAL_MACHINE_BE.get()) return null;
            return (lvl, pos, st, be) -> ((PhysicalBlockEntities.PhysicalMachineBlockEntity) be).serverTick();
        }

        @Override
        public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
            super.setPlacedBy(level, pos, state, placer, stack);
            BlockEntity be = level.getBlockEntity(pos);
            if (be instanceof PhysicalBlockEntities.PhysicalMachineBlockEntity mbe) {
                if (placer instanceof ServerPlayer sp) {
                    LoreMachines.setOwner(mbe, sp);
                    mbe.setOwnerUuid(sp.getUUID().toString());
                }
                PhysicalComponents.DeviceQualityData q = stack.get(EarthPhysicalSciences.DEVICE_QUALITY.get());
                if (q != null) {
                    mbe.setDeviceQuality(q);
                }
            }
        }

        @Override
        protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hitResult) {
            // Let special tools/cells handle their own useOn (multimeter, high_density_cell, tritium, quantum_core, geiger)
            if (stack.getItem() instanceof PhysicalItems.MultimeterItem
                    || stack.getItem() instanceof PhysicalItems.HighDensityCellItem
                    || stack.getItem() instanceof PhysicalItems.TritiumCellItem
                    || stack.getItem() instanceof PhysicalItems.QuantumCoreItem
                    || stack.getItem() instanceof PhysicalItems.GeigerCounterItem) {
                return InteractionResult.TRY_WITH_EMPTY_HAND;
            }
            if (!player.isShiftKeyDown() && !stack.isEmpty()
                    && level.getBlockEntity(pos) instanceof PhysicalBlockEntities.PhysicalMachineBlockEntity mbe
                    && mbe.canPlaceItem(0, stack)) {
                if (level.isClientSide()) return InteractionResult.SUCCESS;
                if (player instanceof ServerPlayer sp && mbe.tryDirectFeed(sp, stack)) {
                    return InteractionResult.CONSUME;
                }
            }
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        }

        @Override
        protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
            if (level.isClientSide()) return InteractionResult.SUCCESS;
            if (player.isShiftKeyDown() && level instanceof ServerLevel sl && player instanceof ServerPlayer sp
                    && level.getBlockEntity(pos) instanceof PhysicalBlockEntities.PhysicalMachineBlockEntity mbe) {
                if ("electromagnet".equals(machineKind)) {
                    long now = sl.getGameTime();
                    long until = sp.getPersistentData().getLongOr("earth_phys_em_cd", 0L);
                    if (now < until) {
                        sp.sendOverlayMessage(Component.translatable("msg.earth_physical_sciences.ability_cooldown", Math.max(1L, (until - now + 19L) / 20L)));
                        return InteractionResult.CONSUME;
                    }
                    final int cost = 400;
                    if (mbe.getEnergyStored() < cost) {
                        sp.sendOverlayMessage(Component.translatable("msg.earth_physical_sciences.need_power", cost, mbe.getEnergyStored()));
                        sl.playSound(null, pos, SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.BLOCKS, 0.5F, 0.7F);
                        return InteractionResult.CONSUME;
                    }
                    mbe.extractEnergy(cost, false);
                    mbe.syncToClient();
                    sp.getPersistentData().putLong("earth_phys_em_cd", now + 240L);
                    double radius = 12.0D * PhysicalScienceMath.ratingRatio(mbe.getDeviceQuality().grade());
                    var drops = sl.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(radius));
                    int pulled = 0;
                    for (ItemEntity item : drops) {
                        item.setPos(sp.getX(), sp.getY() + 0.35D, sp.getZ());
                        item.setNoPickUpDelay();
                        pulled++;
                    }
                    sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, pos.getX() + 0.5D, pos.getY() + 0.9D, pos.getZ() + 0.5D, 18, 0.5D, 0.4D, 0.5D, 0.1D);
                    sl.playSound(null, pos, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 0.7F, 1.45F);
                    sp.sendOverlayMessage(Component.translatable("msg.earth_physical_sciences.em_pull", pulled, (int) Math.round(radius)));
                    return InteractionResult.CONSUME;
                } else if ("vacuum_furnace".equals(machineKind)) {
                    long now = sl.getGameTime();
                    long until = sp.getPersistentData().getLongOr("earth_phys_vf_cd", 0L);
                    if (now < until) {
                        sp.sendOverlayMessage(Component.translatable("msg.earth_physical_sciences.ability_cooldown", Math.max(1L, (until - now + 19L) / 20L)));
                        return InteractionResult.CONSUME;
                    }
                    int tempK = mbe.getAuxMetric();
                    boolean vac = mbe.hasAdjacentVacuumPort();
                    if (mbe.quenchVacuumFurnace()) {
                        sp.getPersistentData().putLong("earth_phys_vf_cd", now + 300L);
                        sl.sendParticles(ParticleTypes.SMOKE, pos.getX() + 0.5D, pos.getY() + 1.0D, pos.getZ() + 0.5D, 16, 0.35D, 0.25D, 0.35D, 0.04D);
                        sl.playSound(null, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.7F, 1.2F);
                        sp.sendOverlayMessage(Component.translatable("msg.earth_physical_sciences.vf_quench", tempK, mbe.getAuxMetric()).withStyle(ChatFormatting.GOLD));
                    } else {
                        Component vacLabel = Component.translatable(vac
                                ? "msg.earth_physical_sciences.vac_sealed"
                                : "msg.earth_physical_sciences.vac_missing");
                        sp.sendOverlayMessage(Component.translatable("msg.earth_physical_sciences.vf_status", tempK, vacLabel).withStyle(ChatFormatting.AQUA));
                    }
                    return InteractionResult.CONSUME;
                } else if ("cryocooler".equals(machineKind)) {
                    long now = sl.getGameTime();
                    long until = sp.getPersistentData().getLongOr("earth_phys_cryo_cd", 0L);
                    if (now < until) {
                        sp.sendOverlayMessage(Component.translatable("msg.earth_physical_sciences.ability_cooldown", Math.max(1L, (until - now + 19L) / 20L)));
                        return InteractionResult.CONSUME;
                    }
                    final int cost = 600;
                    if (mbe.getEnergyStored() < cost) {
                        sp.sendOverlayMessage(Component.translatable("msg.earth_physical_sciences.need_power", cost, mbe.getEnergyStored()));
                        sl.playSound(null, pos, SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.BLOCKS, 0.5F, 0.7F);
                        return InteractionResult.CONSUME;
                    }
                    mbe.extractEnergy(cost, false);
                    mbe.syncToClient();
                    sp.getPersistentData().putLong("earth_phys_cryo_cd", now + 360L);
                    sp.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 600, 0));
                    int firesOut = 0;
                    for (BlockPos fp : BlockPos.betweenClosed(pos.offset(-2, -1, -2), pos.offset(2, 2, 2))) {
                        if (sl.getBlockState(fp).getBlock() instanceof BaseFireBlock) {
                            sl.setBlock(fp, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                            firesOut++;
                        }
                    }
                    int chilled = 0;
                    for (Monster mob : sl.getEntitiesOfClass(Monster.class, new AABB(pos).inflate(8.0D))) {
                        mob.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 160, 1));
                        mob.hurtServer(sl, sl.damageSources().freeze(), 3.0F);
                        sl.sendParticles(ParticleTypes.SNOWFLAKE, mob.getX(), mob.getY() + 1.0D, mob.getZ(), 8, 0.25D, 0.4D, 0.25D, 0.03D);
                        chilled++;
                    }
                    sl.sendParticles(ParticleTypes.SNOWFLAKE, pos.getX() + 0.5D, pos.getY() + 0.9D, pos.getZ() + 0.5D, 28, 1.2D, 0.5D, 1.2D, 0.05D);
                    sl.playSound(null, pos, SoundEvents.POWDER_SNOW_BREAK, SoundSource.BLOCKS, 0.9F, 1.25F);
                    sp.sendOverlayMessage(Component.translatable("msg.earth_physical_sciences.cryo_cool", chilled, firesOut));
                    return InteractionResult.CONSUME;
                } else if ("zone_refiner".equals(machineKind)) {
                    int nextPasses = mbe.cycleZoneRefinerPasses();
                    double nines = PhysicalMachineMechanics.zoneRefinerPurityNines(nextPasses, mbe.getDeviceQuality().grade());
                    String grade = PhysicalMachineMechanics.zoneRefinerOutputGrade(nextPasses, mbe.getDeviceQuality().grade());
                    sl.sendParticles(ParticleTypes.WAX_ON, pos.getX() + 0.5D, pos.getY() + 0.95D, pos.getZ() + 0.5D, 8, 0.22D, 0.15D, 0.22D, 0.02D);
                    sl.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.65F, 1.1F + nextPasses * 0.1F);
                    sp.sendOverlayMessage(Component.translatable(
                            "msg.earth_physical_sciences.zone_passes", nextPasses, String.format(java.util.Locale.ROOT, "%.1fN", nines), grade)
                            .withStyle(ChatFormatting.AQUA));
                    return InteractionResult.CONSUME;
                } else if ("wafer_fab".equals(machineKind)) {
                    int tier = mbe.measureCleanroomTier();
                    double yieldPct = PhysicalScienceMath.calculateWaferYield(tier, 7.0D, true) * 100.0D;
                    int toBonus = 3 - (mbe.getBatchCounter() % 3);
                    sl.sendParticles(ParticleTypes.END_ROD, pos.getX() + 0.5D, pos.getY() + 1.0D, pos.getZ() + 0.5D, 12, 0.35D, 0.2D, 0.35D, 0.02D);
                    sl.playSound(null, pos, SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.BLOCKS, 0.6F, 1.45F);
                    sp.sendOverlayMessage(Component.translatable(
                            "msg.earth_physical_sciences.wafer_iso", tier, (int) Math.round(yieldPct), toBonus)
                            .withStyle(tier >= 3 ? ChatFormatting.GREEN : ChatFormatting.AQUA));
                    return InteractionResult.CONSUME;
                } else if ("isotope_separator".equals(machineKind)) {
                    long now = sl.getGameTime();
                    long until = sp.getPersistentData().getLongOr("earth_phys_iso_cd", 0L);
                    if (now < until) {
                        sp.sendOverlayMessage(Component.translatable("msg.earth_physical_sciences.ability_cooldown", Math.max(1L, (until - now + 19L) / 20L)));
                        return InteractionResult.CONSUME;
                    }
                    final int cost = 250;
                    if (mbe.getEnergyStored() < cost) {
                        sp.sendOverlayMessage(Component.translatable("msg.earth_physical_sciences.need_power", cost, mbe.getEnergyStored()));
                        sl.playSound(null, pos, SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.BLOCKS, 0.5F, 0.7F);
                        return InteractionResult.CONSUME;
                    }
                    mbe.extractEnergy(cost, false);
                    int rpm = mbe.boostCentrifugeRpm();
                    sp.getPersistentData().putLong("earth_phys_iso_cd", now + 200L);
                    sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, pos.getX() + 0.5D, pos.getY() + 0.95D, pos.getZ() + 0.5D, 16, 0.35D, 0.25D, 0.35D, 0.06D);
                    sl.playSound(null, pos, SoundEvents.BEACON_AMBIENT, SoundSource.BLOCKS, 0.65F, 1.65F);
                    sp.sendOverlayMessage(Component.translatable("msg.earth_physical_sciences.iso_spin_boost", rpm).withStyle(ChatFormatting.AQUA));
                    return InteractionResult.CONSUME;
                } else if ("cyclotron".equals(machineKind)) {
                    long now = sl.getGameTime();
                    long until = sp.getPersistentData().getLongOr("earth_phys_cyc_cd", 0L);
                    if (now < until) {
                        sp.sendOverlayMessage(Component.translatable("msg.earth_physical_sciences.ability_cooldown", Math.max(1L, (until - now + 19L) / 20L)));
                        return InteractionResult.CONSUME;
                    }
                    final int cost = 800;
                    if (mbe.getEnergyStored() < cost) {
                        sp.sendOverlayMessage(Component.translatable("msg.earth_physical_sciences.need_power", cost, mbe.getEnergyStored()));
                        sl.playSound(null, pos, SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.BLOCKS, 0.5F, 0.7F);
                        return InteractionResult.CONSUME;
                    }
                    int boosted = 0;
                    for (BlockPos np : BlockPos.betweenClosed(pos.offset(-4, -2, -4), pos.offset(4, 2, 4))) {
                        if (np.equals(pos)) continue;
                        BlockEntity nbe = sl.getBlockEntity(np);
                        if (nbe instanceof PhysicalBlockEntities.PhysicalMachineBlockEntity target) {
                            boolean did = target.superchargeProgress(Math.max(20, target.getMaxProgressValue() * 3 / 10));
                            int added = target.receiveEnergy(300, false);
                            if (did || added > 0) {
                                target.syncToClient();
                                sl.sendParticles(ParticleTypes.END_ROD, np.getX() + 0.5D, np.getY() + 0.95D, np.getZ() + 0.5D, 8, 0.2D, 0.2D, 0.2D, 0.03D);
                                boosted++;
                            }
                        } else if (nbe instanceof EnergyStorage es && es.canInsert()) {
                            long ins = es.insert(300L, false);
                            if (ins > 0L) {
                                sl.sendParticles(ParticleTypes.END_ROD, np.getX() + 0.5D, np.getY() + 0.95D, np.getZ() + 0.5D, 8, 0.2D, 0.2D, 0.2D, 0.03D);
                                boosted++;
                            }
                        }
                    }
                    if (boosted == 0) {
                        sp.sendOverlayMessage(Component.translatable("msg.earth_physical_sciences.cyclotron_no_targets"));
                        sl.playSound(null, pos, SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.BLOCKS, 0.5F, 0.75F);
                        return InteractionResult.CONSUME;
                    }
                    mbe.extractEnergy(cost, false);
                    mbe.syncToClient();
                    sp.getPersistentData().putLong("earth_phys_cyc_cd", now + 400L);
                    sl.sendParticles(ParticleTypes.END_ROD, pos.getX() + 0.5D, pos.getY() + 1.0D, pos.getZ() + 0.5D, 24, 0.6D, 0.45D, 0.6D, 0.08D);
                    sl.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.9F, 1.35F);
                    sp.sendOverlayMessage(Component.translatable("msg.earth_physical_sciences.cyclotron_overdrive", boosted));
                    return InteractionResult.CONSUME;
                }
            }
            BlockEntity be = level.getBlockEntity(pos);
            if (be instanceof PhysicalBlockEntities.PhysicalMachineBlockEntity mbe && player instanceof ServerPlayer sp) {
                if (hasMenu) {
                    sp.openMenu(mbe, pos);
                    return InteractionResult.CONSUME;
                }
            }
            return InteractionResult.PASS;
        }
    }

    public static class SuperconductingCableBlock extends Block implements EntityBlock {
        private static final VoxelShape CABLE_SHAPE = Block.box(4.0D, 4.0D, 4.0D, 12.0D, 12.0D, 12.0D);

        @Override
        protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
            return CABLE_SHAPE;
        }

        public static final BooleanProperty COOLED = BooleanProperty.create("cooled");

        public SuperconductingCableBlock(BlockBehaviour.Properties properties) {
            super(properties);
            this.registerDefaultState(this.stateDefinition.any().setValue(COOLED, false));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            builder.add(COOLED);
        }

        @Override
        public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
            return new PhysicalBlockEntities.PhysicalMachineBlockEntity(pos, state);
        }

        @Override
        public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
            if (level.isClientSide()) return null;
            return type == EarthPhysicalSciences.PHYSICAL_MACHINE_BE.get()
                    ? (lvl, pos, st, be) -> ((PhysicalBlockEntities.PhysicalMachineBlockEntity) be).serverTick()
                    : null;
        }

        public static int getCapacity(BlockState state) {
            return PhysicalScienceMath.superconductingCableCapacity(state.getValue(COOLED));
        }

        public static double getLossPerBlock(BlockState state) {
            return PhysicalScienceMath.superconductingCableLoss(state.getValue(COOLED));
        }
    }

    public static class PhotovoltaicPanelBlock extends BaseMachineBlock {
        public PhotovoltaicPanelBlock(BlockBehaviour.Properties p) { super(p, "photovoltaic_panel", true); }
    }
    public static class VacuumPumpBlock extends BaseMachineBlock {
        public VacuumPumpBlock(BlockBehaviour.Properties p) { super(p, "vacuum_pump", true); }
    }
    public static class VacuumFurnaceBlock extends BaseMachineBlock {
        public VacuumFurnaceBlock(BlockBehaviour.Properties p) { super(p, "vacuum_furnace", true); }
    }
    public static class CryocoolerBlock extends BaseMachineBlock {
        public CryocoolerBlock(BlockBehaviour.Properties p) { super(p, "cryocooler", true); }
    }
    public static class ZoneRefinerBlock extends BaseMachineBlock {
        public ZoneRefinerBlock(BlockBehaviour.Properties p) { super(p, "zone_refiner", true); }
    }
    public static class WaferFabBlock extends BaseMachineBlock {
        public WaferFabBlock(BlockBehaviour.Properties p) { super(p, "wafer_fab", true); }
    }
    public static class IsotopeSeparatorBlock extends BaseMachineBlock {
        public IsotopeSeparatorBlock(BlockBehaviour.Properties p) { super(p, "isotope_separator", true); }
    }
    public static class CyclotronBlock extends BaseMachineBlock {
        public CyclotronBlock(BlockBehaviour.Properties p) { super(p, "cyclotron", true); }
    }
    public static class ElectromagnetBlock extends BaseMachineBlock {
        public ElectromagnetBlock(BlockBehaviour.Properties p) { super(p, "electromagnet", true); }
    }
}
