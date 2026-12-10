package com.xxsx.earth.physics;

import net.minecraft.world.WorldlyContainer;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.Container;
import net.minecraft.world.Containers;
import net.minecraft.world.level.block.Block;
import org.jetbrains.annotations.Nullable;
import com.xxsx.earth.core.api.v1.EarthCoreApi;
import com.xxsx.earth.core.energy.EnergyRegistry;
import com.xxsx.earth.core.energy.EnergyStorage;
import com.xxsx.earth.core.energy.EnergyTransferResult;
import com.xxsx.earth.lore.api.LoreMachines;
import com.xxsx.earth.physics.PhysicalMachineRecipeCatalog.IngredientSlot;
import com.xxsx.earth.physics.PhysicalMachineRecipeCatalog.MachineRecipe;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

public final class PhysicalBlockEntities {
    private PhysicalBlockEntities() {}

    public static final int FAULT_IDLE = 0;
    public static final int FAULT_RUNNING = 1;
    public static final int FAULT_NO_POWER = 2;
    public static final int FAULT_VACUUM_LOST = 3;
    public static final int FAULT_LORE_LOCKED = 4;
    public static final int FAULT_OUTPUT_FULL = 5;

    public static ItemStack stackForId(String itemId, int count) {
        Identifier id = Identifier.tryParse(itemId);
        if (id == null || !BuiltInRegistries.ITEM.containsKey(id)) {
            return ItemStack.EMPTY;
        }
        Item item = BuiltInRegistries.ITEM.getValue(id);
        if (item == Items.AIR) return ItemStack.EMPTY;
        return new ItemStack(item, Math.max(1, count));
    }

    public static class PhysicalMachineBlockEntity extends BlockEntity implements MenuProvider, EnergyStorage, WorldlyContainer {
        private static final int[] SLOTS_INPUT = { 0, 1, 2 };
        private static final int[] SLOTS_OUTPUT = { 3, 4, 5 };

        @Override
        public int[] getSlotsForFace(Direction side) {
            return side == Direction.DOWN ? SLOTS_OUTPUT : SLOTS_INPUT;
        }

        @Override
        public boolean canPlaceItemThroughFace(int index, ItemStack stack, @Nullable Direction direction) {
            return direction != Direction.DOWN && index < 3;
        }

        @Override
        public boolean canTakeItemThroughFace(int index, ItemStack stack, Direction direction) {
            return direction == Direction.DOWN && index >= 3;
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

        private final ContainerData data = new ContainerData() {
            @Override
            public int get(int index) {
                return switch (index) {
                    case 0 -> progress;
                    case 1 -> maxProgress;
                    case 2 -> energyStored;
                    case 3 -> maxEnergy;
                    case 4 -> faultCode;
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
            }

            @Override
            public int getCount() { return 5; }
        };

        public PhysicalMachineBlockEntity(BlockPos pos, BlockState state) {
            super(EarthPhysicalSciences.PHYSICAL_MACHINE_BE.get(), pos, state);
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
        public long insert(long maxAmount, boolean simulate) {
            if (maxAmount <= 0L) return 0L;
            return receiveEnergy((int) Math.min(Integer.MAX_VALUE, maxAmount), simulate);
        }

        @Override
        public long extract(long maxAmount, boolean simulate) {
            if (maxAmount <= 0L) return 0L;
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

        public void serverTick() {
            if (!(level instanceof ServerLevel sl)) return;
            String kind = getMachineKind();
            if ("photovoltaic_panel".equals(kind)) {
                boolean day = sl.isBrightOutside();
                if (day && sl.canSeeSky(worldPosition.above())) {
                    double ratio = PhysicalScienceMath.ratingRatio(deviceQuality.grade());
                    int out = (int) Math.round(30 * ratio * (sl.isRaining() ? 0.3 : 1.0));
                    receiveEnergy(out, false);
                    faultCode = FAULT_RUNNING;
                } else {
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
                // Real zero-loss superconducting power conduction across adjacent generators, cables & machines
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
                faultCode = energyStored > 0 ? FAULT_RUNNING : FAULT_IDLE;
                return;
            }
            if ("vacuum_pump".equals(kind)) {
                if (consumeEnergy(5)) {
                    progress = (progress + 1) % 200;
                    fault = "";
                    faultCode = FAULT_RUNNING;
                } else {
                    progress = 0;
                    fault = "no_power";
                    faultCode = FAULT_NO_POWER;
                }
                return;
            }
            if ("zone_refiner".equals(kind)) {
                if (!tickZoneRefinerPolysilicon()) {
                    tickCatalogMachine(kind);
                }
                return;
            }
            if (!PhysicalMachineRecipeCatalog.forMachineKind(kind).isEmpty()) {
                tickCatalogMachine(kind);
            }
        }

        private void tickCatalogMachine(String kind) {
            if (LoreMachines.check(this, getBlockState().getBlock()).locked()) {
                fault = "lore_locked";
                faultCode = FAULT_LORE_LOCKED;
                progress = 0;
                return;
            }
            MachineRecipe matched = findMatchingRecipe(kind);
            if (matched == null) {
                progress = 0;
                fault = "";
                faultCode = FAULT_IDLE;
                return;
            }
            if (matched.requiresVacuum() && !hasAdjacentVacuumPort()) {
                fault = "vacuum_lost";
                faultCode = FAULT_VACUUM_LOST;
                return;
            }
            ItemStack outPreview = stackForId(matched.outputId(), matched.outputCount());
            if (outPreview.isEmpty() || !canAcceptOutput(outPreview)) {
                fault = "output_full";
                faultCode = FAULT_OUTPUT_FULL;
                return;
            }
            maxProgress = matched.ticks();
            if (!consumeEnergy(matched.energyPerTick())) {
                fault = "no_power";
                faultCode = FAULT_NO_POWER;
                return;
            }
            fault = "";
            faultCode = FAULT_RUNNING;
            progress++;
            if (progress >= maxProgress) {
                progress = 0;
                consumeInputs(matched);
                insertOutput(outPreview);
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

        private boolean tickZoneRefinerPolysilicon() {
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
            progress++;
            if (progress >= maxProgress) {
                progress = 0;
                in0.shrink(2);
                Item outItem = BuiltInRegistries.ITEM.containsKey(hpsId)
                        ? BuiltInRegistries.ITEM.getValue(hpsId)
                        : EarthPhysicalSciences.PATTERNED_WAFER.get();
                if (outItem != Items.AIR) {
                    ItemStack out = new ItemStack(outItem, 1);
                    double maxNines = PhysicalScienceMath.zoneRefinerMaxNines(deviceQuality.grade());
                    double metric = Math.min(5.0 + passes, maxNines);
                    String grade = PhysicalScienceMath.deriveGrade("purity_nines", metric);
                    out.set(EarthPhysicalSciences.DEVICE_QUALITY.get(),
                            new PhysicalComponents.DeviceQualityData(1, grade, "purity_nines", metric, ""));
                    insertOutput(out);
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
            passes = input.getIntOr("passes", 1);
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
            return new PhysicalMenus.PhysicalMachineMenu(containerId, playerInventory, items, data);
        }
    }
}
