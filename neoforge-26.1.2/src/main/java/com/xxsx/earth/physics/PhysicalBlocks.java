package com.xxsx.earth.physics;

import com.xxsx.earth.lore.api.LoreMachines;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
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
