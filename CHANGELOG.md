# Changelog

## [0.3.1] - 2026-12-08

### Release Purity Patch (Strict §7.5 Compliance — Patch Bump Only)
- **Purged Unfinished Shells from Packaged JAR**: Removed 25 unfinished aerospace / orbital / android / far-future shell blocks, 19 unlinked shell items, the empty `low_earth_orbit` dimension (`dimension` + `dimension_type`), 26 unplayable `ast`/`fut` lore nodes, the `astronomer` profession, and both invisible `NoopRenderer` entities (`LAUNCH_VEHICLE`, `ANDROID_WORKER`).
- **100% Playable, Interconnected Release Slice**: Packaged JAR now ships exclusively the complete 10-block / 48-item Electricity -> Vacuum/Cryo -> Semiconductor -> Photonics -> Cyclotron loop (30 recipes + 24 machine lab recipes + 36 `phy`/`cmp` lore nodes + 2 villager professions `physicist` & `electronics_engineer`), with **0 unobtainable items**, **0 `NoopRenderer`**, **0 `[LANG-DUP-NAME]`**, and **0 `org/anti_ad`** leakage.
- **Interactive Item Gameplay Upgrades**: Added real `useOn` behavior for `CryogenItem` (cools `SuperconductingCableBlock`), `TritiumCellItem` (+8,000 EOU betavoltaic charge), and `QuantumCoreItem` (masterwork calibrator).
- **Automated Regression Guard**: Added `section75ZeroNoopRenderersAndZeroUnfinishedShellsInPackage` in `PhysicalSciencesStage10ComplianceTest`.

## [0.3.0] - 2026-12-08
- **Stage 10 §7.1 Vanilla+ Laboratory GUI**: Replaced flat placeholder rectangles in `PhysicalMachineScreen` with a dedicated 256×256 Steel & Slate Laboratory GUI atlas (`physics_machine_gui.png`), animated progress arrow, vertical copper-cyan energy capacitor meter with EOU hover tooltip, live status/fault readout bar, extract-only output slots, and `@IPNPlayerSideOnly` guard. Enabled 6-slot GUI access on `crew_capsule` (Shift+Right-Click for reentry integrity check).
- **Stage 10 §7.2 Zero Shortcuts & Dedicated Machine Processing**: Removed all 12 vanilla `redstone`/`redstone_block` crafting shortcuts (`bus_bridge`, `cyclotron`, `echo_sounder`, `echo_sounder_recharge`, `fusion_igniter`, `geiger_counter`, `geiger_counter_recharge`, `laser_cutter`, `multimeter`, `program_card`, `radio_transceiver`, `zone_refiner`) in favor of authentic copper/quartz/amethyst/gold electronics materials. Added `PhysicalMachineRecipeCatalog` (28 dedicated non-overlapping machine recipes across Vacuum Furnace, Cryocooler, Zone Refiner, Wafer Fab, Isotope Separator, and Cyclotron) wired into `PhysicalMachineBlockEntity.serverTick()`.
- **Stage 10 §7.3 Three-Sync & JEI**: Added optional `PhysicalSciencesJeiPlugin` (6 machine categories, 6 crafting-station catalysts, 4 machine/capsule info pages), cleaned all 35 `[LANG-DUP-NAME]` duplicate `item.*` entries across `en_us`/`zh_cn`, and added `PhysicalSciencesStage10ComplianceTest` JUnit 5 hard gate (11/11 tests passing).

All notable changes to `xxsx-mc-earth-physical-sciences` are documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/).

## [Unreleased]

### Added
- Standardized bilingual documentation (`README.md` + `README.zh-CN.md`) and repository governance files (`NOTICE.md`, `CONTRIBUTING.md`, `SECURITY.md`, `CHANGELOG.md`).
- Baseline summary: 地球（硬核）系列 · 地球：物理科学 (Earth: Physical Sciences) — Physics, Computing, Aerospace & Futuristic Axioms (NeoForge 26.1.2).
