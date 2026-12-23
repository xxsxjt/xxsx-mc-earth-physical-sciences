package com.xxsx.earth.physics;

import com.xxsx.earth.core.api.v1.EarthCoreApi;
import com.xxsx.earth.core.energy.EnergyRegistry;
import com.xxsx.earth.core.energy.EnergyStorage;
import com.xxsx.earth.core.energy.EnergyTransferResult;
import com.xxsx.earth.physics.PhysicalMachineRecipeCatalog.IngredientSlot;
import com.xxsx.earth.physics.PhysicalMachineRecipeCatalog.MachineRecipe;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jetbrains.annotations.Nullable;

public final class PhysicalBlockEntities {
    private PhysicalBlockEntities() {}

    public static final int FAULT_IDLE = 0;
    public static final int FAULT_RUNNING = 1;
    public static final int FAULT_NO_POWER = 2;
    public static final int FAULT_VACUUM_LOST = 3;
    public static final int FAULT_LORE_LOCKED = 4;
    public static final int FAULT_OUTPUT_FULL = 5;

    public static ItemStack stackForId(String id, int count) {
        if (id == null || id.isBlank() || count <= 0) return ItemStack.EMPTY;
        Identifier rl = Identifier.tryParse(id);
        if (rl == null || !BuiltInRegistries.ITEM.containsKey(rl)) return ItemStack.EMPTY;
        Item item = BuiltInRegistries.ITEM.getValue(rl);
        return item == Items.AIR ? ItemStack.EMPTY : new ItemStack(item, count);
    }

    public static class PhysicalMachineBlockEntity extends BlockEntity implements MenuProvider, EnergyStorage, WorldlyContainer {
        private static final int[] SLOTS_INPUT = { 0, 1, 2 };
        private static final int[] SLOTS_OUTPUT = { 3, 4, 5 };

        @Override
        public int[] getSlotsForFace(Direction side) {
            return side == Direction.DOWN ? SLOTS_OUTPUT : SLOTS_INPUT;
        }

        @Override
        public boolean canPlaceItem(int index, ItemStack stack) {
            if (index < 0 || index >= 3 || stack.isEmpty()) return false;
            String itemId = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
            return PhysicalMachineMechanics.isValidInputForMachine(getMachineKind(), itemId);
        }

        @Override
        public boolean canPlaceItemThroughFace(int index, ItemStack stack, @Nullable Direction direction) {
            return direction != Direction.DOWN && canPlaceItem(index, stack);
        }

        @Override
        public boolean canTakeItemThroughFace(int index, ItemStack stack, Direction direction) {
            return direction == Direction.DOWN && index >= 3 && index < 6 && !stack.isEmpty();
        }

        private final SimpleContainer items = new SimpleContainer(6) {
            @Override
            public void setChanged() {
                super.setChanged();
                PhysicalMachineBlockEntity.this.setChanged();
            }
        };

        private int energyStored = 0;
        private int maxEnergy = 400000;
        private PhysicalComponents.DeviceQualityData deviceQuality = PhysicalComponents.DeviceQualityData.DEFAULT;
        private String ownerUuid = "";
        private String fault = "";
        private int faultCode = FAULT_IDLE;
        private int progress = 0;
        private int maxProgress = 200;
        private int passes = 1;
        private int auxMetric = 0;
        private boolean auxInitialized = false;
        private int batchCounter = 0;

        private final ContainerData data = new ContainerData() {
            @Override
            public int get(int index) {
                return switch (index) {
                    case 0 -> progress;
                    case 1 -> maxProgress;
                    case 2 -> energyStored;
                    case 3 -> maxEnergy;
                    case 4 -> faultCode;
                    case 5 -> PhysicalMachineMechanics.kindToId(getMachineKind());
                    case 6 -> getAuxMetric();
                    default -> 0;
                };
            }

            @Override
            public void set(int index, int value) {
                if (index == 0) progress = value;
                else if (index == 1) maxProgress = value;
                else if (index == 2) energyStored = value;
                else if (index == 3) maxEnergy = value;
                else if (index == 4) faultCode = value;
                else if (index == 6) auxMetric = value;
            }

            @Override
            public int getCount() { return PhysicalMenus.DATA_COUNT; }
        };

        public PhysicalMachineBlockEntity(BlockPos pos, BlockState state) {
            super(EarthPhysicalSciences.PHYSICAL_MACHINE_BE.get(), pos, state);
            this.auxMetric = PhysicalMachineMechanics.initialAuxMetric(getMachineKind());
            this.auxInitialized = true;
        }

        private void ensureAuxInitialized() {
            if (!auxInitialized) {
                auxMetric = PhysicalMachineMechanics.initialAuxMetric(getMachineKind());
                auxInitialized = true;
            }
        }

