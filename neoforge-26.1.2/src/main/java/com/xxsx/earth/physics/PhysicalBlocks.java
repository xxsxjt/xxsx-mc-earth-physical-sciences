package com.xxsx.earth.physics;

import net.minecraft.ChatFormatting;
import net.minecraft.core.Direction;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import com.xxsx.earth.lore.api.LoreMachines;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;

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
            } else if ("electromagnet".equals(machineKind)) {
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
        protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
            if (level.isClientSide()) return InteractionResult.SUCCESS;
            if (player.isShiftKeyDown() && level instanceof ServerLevel sl && player instanceof ServerPlayer sp) {
                if ("electromagnet".equals(machineKind)) {
                    long now = sl.getGameTime();
                    long until = sp.getPersistentData().getLongOr("earth_phys_em_cd", 0L);
                    if (now < until) {
                        sp.sendOverlayMessage(Component.translatable("msg.earth_physical_sciences.ability_cooldown", Math.max(1L, (until - now + 19L) / 20L)));
                        return InteractionResult.CONSUME;
                    }
                    sp.getPersistentData().putLong("earth_phys_em_cd", now + 100L);
                    var drops = sl.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(14.0D));
                    int pulled = 0;
                    for (ItemEntity item : drops) {
                        item.setPos(sp.getX(), sp.getY() + 0.4D, sp.getZ());
                        item.setNoPickUpDelay();
                        pulled++;
                    }
                    sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, pos.getX() + 0.5D, pos.getY() + 0.9D, pos.getZ() + 0.5D, 18, 0.5D, 0.4D, 0.5D, 0.1D);
                    sl.playSound(null, pos, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 0.7F, 1.45F);
                    sp.sendSystemMessage(Component.translatable("msg.earth_physical_sciences.em_pull", pulled).withStyle(ChatFormatting.AQUA));
                    return InteractionResult.CONSUME;
                } else if ("cryocooler".equals(machineKind)) {
                    long now = sl.getGameTime();
                    long until = sp.getPersistentData().getLongOr("earth_phys_cryo_cd", 0L);
                    if (now < until) {
                        sp.sendOverlayMessage(Component.translatable("msg.earth_physical_sciences.ability_cooldown", Math.max(1L, (until - now + 19L) / 20L)));
                        return InteractionResult.CONSUME;
                    }
                    sp.getPersistentData().putLong("earth_phys_cryo_cd", now + 900L);
                    sp.clearFire();
                    sp.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 1200, 0));
                    sl.sendParticles(ParticleTypes.SNOWFLAKE, pos.getX() + 0.5D, pos.getY() + 0.9D, pos.getZ() + 0.5D, 24, 0.5D, 0.5D, 0.5D, 0.05D);
                    sl.playSound(null, pos, SoundEvents.GLASS_BREAK, SoundSource.BLOCKS, 0.5F, 1.6F);
                    sp.sendSystemMessage(Component.translatable("msg.earth_physical_sciences.cryo_cool").withStyle(ChatFormatting.AQUA));
                    return InteractionResult.CONSUME;
                } else if ("cyclotron".equals(machineKind)) {
                    long now = sl.getGameTime();
                    long until = sp.getPersistentData().getLongOr("earth_phys_cyc_cd", 0L);
                    if (now < until) {
                        sp.sendOverlayMessage(Component.translatable("msg.earth_physical_sciences.ability_cooldown", Math.max(1L, (until - now + 19L) / 20L)));
                        return InteractionResult.CONSUME;
                    }
                    sp.getPersistentData().putLong("earth_phys_cyc_cd", now + 600L);
                    sp.addEffect(new MobEffectInstance(MobEffects.HASTE, 600, 1));
                    sp.addEffect(new MobEffectInstance(MobEffects.SPEED, 600, 0));
                    sl.sendParticles(ParticleTypes.END_ROD, pos.getX() + 0.5D, pos.getY() + 1.0D, pos.getZ() + 0.5D, 20, 0.45D, 0.45D, 0.45D, 0.08D);
                    sl.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.9F, 1.35F);
                    sp.sendSystemMessage(Component.translatable("msg.earth_physical_sciences.cyclotron_overdrive").withStyle(ChatFormatting.LIGHT_PURPLE));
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

    public static class SuperconductingCableBlock extends Block {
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
