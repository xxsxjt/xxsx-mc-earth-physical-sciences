package com.xxsx.earth.physics;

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

        public String getMachineKind() {
            return machineKind;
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