        public ItemStack getDisplayItem() {
            for (int i = 0; i < items.getContainerSize(); i++) {
                ItemStack s = items.getItem(i);
                if (!s.isEmpty()) return s;
            }
            return ItemStack.EMPTY;
        }

        public int getProgressValue() { return progress; }
        public int getMaxProgressValue() { return Math.max(1, maxProgress); }
        public int getFaultCode() { return faultCode; }
        public int getPasses() { return PhysicalMachineMechanics.clampPasses(passes); }
        public int getBatchCounter() { return batchCounter; }

        public int getAuxMetric() {
            ensureAuxInitialized();
            if ("zone_refiner".equals(getMachineKind())) {
                return (int) Math.round(PhysicalMachineMechanics.zoneRefinerPurityNines(passes, deviceQuality.grade()));
            }
            return auxMetric;
        }

        public int cycleZoneRefinerPasses() {
            this.passes = PhysicalMachineMechanics.nextPasses(this.passes);
            this.auxMetric = (int) Math.round(PhysicalMachineMechanics.zoneRefinerPurityNines(this.passes, deviceQuality.grade()));
            this.setChanged();
            this.syncToClient();
            return this.passes;
        }

        public int boostCentrifugeRpm() {
            this.auxMetric = PhysicalMachineMechanics.boostCentrifugeRpm(this.auxMetric);
            this.setChanged();
            this.syncToClient();
            return this.auxMetric;
        }

        public boolean quenchVacuumFurnace() {
            ensureAuxInitialized();
            if (auxMetric < 1100) return false;
            auxMetric = Math.max(PhysicalMachineMechanics.FURNACE_AMBIENT_K, auxMetric - 500);
            receiveEnergy(150, false);
            setChanged();
            syncToClient();
            return true;
        }

        /** Physical direct feeding from player right-click into input slots 0..2 respecting strict filter. */
        public boolean tryDirectFeed(ServerPlayer sp, ItemStack held) {
            if (held.isEmpty() || !canPlaceItem(0, held)) return false;
            int insertedTotal = 0;
            // First try merging with matching stacks
            for (int slot = 0; slot < 3 && !held.isEmpty(); slot++) {
                ItemStack existing = items.getItem(slot);
                if (!existing.isEmpty() && ItemStack.isSameItemSameComponents(existing, held)) {
                    int space = existing.getMaxStackSize() - existing.getCount();
                    if (space > 0) {
                        int move = Math.min(space, held.getCount());
                        existing.grow(move);
                        held.shrink(move);
                        insertedTotal += move;
                    }
                }
            }
            // Next try empty input slots
            for (int slot = 0; slot < 3 && !held.isEmpty(); slot++) {
                if (items.getItem(slot).isEmpty()) {
                    int move = Math.min(held.getMaxStackSize(), held.getCount());
                    ItemStack placed = held.copy();
                    placed.setCount(move);
                    items.setItem(slot, placed);
                    held.shrink(move);
                    insertedTotal += move;
                }
            }
            if (insertedTotal > 0) {
                setChanged();
                syncToClient();
                if (level instanceof ServerLevel sl) {
                    sl.playSound(null, worldPosition, SoundEvents.ITEM_FRAME_ADD_ITEM, SoundSource.BLOCKS, 0.7F, 1.15F);
                    sl.sendParticles(ParticleTypes.HAPPY_VILLAGER,
                            worldPosition.getX() + 0.5D, worldPosition.getY() + 0.95D, worldPosition.getZ() + 0.5D,
                            4, 0.2D, 0.15D, 0.2D, 0.02D);
                }
                sp.sendOverlayMessage(Component.translatable(
                        "msg.earth_physical_sciences.direct_feed",
                        insertedTotal, getDisplayName()).withStyle(ChatFormatting.AQUA));
                return true;
            }
            return false;
        }

        public void syncToClient() {
            if (level != null && !level.isClientSide()) {
                level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
                level.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
            }
        }

        @Override
        public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
            return saveWithoutMetadata(registries);
        }

        @Nullable
        @Override
        public Packet<ClientGamePacketListener> getUpdatePacket() {
            return ClientboundBlockEntityDataPacket.create(this);
        }

        @Override
        public void preRemoveSideEffects(BlockPos pos, BlockState state) {
            if (level != null && !level.isClientSide()) {
                Containers.dropContents(level, pos, items);
            }
            super.preRemoveSideEffects(pos, state);
        }

