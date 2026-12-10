package com.xxsx.earth.physics;

import com.google.common.collect.ImmutableSet;
import com.mojang.serialization.Codec;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.ai.village.poi.PoiType;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.TradeSet;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

@Mod(EarthPhysicalSciences.MOD_ID)
public final class EarthPhysicalSciences {
    public static final String MOD_ID = "earth_physical_sciences";

    public static final DeferredRegister.DataComponents DATA_COMPONENTS = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, MOD_ID);
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(MOD_ID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MOD_ID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, MOD_ID);
    public static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, MOD_ID);
    public static final DeferredRegister<PoiType> POI_TYPES = DeferredRegister.create(Registries.POINT_OF_INTEREST_TYPE, MOD_ID);
    public static final DeferredRegister<VillagerProfession> VILLAGER_PROFESSIONS = DeferredRegister.create(Registries.VILLAGER_PROFESSION, MOD_ID);
    public static final DeferredRegister<SoundEvent> SOUND_EVENTS = DeferredRegister.create(Registries.SOUND_EVENT, MOD_ID);
    public static final DeferredRegister<CreativeModeTab> CREATIVE_TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MOD_ID);

    public static final List<DeferredItem<? extends Item>> CREATIVE_TAB_ITEMS = new ArrayList<>();
    public static final Map<String, DeferredItem<? extends Item>> ALL_ITEMS = new LinkedHashMap<>();
    public static final Map<String, DeferredBlock<? extends Block>> ALL_BLOCKS = new LinkedHashMap<>();

    // Data Components
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<PhysicalComponents.DeviceQualityData>> DEVICE_QUALITY =
            DATA_COMPONENTS.registerComponentType("device_quality", b -> b.persistent(PhysicalComponents.DeviceQualityData.CODEC).networkSynchronized(PhysicalComponents.DeviceQualityData.STREAM_CODEC));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<PhysicalComponents.DewarContentsData>> DEWAR_CONTENTS =
            DATA_COMPONENTS.registerComponentType("dewar_contents", b -> b.persistent(PhysicalComponents.DewarContentsData.CODEC).networkSynchronized(PhysicalComponents.DewarContentsData.STREAM_CODEC));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> CHARGE =
            DATA_COMPONENTS.registerComponentType("charge", b -> b.persistent(Codec.INT).networkSynchronized(ByteBufCodecs.VAR_INT));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<String>> VARIANT_KIND =
            DATA_COMPONENTS.registerComponentType("variant_kind", b -> b.persistent(Codec.STRING).networkSynchronized(ByteBufCodecs.STRING_UTF8));

    // --- 10 Complete, Linked Core Laboratory Blocks ---
    public static final DeferredBlock<Block> PHOTOVOLTAIC_PANEL = registerMachineBlock("photovoltaic_panel", PhysicalBlocks.PhotovoltaicPanelBlock::new);
    public static final DeferredBlock<Block> VACUUM_PUMP = registerMachineBlock("vacuum_pump", PhysicalBlocks.VacuumPumpBlock::new);
    public static final DeferredBlock<Block> VACUUM_FURNACE = registerMachineBlock("vacuum_furnace", PhysicalBlocks.VacuumFurnaceBlock::new);
    public static final DeferredBlock<Block> CRYOCOOLER = registerMachineBlock("cryocooler", PhysicalBlocks.CryocoolerBlock::new);
    public static final DeferredBlock<Block> ZONE_REFINER = registerMachineBlock("zone_refiner", PhysicalBlocks.ZoneRefinerBlock::new);
    public static final DeferredBlock<Block> WAFER_FAB = registerMachineBlock("wafer_fab", PhysicalBlocks.WaferFabBlock::new);
    public static final DeferredBlock<Block> ISOTOPE_SEPARATOR = registerMachineBlock("isotope_separator", PhysicalBlocks.IsotopeSeparatorBlock::new);
    public static final DeferredBlock<Block> CYCLOTRON = registerMachineBlock("cyclotron", PhysicalBlocks.CyclotronBlock::new);
    public static final DeferredBlock<Block> ELECTROMAGNET = registerMachineBlock("electromagnet", PhysicalBlocks.ElectromagnetBlock::new);
    public static final DeferredBlock<Block> SUPERCONDUCTING_CABLE = registerMachineBlock("superconducting_cable", PhysicalBlocks.SuperconductingCableBlock::new);

    // --- Interactive Instruments & Lab Equipment (5) ---
    public static final DeferredItem<Item> ECHO_SOUNDER = registerMainItem("echo_sounder", p -> new PhysicalItems.EchoSounderItem(p.stacksTo(1)));
    public static final DeferredItem<Item> MULTIMETER = registerMainItem("multimeter", p -> new PhysicalItems.MultimeterItem(p.stacksTo(1)));
    public static final DeferredItem<Item> GROUND_LENS = registerMainItem("ground_lens", p -> new PhysicalItems.GroundLensItem(p.stacksTo(16)));
    public static final DeferredItem<Item> GEIGER_COUNTER = registerMainItem("geiger_counter", p -> new PhysicalItems.GeigerCounterItem(p.stacksTo(1)));
    public static final DeferredItem<Item> HIGH_DENSITY_CELL = registerMainItem("high_density_cell", p -> new PhysicalItems.HighDensityCellItem(p.stacksTo(1)));

    // --- Cryogenics, Gases & Isotopes (10) ---
    public static final DeferredItem<Item> DEWAR_FLASK = registerMainItem("dewar_flask", p -> new PhysicalItems.DewarFlaskItem(p.stacksTo(1)));
    public static final DeferredItem<Item> LIQUID_NITROGEN = registerCryogenItem("liquid_nitrogen", 16);
    public static final DeferredItem<Item> LIQUID_OXYGEN = registerCryogenItem("liquid_oxygen", 16);
    public static final DeferredItem<Item> LIQUID_HYDROGEN = registerCryogenItem("liquid_hydrogen", 16);
    public static final DeferredItem<Item> LIQUID_HELIUM = registerCryogenItem("liquid_helium", 16);
    public static final DeferredItem<Item> ARGON = registerMainItem("argon", p -> new Item(p.stacksTo(16)));
    public static final DeferredItem<Item> HELIUM_GAS = registerMainItem("helium_gas", p -> new Item(p.stacksTo(16)));
    public static final DeferredItem<Item> DEUTERIUM = registerMainItem("deuterium", p -> new Item(p.stacksTo(16)));
    public static final DeferredItem<Item> TRITIUM = registerMainItem("tritium", p -> new PhysicalItems.TritiumCellItem(p.stacksTo(16)));
    public static final DeferredItem<Item> RUBIDIUM_SALT = registerMainItem("rubidium_salt", p -> new Item(p.stacksTo(64)));

    // --- Superconductors & Carbon Materials (6) ---
    public static final DeferredItem<Item> CARBON_FIBER = registerMainItem("carbon_fiber", p -> new Item(p.stacksTo(64)));
    public static final DeferredItem<Item> CARBON_COMPOSITE = registerMainItem("carbon_composite", p -> new Item(p.stacksTo(64)));
    public static final DeferredItem<Item> BARIUM_CARBONATE = registerMainItem("barium_carbonate", p -> new Item(p.stacksTo(64)));
    public static final DeferredItem<Item> YBCO_PRECURSOR = registerMainItem("ybco_precursor", p -> new Item(p.stacksTo(64)));
    public static final DeferredItem<Item> SILVER_SHEATH = registerMainItem("silver_sheath", p -> new Item(p.stacksTo(64)));
    public static final DeferredItem<Item> SUPERCONDUCTOR_COIL = registerMainItem("superconductor_coil", p -> new PhysicalItems.SuperconductorCoilItem(p.stacksTo(16)));

    // --- Electronics, Semiconductors & Photonics (17) ---
    public static final DeferredItem<Item> VACUUM_TUBE = registerMainItem("vacuum_tube", p -> new PhysicalItems.VacuumTubeItem(p.stacksTo(16)));
    public static final DeferredItem<Item> XRAY_TUBE = registerMainItem("xray_tube", p -> new Item(p.stacksTo(16)));
    public static final DeferredItem<Item> GERMANIUM = registerMainItem("germanium", p -> new Item(p.stacksTo(64)));
    public static final DeferredItem<Item> PATTERNED_WAFER = registerMainItem("patterned_wafer", p -> new Item(p.stacksTo(16)));
    public static final DeferredItem<Item> PHOTORESIST = registerMainItem("photoresist", p -> new Item(p.stacksTo(64)));
    public static final DeferredItem<Item> ETCHANT = registerMainItem("etchant", p -> new Item(p.stacksTo(64)));
    public static final DeferredItem<Item> DOPANT = registerMainItem("dopant", p -> new Item(p.stacksTo(64)));
    public static final DeferredItem<Item> DIE = registerMainItem("die", p -> new Item(p.stacksTo(64)));
    public static final DeferredItem<Item> TRANSISTOR = registerMainItem("transistor", p -> new Item(p.stacksTo(64)));
    public static final DeferredItem<Item> INTEGRATED_CIRCUIT = registerMainItem("integrated_circuit", p -> new Item(p.stacksTo(64)));
    public static final DeferredItem<Item> CIRCUIT_BOARD = registerMainItem("circuit_board", p -> new Item(p.stacksTo(64)));
    public static final DeferredItem<Item> SOLAR_CELL = registerMainItem("solar_cell", p -> new Item(p.stacksTo(64)));
    public static final DeferredItem<Item> LASER_DIODE = registerMainItem("laser_diode", p -> new Item(p.stacksTo(64)));
    public static final DeferredItem<Item> PHOTONIC_WAVEGUIDE = registerMainItem("photonic_waveguide", p -> new Item(p.stacksTo(64)));
    public static final DeferredItem<Item> PHOTONIC_CORE = registerMainItem("photonic_core", p -> new Item(p.stacksTo(16)));
    public static final DeferredItem<Item> QUANTUM_CORE = registerMainItem("quantum_core", p -> new PhysicalItems.QuantumCoreItem(p.stacksTo(16)));
    public static final DeferredItem<Item> POWER_BUS = registerMainItem("power_bus", p -> new Item(p.stacksTo(64)));

    // BlockEntity & Menu (all active machines)
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<PhysicalBlockEntities.PhysicalMachineBlockEntity>> PHYSICAL_MACHINE_BE =
            BLOCK_ENTITIES.register("physical_machine", () -> new BlockEntityType<>(
                    PhysicalBlockEntities.PhysicalMachineBlockEntity::new,
                    Set.of(
                            PHOTOVOLTAIC_PANEL.get(), VACUUM_PUMP.get(), VACUUM_FURNACE.get(), CRYOCOOLER.get(),
                            ZONE_REFINER.get(), WAFER_FAB.get(), ISOTOPE_SEPARATOR.get(), CYCLOTRON.get(),
                            ELECTROMAGNET.get(), SUPERCONDUCTING_CABLE.get()
                    )));

    public static final DeferredHolder<MenuType<?>, MenuType<PhysicalMenus.PhysicalMachineMenu>> PHYSICAL_MACHINE_MENU =
            MENUS.register("physical_machine", () -> new MenuType<>(PhysicalMenus.PhysicalMachineMenu::new, FeatureFlags.DEFAULT_FLAGS));

    // POI & Villager Professions (only complete professions tied to real kept machines)
    private static Int2ObjectMap<ResourceKey<TradeSet>> tradeSetsFor(String profession) {
        return Int2ObjectMap.ofEntries(
                Int2ObjectMap.entry(1, ResourceKey.create(Registries.TRADE_SET, Identifier.fromNamespaceAndPath(MOD_ID, profession + "/level_1"))),
                Int2ObjectMap.entry(2, ResourceKey.create(Registries.TRADE_SET, Identifier.fromNamespaceAndPath(MOD_ID, profession + "/level_2"))),
                Int2ObjectMap.entry(3, ResourceKey.create(Registries.TRADE_SET, Identifier.fromNamespaceAndPath(MOD_ID, profession + "/level_3"))),
                Int2ObjectMap.entry(4, ResourceKey.create(Registries.TRADE_SET, Identifier.fromNamespaceAndPath(MOD_ID, profession + "/level_4"))),
                Int2ObjectMap.entry(5, ResourceKey.create(Registries.TRADE_SET, Identifier.fromNamespaceAndPath(MOD_ID, profession + "/level_5")))
        );
    }

    public static final DeferredHolder<PoiType, PoiType> PHYSICIST_POI = POI_TYPES.register("physicist",
            () -> new PoiType(ImmutableSet.copyOf(VACUUM_FURNACE.get().getStateDefinition().getPossibleStates()), 1, 1));
    public static final DeferredHolder<PoiType, PoiType> ELECTRONICS_ENGINEER_POI = POI_TYPES.register("electronics_engineer",
            () -> new PoiType(ImmutableSet.copyOf(WAFER_FAB.get().getStateDefinition().getPossibleStates()), 1, 1));

    public static final DeferredHolder<VillagerProfession, VillagerProfession> PHYSICIST = VILLAGER_PROFESSIONS.register("physicist",
            () -> new VillagerProfession(
                    Component.translatable("entity.minecraft.villager.earth_physical_sciences.physicist"),
                    h -> h.is(PHYSICIST_POI.getKey()),
                    h -> h.is(PHYSICIST_POI.getKey()),
                    ImmutableSet.of(), ImmutableSet.of(), SoundEvents.VILLAGER_WORK_LIBRARIAN, tradeSetsFor("physicist")));
    public static final DeferredHolder<VillagerProfession, VillagerProfession> ELECTRONICS_ENGINEER = VILLAGER_PROFESSIONS.register("electronics_engineer",
            () -> new VillagerProfession(
                    Component.translatable("entity.minecraft.villager.earth_physical_sciences.electronics_engineer"),
                    h -> h.is(ELECTRONICS_ENGINEER_POI.getKey()),
                    h -> h.is(ELECTRONICS_ENGINEER_POI.getKey()),
                    ImmutableSet.of(), ImmutableSet.of(), SoundEvents.VILLAGER_WORK_TOOLSMITH, tradeSetsFor("electronics_engineer")));

    // Creative Tab
    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> TAB = CREATIVE_TABS.register("main", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.earth_physical_sciences"))
            .icon(() -> new ItemStack(VACUUM_FURNACE.get()))
            .displayItems((params, output) -> {
                for (DeferredItem<? extends Item> item : CREATIVE_TAB_ITEMS) {
                    output.accept(item.get());
                }
            })
            .build());

    public EarthPhysicalSciences(IEventBus modBus) {
        PhysicsEnergyBridge.register();
        registerSounds();
        DATA_COMPONENTS.register(modBus);
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        MENUS.register(modBus);
        POI_TYPES.register(modBus);
        VILLAGER_PROFESSIONS.register(modBus);
        SOUND_EVENTS.register(modBus);
        CREATIVE_TABS.register(modBus);
        PhysicalEvents.register();
        if (FMLEnvironment.getDist() == Dist.CLIENT) {
            com.xxsx.earth.physics.client.EarthPhysicalSciencesClient.init(modBus);
        }
    }

    private static DeferredBlock<Block> registerMachineBlock(String name, Function<BlockBehaviour.Properties, ? extends Block> factory) {
        DeferredBlock<Block> blk = BLOCKS.registerBlock(name, factory,
                p -> p.mapColor(MapColor.METAL).strength(3.0F, 6.0F).sound(SoundType.METAL).noOcclusion());
        DeferredItem<BlockItem> item = ITEMS.registerSimpleBlockItem(name, blk);
        CREATIVE_TAB_ITEMS.add(item);
        ALL_ITEMS.put(name, item);
        ALL_BLOCKS.put(name, blk);
        return blk;
    }

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
    }

    private static DeferredItem<Item> registerMainItem(String name, Function<Item.Properties, ? extends Item> factory) {
        DeferredItem<Item> item = ITEMS.registerItem(name, factory);
        CREATIVE_TAB_ITEMS.add(item);
        ALL_ITEMS.put(name, item);
        return item;
    }

    private static DeferredItem<Item> registerCryogenItem(String name, int stackSize) {
        DeferredItem<Item> item = ITEMS.registerItem(name, p -> new PhysicalItems.CryogenItem(p.stacksTo(stackSize), name));
        CREATIVE_TAB_ITEMS.add(item);
        ALL_ITEMS.put(name, item);
        return item;
    }

    private static void registerSounds() {
        String[] events = {
                "echo_sounder_ping", "multimeter_beep", "vacuum_pump_run",
                "vacuum_furnace_roar", "geiger_counter_click",
                "isotope_separator_whir", "cryocooler_hiss", "coil_quench",
                "cyclotron_hum", "wafer_fab_step"
        };
        for (String ev : events) {
            SOUND_EVENTS.register(ev, () -> SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath(MOD_ID, ev)));
        }
    }
}