        @Override public int getContainerSize() { return items.getContainerSize(); }
        @Override public boolean isEmpty() { return items.isEmpty(); }
        @Override public ItemStack getItem(int slot) { return items.getItem(slot); }
        @Override public ItemStack removeItem(int slot, int amount) { ItemStack r = items.removeItem(slot, amount); syncToClient(); return r; }
        @Override public ItemStack removeItemNoUpdate(int slot) { return items.removeItemNoUpdate(slot); }
        @Override public void setItem(int slot, ItemStack stack) { items.setItem(slot, stack); syncToClient(); }
        @Override public boolean stillValid(Player player) { return Container.stillValidBlockEntity(this, player); }
        @Override public void clearContent() { items.clearContent(); syncToClient(); }

        public String getMachineKind() {
            if (getBlockState().getBlock() instanceof PhysicalBlocks.BaseMachineBlock b) {
                return b.getMachineKind();
            }
            if (getBlockState().getBlock() instanceof PhysicalBlocks.SuperconductingCableBlock) {
                return "superconducting_cable";
            }
            return "machine";
        }

        public boolean superchargeProgress(int bonusTicks) {
            if (bonusTicks <= 0 || maxProgress <= 1 || progress <= 0 || progress >= maxProgress) {
                return false;
            }
            progress = Math.min(maxProgress - 1, progress + bonusTicks);
            syncToClient();
            return true;
        }

        public void setOwnerUuid(String ownerUuid) {
            this.ownerUuid = ownerUuid == null ? "" : ownerUuid;
            setChanged();
        }

        public void setDeviceQuality(PhysicalComponents.DeviceQualityData q) {
            this.deviceQuality = q == null ? PhysicalComponents.DeviceQualityData.DEFAULT : q;
            setChanged();
        }

        public PhysicalComponents.DeviceQualityData getDeviceQuality() { return deviceQuality; }

        @Override public String energyTypeId() { return EnergyRegistry.ELECTRICAL_CHARGE_ID; }
        @Override public long stored() { return energyStored; }
        @Override public long capacity() { return maxEnergy; }

        @Override
        public boolean canInsert() {
            return PhysicalMachineMechanics.canMachineInsertEnergy(getMachineKind());
        }

        @Override
        public boolean canExtract() {
            return PhysicalMachineMechanics.canMachineExtractEnergy(getMachineKind());
        }

        @Override
        public long insert(long maxAmount, boolean simulate) {
            if (maxAmount <= 0L || !canInsert()) return 0L;
            return receiveEnergy((int) Math.min(Integer.MAX_VALUE, maxAmount), simulate);
        }

        @Override
        public long extract(long maxAmount, boolean simulate) {
            if (maxAmount <= 0L || !canExtract()) return 0L;
            return extractEnergy((int) Math.min(Integer.MAX_VALUE, maxAmount), simulate);
        }

        public int getEnergyStored() { return energyStored; }
        public int getEnergyCapacity() { return maxEnergy; }
        public int getMaxEnergy() { return maxEnergy; }

        public int receiveEnergy(int amount, boolean simulate) {
            int accepted = Math.max(0, Math.min(amount, maxEnergy - energyStored));
            if (!simulate && accepted > 0) {
                energyStored += accepted;
                setChanged();
            }
            return accepted;
        }

        public int extractEnergy(int amount, boolean simulate) {
            int extracted = Math.max(0, Math.min(amount, energyStored));
            if (!simulate && extracted > 0) {
                energyStored -= extracted;
                setChanged();
            }
            return extracted;
        }

        private void pullAdjacentElectricalCharge(int maxPull) {
            if (level == null || maxPull <= 0 || energyStored >= maxEnergy) return;
            long remaining = Math.min(maxPull, maxEnergy - energyStored);
            for (Direction dir : Direction.values()) {
                if (remaining <= 0L) break;
                BlockEntity adj = level.getBlockEntity(worldPosition.relative(dir));
                if (adj instanceof EnergyStorage src && src != this) {
                    String srcKind = (adj instanceof PhysicalMachineBlockEntity other) ? other.getMachineKind() : null;
                    if (!PhysicalMachineMechanics.canPullElectricalSource(
                            src.canExtract(), src.energyTypeId(), EnergyRegistry.ELECTRICAL_CHARGE_ID, srcKind)) {
                        continue;
                    }
                    EnergyTransferResult res = EarthCoreApi.energyTransfer().transferDirect(src, this, remaining, false);
                    if (res.allowed() && res.targetInserted() > 0L) {
                        remaining -= res.targetInserted();
                    }
                }
            }
        }

        private boolean consumeEnergy(int eou) {
            if (eou <= 0) return true;
            if (level != null && energyStored < maxEnergy) {
                pullAdjacentElectricalCharge(Math.min(Math.max(eou * 4, 64), maxEnergy - energyStored));
            }
            if (energyStored >= eou) {
                energyStored -= eou;
                setChanged();
                return true;
            }
            return false;
        }

        public String getFault() { return fault; }
        public SimpleContainer getItems() { return items; }

        public boolean hasAdjacentVacuumPort() {
            if (level == null) return false;
            for (Direction dir : Direction.values()) {
                BlockEntity adj = level.getBlockEntity(worldPosition.relative(dir));
                if (adj instanceof PhysicalMachineBlockEntity mbe && "vacuum_pump".equals(mbe.getMachineKind())) {
                    if (mbe.getEnergyStored() >= 5 || mbe.progress > 0) return true;
                }
            }
            return false;
        }

        public int countAdjacentIceSinks() {
            if (level == null) return 0;
            int count = 0;
            for (Direction dir : Direction.values()) {
                Block b = level.getBlockState(worldPosition.relative(dir)).getBlock();
                if (b == Blocks.ICE || b == Blocks.PACKED_ICE || b == Blocks.BLUE_ICE || b == Blocks.SNOW_BLOCK) {
                    count++;
                }
            }
            return count;
        }

        public int countAdjacentMagneticBoosters() {
            if (level == null) return 0;
            int count = 0;
            for (Direction dir : Direction.values()) {
                BlockState st = level.getBlockState(worldPosition.relative(dir));
                if (st.getBlock() instanceof PhysicalBlocks.ElectromagnetBlock) {
                    count++;
                } else if (st.getBlock() instanceof PhysicalBlocks.SuperconductingCableBlock
                        && st.getValue(PhysicalBlocks.SuperconductingCableBlock.COOLED)) {
                    count++;
                }
            }
            return count;
        }

        public int measureCleanroomTier() {
            if (level == null) return 0;
            int clean = 0;
            int dirty = 0;
            for (BlockPos p : BlockPos.betweenClosed(worldPosition.offset(-1, -1, -1), worldPosition.offset(1, 2, 1))) {
                if (p.equals(worldPosition)) continue;
                BlockState st = level.getBlockState(p);
                if (st.isAir()) continue;
                Block b = st.getBlock();
                String id = BuiltInRegistries.BLOCK.getKey(b).getPath();
                if (id.contains("dirt") || id.contains("mud") || id.contains("sand") || id.contains("gravel") || id.contains("mycelium")) {
                    dirty++;
                } else if (id.contains("glass") || id.contains("iron") || id.contains("quartz") || id.contains("copper")
                        || b instanceof PhysicalBlocks.BaseMachineBlock || b instanceof PhysicalBlocks.SuperconductingCableBlock) {
                    clean++;
                }
            }
            return PhysicalMachineMechanics.computeCleanroomTier(clean, dirty);
        }

        public void serverTick() {
            if (!(level instanceof ServerLevel sl)) return;
            ensureAuxInitialized();
            String kind = getMachineKind();
            if ("photovoltaic_panel".equals(kind)) {
                boolean day = sl.isBrightOutside();
                if (day && sl.canSeeSky(worldPosition.above())) {
                    double ratio = PhysicalScienceMath.ratingRatio(deviceQuality.grade());
                    int out = (int) Math.round(30 * ratio * (sl.isRaining() ? 0.3 : 1.0));
                    receiveEnergy(out, false);
                    auxMetric = out;
                    faultCode = FAULT_RUNNING;
                } else {
                    auxMetric = 0;
                    faultCode = FAULT_IDLE;
                }
                if (energyStored > 0) {
                    long budget = Math.min(120L, energyStored);
                    for (Direction dir : Direction.values()) {
                        if (budget <= 0L) break;
                        BlockEntity adj = sl.getBlockEntity(worldPosition.relative(dir));
                        if (adj instanceof EnergyStorage target && target != this && target.canInsert()
                                && EnergyRegistry.ELECTRICAL_CHARGE_ID.equals(target.energyTypeId())) {
                            EnergyTransferResult tr = EarthCoreApi.energyTransfer().transferDirect(this, target, budget, false);
                            if (tr.allowed() && tr.targetInserted() > 0L) {
                                budget -= tr.targetInserted();
                            }
                        }
                    }
                }
                return;
            }
            if ("superconducting_cable".equals(kind)) {
                if (energyStored < maxEnergy) {
                    long want = Math.min(400L, maxEnergy - energyStored);
                    for (Direction dir : Direction.values()) {
                        if (want <= 0L) break;
                        BlockEntity adj = sl.getBlockEntity(worldPosition.relative(dir));
                        if (adj instanceof EnergyStorage src && src != this && src.canExtract()
                                && EnergyRegistry.ELECTRICAL_CHARGE_ID.equals(src.energyTypeId())) {
                            if (adj instanceof PhysicalMachineBlockEntity other && "superconducting_cable".equals(other.getMachineKind())) {
                                if (other.energyStored <= this.energyStored + 1) continue;
                                long diff = (other.energyStored - this.energyStored) / 2L;
                                if (diff <= 0L) continue;
                                EnergyTransferResult tr = EarthCoreApi.energyTransfer().transferDirect(src, this, Math.min(want, diff), false);
                                if (tr.allowed() && tr.targetInserted() > 0L) want -= tr.targetInserted();
                            } else if (!src.canInsert() || (adj instanceof PhysicalMachineBlockEntity gen && "photovoltaic_panel".equals(gen.getMachineKind()))) {
                                EnergyTransferResult tr = EarthCoreApi.energyTransfer().transferDirect(src, this, want, false);
                                if (tr.allowed() && tr.targetInserted() > 0L) want -= tr.targetInserted();
                            }
                        }
                    }
                }
                if (energyStored > 0) {
                    long budget = Math.min(400L, energyStored);
                    for (Direction dir : Direction.values()) {
                        if (budget <= 0L) break;
                        BlockEntity adj = sl.getBlockEntity(worldPosition.relative(dir));
                        if (adj instanceof EnergyStorage target && target != this && target.canInsert()
                                && EnergyRegistry.ELECTRICAL_CHARGE_ID.equals(target.energyTypeId())) {
                            if (adj instanceof PhysicalMachineBlockEntity other) {
                                String okind = other.getMachineKind();
                                if ("photovoltaic_panel".equals(okind)) continue;
                                if ("superconducting_cable".equals(okind)) {
                                    if (this.energyStored <= other.energyStored + 1) continue;
                                    long diff = (this.energyStored - other.energyStored) / 2L;
                                    if (diff <= 0L) continue;
                                    EnergyTransferResult tr = EarthCoreApi.energyTransfer().transferDirect(this, target, Math.min(budget, diff), false);
                                    if (tr.allowed() && tr.targetInserted() > 0L) budget -= tr.targetInserted();
                                    continue;
                                }
                            }
                            EnergyTransferResult tr = EarthCoreApi.energyTransfer().transferDirect(this, target, budget, false);
                            if (tr.allowed() && tr.targetInserted() > 0L) budget -= tr.targetInserted();
                        }
                    }
                }
                auxMetric = getBlockState().getValue(PhysicalBlocks.SuperconductingCableBlock.COOLED) ? 1 : 0;
                faultCode = energyStored > 0 ? FAULT_RUNNING : FAULT_IDLE;
                return;
            }
            if ("vacuum_pump".equals(kind)) {
                if (consumeEnergy(5)) {
                    progress = (progress + 1) % 200;
                    auxMetric = 99;
                    fault = "";
                    faultCode = FAULT_RUNNING;
                } else {
                    progress = 0;
                    auxMetric = 0;
                    fault = "no_power";
                    faultCode = FAULT_NO_POWER;
                }
                return;
            }
            if ("electromagnet".equals(kind)) {
                auxMetric = energyStored >= 400 ? 100 : (energyStored * 100) / 400;
                faultCode = energyStored >= 400 ? FAULT_RUNNING : FAULT_IDLE;
                return;
            }
            if ("zone_refiner".equals(kind)) {
                if (!tickZoneRefinerPolysilicon(sl)) {
                    tickCatalogMachine(sl, kind);
                }
                return;
            }
            if (!PhysicalMachineRecipeCatalog.forMachineKind(kind).isEmpty()) {
                tickCatalogMachine(sl, kind);
            }
        }

        private void stepAuxMechanism(ServerLevel sl, String kind, boolean active, boolean hasVacuum, int envBonus) {
            long gt = sl.getGameTime();
            switch (kind) {
                case "vacuum_furnace" -> {
                    if (gt % 10L == 0L) {
                        auxMetric = PhysicalMachineMechanics.stepFurnaceTemp(auxMetric, active, hasVacuum);
                    }
                }
                case "cryocooler" -> {
                    if (gt % 10L == 0L) {
                        auxMetric = PhysicalMachineMechanics.stepCryoTemp(auxMetric, active, envBonus);
                    }
                }
                case "zone_refiner" -> auxMetric = (int) Math.round(
                        PhysicalMachineMechanics.zoneRefinerPurityNines(passes, deviceQuality.grade()));
                case "wafer_fab" -> {
                    if (gt % 20L == 0L) {
                        auxMetric = measureCleanroomTier();
                    }
                }
                case "isotope_separator" -> {
                    if (gt % 5L == 0L) {
                        auxMetric = PhysicalMachineMechanics.stepCentrifugeRpm(auxMetric, active);
                    }
                }
                case "cyclotron" -> {
                    if (gt % 10L == 0L) {
                        auxMetric = PhysicalMachineMechanics.stepCyclotronResonance(auxMetric, active, envBonus);
                    }
                }
                default -> {}
            }
        }

        private void emitRunningFeedback(ServerLevel sl, String kind) {
            if (sl.getGameTime() % 12L != 0L) return;
            double cx = worldPosition.getX() + 0.5D;
            double cy = worldPosition.getY() + 0.95D;
            double cz = worldPosition.getZ() + 0.5D;
            switch (kind) {
                case "vacuum_furnace" -> sl.sendParticles(ParticleTypes.FLAME, cx, cy, cz, 2, 0.18D, 0.08D, 0.18D, 0.01D);
                case "cryocooler" -> sl.sendParticles(ParticleTypes.SNOWFLAKE, cx, cy, cz, 3, 0.25D, 0.12D, 0.25D, 0.015D);
                case "zone_refiner" -> sl.sendParticles(ParticleTypes.WAX_ON, cx, cy, cz, 2, 0.16D, 0.10D, 0.16D, 0.01D);
                case "wafer_fab" -> sl.sendParticles(ParticleTypes.END_ROD, cx, cy, cz, 2, 0.15D, 0.08D, 0.15D, 0.01D);
                case "isotope_separator" -> sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, cx, cy, cz, 3, 0.22D, 0.10D, 0.22D, 0.03D);
                case "cyclotron" -> {
                    sl.sendParticles(ParticleTypes.END_ROD, cx, cy + 0.1D, cz, 2, 0.25D, 0.12D, 0.25D, 0.02D);
                    sl.sendParticles(ParticleTypes.PORTAL, cx, cy, cz, 3, 0.2D, 0.1D, 0.2D, 0.04D);
                }
                default -> {}
            }
        }

        private void emitCompletionFeedback(ServerLevel sl, String kind) {
            double cx = worldPosition.getX() + 0.5D;
            double cy = worldPosition.getY() + 1.05D;
            double cz = worldPosition.getZ() + 0.5D;
            switch (kind) {
                case "vacuum_furnace" -> sl.playSound(null, worldPosition, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.35F, 1.4F);
                case "cryocooler" -> sl.playSound(null, worldPosition, SoundEvents.POWDER_SNOW_PLACE, SoundSource.BLOCKS, 0.5F, 1.3F);
                case "zone_refiner" -> sl.playSound(null, worldPosition, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.5F, 1.25F);
                case "wafer_fab" -> sl.playSound(null, worldPosition, SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.BLOCKS, 0.4F, 1.55F);
                case "isotope_separator" -> sl.playSound(null, worldPosition, SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.BLOCKS, 0.5F, 1.7F);
                case "cyclotron" -> sl.playSound(null, worldPosition, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 0.45F, 1.4F);
                default -> {}
            }
            sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, cx, cy, cz, 5, 0.22D, 0.12D, 0.22D, 0.02D);
        }

        private void markChangedIfStateDiffered(int prevProgress, int prevFaultCode, String prevFault, int prevAux) {
            if (PhysicalMachineMechanics.didMachineStateChange(
                    prevProgress, progress, prevFaultCode, faultCode, prevFault, fault, prevAux, auxMetric)) {
                setChanged();
            }
        }

        private void tickCatalogMachine(ServerLevel sl, String kind) {
            int prevProgress = progress;
            int prevFaultCode = faultCode;
            String prevFault = fault;
            int prevAux = auxMetric;
            int envBonus = switch (kind) {
                case "cryocooler" -> countAdjacentIceSinks();
                case "cyclotron" -> countAdjacentMagneticBoosters();
                default -> 0;
            };
            boolean hasVac = hasAdjacentVacuumPort();

            if (PhysicalLoreIntegration.isMachineLocked(this, getBlockState().getBlock())) {
                fault = "lore_locked";
                faultCode = FAULT_LORE_LOCKED;
                progress = 0;
                stepAuxMechanism(sl, kind, false, hasVac, envBonus);
                markChangedIfStateDiffered(prevProgress, prevFaultCode, prevFault, prevAux);
                return;
            }
            MachineRecipe matched = findMatchingRecipe(kind);
            if (matched == null) {
                progress = 0;
                fault = "";
                faultCode = FAULT_IDLE;
                stepAuxMechanism(sl, kind, false, hasVac, envBonus);
                markChangedIfStateDiffered(prevProgress, prevFaultCode, prevFault, prevAux);
                return;
            }
            if (matched.requiresVacuum() && !hasVac) {
                fault = "vacuum_lost";
                faultCode = FAULT_VACUUM_LOST;
                stepAuxMechanism(sl, kind, false, false, envBonus);
                markChangedIfStateDiffered(prevProgress, prevFaultCode, prevFault, prevAux);
                return;
            }
            ItemStack outPreview = stackForId(matched.outputId(), matched.outputCount());
            if (outPreview.isEmpty() || !canAcceptOutput(outPreview)) {
                fault = "output_full";
                faultCode = FAULT_OUTPUT_FULL;
                stepAuxMechanism(sl, kind, false, hasVac, envBonus);
                markChangedIfStateDiffered(prevProgress, prevFaultCode, prevFault, prevAux);
                return;
            }

            int effAux = "zone_refiner".equals(kind) ? passes : auxMetric;
            maxProgress = PhysicalMachineMechanics.effectiveRecipeTicks(kind, matched.ticks(), effAux, envBonus);
            int effEou = PhysicalMachineMechanics.effectiveEnergyPerTick(kind, matched.energyPerTick(), effAux);
            if (!consumeEnergy(effEou)) {
                fault = "no_power";
                faultCode = FAULT_NO_POWER;
                stepAuxMechanism(sl, kind, false, hasVac, envBonus);
                markChangedIfStateDiffered(prevProgress, prevFaultCode, prevFault, prevAux);
                return;
            }

            fault = "";
            faultCode = FAULT_RUNNING;
            stepAuxMechanism(sl, kind, true, hasVac, envBonus);
            emitRunningFeedback(sl, kind);
            progress++;
            if (progress >= maxProgress) {
                progress = 0;
                batchCounter++;
                consumeInputs(matched);
                ItemStack produced = outPreview.copy();
                if ("zone_refiner".equals(kind)) {
                    double nines = PhysicalMachineMechanics.zoneRefinerPurityNines(passes, deviceQuality.grade());
                    String grade = PhysicalMachineMechanics.zoneRefinerOutputGrade(passes, deviceQuality.grade());
                    produced.set(EarthPhysicalSciences.DEVICE_QUALITY.get(),
                            new PhysicalComponents.DeviceQualityData(1, grade, "purity_nines", nines, ""));
                } else if ("wafer_fab".equals(kind) && PhysicalMachineMechanics.grantsWaferCleanroomBonus(auxMetric, batchCounter)) {
                    ItemStack bonus = stackForId(matched.outputId(), 1);
                    if (!bonus.isEmpty() && canAcceptOutput(bonus)) {
                        produced.grow(1);
                    }
                }
                insertOutput(produced);
                emitCompletionFeedback(sl, kind);
                syncToClient();
            }
            setChanged();
        }

        private MachineRecipe findMatchingRecipe(String kind) {
            for (MachineRecipe recipe : PhysicalMachineRecipeCatalog.forMachineKind(kind)) {
                if (hasAllInputs(recipe)) return recipe;
            }
            return null;
        }

        private boolean hasAllInputs(MachineRecipe recipe) {
            for (IngredientSlot req : recipe.inputs()) {
                int needed = req.count();
                int found = 0;
                for (int slot = 0; slot < 3; slot++) {
                    ItemStack st = items.getItem(slot);
                    if (!st.isEmpty() && BuiltInRegistries.ITEM.getKey(st.getItem()).toString().equals(req.itemId())) {
                        found += st.getCount();
                    }
                }
                if (found < needed) return false;
            }
            return true;
        }

        private void consumeInputs(MachineRecipe recipe) {
            for (IngredientSlot req : recipe.inputs()) {
                int remaining = req.count();
                for (int slot = 0; slot < 3 && remaining > 0; slot++) {
                    ItemStack st = items.getItem(slot);
                    if (!st.isEmpty() && BuiltInRegistries.ITEM.getKey(st.getItem()).toString().equals(req.itemId())) {
                        int take = Math.min(remaining, st.getCount());
                        st.shrink(take);
                        remaining -= take;
                        if (st.isEmpty()) items.setItem(slot, ItemStack.EMPTY);
                    }
                }
            }
        }

        private boolean canAcceptOutput(ItemStack out) {
            int remaining = out.getCount();
            for (int slot = 3; slot < 6; slot++) {
                ItemStack existing = items.getItem(slot);
                if (existing.isEmpty()) return true;
                if (ItemStack.isSameItemSameComponents(existing, out)) {
                    int space = existing.getMaxStackSize() - existing.getCount();
                    if (space >= remaining) return true;
                    remaining -= Math.max(0, space);
                }
            }
            return false;
        }

        private void insertOutput(ItemStack out) {
            int remaining = out.getCount();
            for (int slot = 3; slot < 6 && remaining > 0; slot++) {
                ItemStack existing = items.getItem(slot);
                if (ItemStack.isSameItemSameComponents(existing, out)) {
                    int space = existing.getMaxStackSize() - existing.getCount();
                    if (space > 0) {
                        int add = Math.min(space, remaining);
                        existing.grow(add);
                        remaining -= add;
                    }
                }
            }
            for (int slot = 3; slot < 6 && remaining > 0; slot++) {
                if (items.getItem(slot).isEmpty()) {
                    ItemStack placed = out.copy();
                    placed.setCount(Math.min(remaining, placed.getMaxStackSize()));
                    items.setItem(slot, placed);
                    remaining -= placed.getCount();
                }
            }
        }

        private boolean tickZoneRefinerPolysilicon(ServerLevel sl) {
            ItemStack in0 = items.getItem(0);
            if (in0.isEmpty()) return false;
            Identifier inId = BuiltInRegistries.ITEM.getKey(in0.getItem());
            Identifier polyId = Identifier.fromNamespaceAndPath("earth_core", "polysilicon");
            if (!inId.equals(polyId) || in0.getCount() < 2) return false;
            Identifier hpsId = Identifier.fromNamespaceAndPath("earth_core", "high_purity_silicon");
            maxProgress = 600 * Math.max(1, passes);
            if (!consumeEnergy(400)) {
                fault = "no_power";
                faultCode = FAULT_NO_POWER;
                return true;
            }
            fault = "";
            faultCode = FAULT_RUNNING;
            auxMetric = (int) Math.round(PhysicalMachineMechanics.zoneRefinerPurityNines(passes, deviceQuality.grade()));
            emitRunningFeedback(sl, "zone_refiner");
            progress++;
            if (progress >= maxProgress) {
                progress = 0;
                in0.shrink(2);
                Item outItem = BuiltInRegistries.ITEM.containsKey(hpsId)
                        ? BuiltInRegistries.ITEM.getValue(hpsId)
                        : EarthPhysicalSciences.PATTERNED_WAFER.get();
                if (outItem != Items.AIR) {
                    ItemStack out = new ItemStack(outItem, 1);
                    double metric = PhysicalMachineMechanics.zoneRefinerPurityNines(passes, deviceQuality.grade());
                    String grade = PhysicalMachineMechanics.zoneRefinerOutputGrade(passes, deviceQuality.grade());
                    out.set(EarthPhysicalSciences.DEVICE_QUALITY.get(),
                            new PhysicalComponents.DeviceQualityData(1, grade, "purity_nines", metric, ""));
                    insertOutput(out);
                    emitCompletionFeedback(sl, "zone_refiner");
                    syncToClient();
                }
            }
            setChanged();
            return true;
        }

        @Override
        protected void saveAdditional(ValueOutput output) {
            super.saveAdditional(output);
            ContainerHelper.saveAllItems(output, items.getItems());
            output.putInt("energy", energyStored);
            output.putString("owner", ownerUuid);
            output.putString("fault", fault);
            output.putInt("fault_code", faultCode);
            output.putInt("progress", progress);
            output.putInt("max_progress", maxProgress);
            output.putInt("passes", passes);
            output.putInt("aux_metric", auxMetric);
            output.putInt("batch_counter", batchCounter);
            output.putString("dq_grade", deviceQuality.grade());
            output.putString("dq_kind", deviceQuality.metricKind());
            output.putDouble("dq_metric", deviceQuality.metric());
        }

        @Override
        protected void loadAdditional(ValueInput input) {
            super.loadAdditional(input);
            ContainerHelper.loadAllItems(input, items.getItems());
            energyStored = input.getIntOr("energy", 0);
            ownerUuid = input.getStringOr("owner", "");
            fault = input.getStringOr("fault", "");
            faultCode = input.getIntOr("fault_code", FAULT_IDLE);
            progress = input.getIntOr("progress", 0);
            maxProgress = input.getIntOr("max_progress", 200);
            passes = PhysicalMachineMechanics.clampPasses(input.getIntOr("passes", 1));
            auxMetric = input.getIntOr("aux_metric", PhysicalMachineMechanics.initialAuxMetric(getMachineKind()));
            auxInitialized = true;
            batchCounter = input.getIntOr("batch_counter", 0);
            String g = input.getStringOr("dq_grade", "common");
            String k = input.getStringOr("dq_kind", "accuracy");
            double m = input.getDoubleOr("dq_metric", 0.075);
            deviceQuality = new PhysicalComponents.DeviceQualityData(1, g, k, m, "");
        }

        @Override
        public Component getDisplayName() {
            return Component.translatable("block.earth_physical_sciences." + getMachineKind());
        }

        @Override
        public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
            return new PhysicalMenus.PhysicalMachineMenu(containerId, playerInventory, this, data);
        }
    }
}
