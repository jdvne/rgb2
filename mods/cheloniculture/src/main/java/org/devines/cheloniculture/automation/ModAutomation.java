package org.devines.cheloniculture.automation;

import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.block.MapColor;
import net.minecraft.block.piston.PistonBehavior;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.sound.BlockSoundGroup;
import net.minecraft.util.Identifier;
import org.devines.cheloniculture.Cheloniculture;
import org.devines.cheloniculture.climate.Climate;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

/** Registration of the automation chain: tubes, tank parts and controller, nursery parts and controller, tide gate machine, tide gate frame and portal. */
public final class ModAutomation {
	/** Items of the blocks below, in creative tab order. */
	public static final List<Item> ITEMS = new ArrayList<>();

	public static final Block SMALL_TUBE = register("small_tube", s -> new TubeBlock(true, s), glass());
	public static final Block LARGE_TUBE = register("large_tube", s -> new TubeBlock(false, s), glass());
	/** A pane of tank glass with an access panel in it. */
	public static final Block TANK = register("tank_controller", s -> new TankParts.Machine(s, TankBlockEntity::new, () -> ModAutomation.TANK_BE), clear());
	public static final Block TANK_FRAME = register("tank_frame", TankParts.Frame::new, metal().nonOpaque());
	public static final Block TANK_GLASS = register("tank_glass", TankParts.Glass::new, clear());
	/** The floor to craft: empty until something is clicked into it, which makes it one of the five below ({@link FloorFilling}). */
	public static final Block NURSERY_FLOOR = register("nursery_floor", NurseryFloorBlock::new, metal().nonOpaque());
	public static final Block NURSERY_DRY = filledFloor("nursery_dry_floor", false);
	public static final Block NURSERY_WET = filledFloor("nursery_wet_floor", false);
	/** Nether nursery floors: soul sand, and a pool of lava ({@link NurseryRealm}). */
	public static final Block NURSERY_SOUL = filledFloor("nursery_soul_floor", false);
	public static final Block NURSERY_LAVA = filledFloor("nursery_lava_floor", true);
	/** End nursery floor: end stone, in all four floor places. */
	public static final Block NURSERY_END = filledFloor("nursery_end_floor", false);
	public static final Block NURSERY_FRAME = nursery("nursery_frame");
	/** Takes the place of one of the four frames: a nursery needs exactly one. */
	public static final Block NURSERY_CONTROLLER = nursery("nursery_controller");
	public static final Block TIDE_GATE = register("tide_gate", s -> new MachineBlock(s, TideGateBlockEntity::new, () -> ModAutomation.TIDE_GATE_BE), metal());
	/** The player-built tide gate: eight of these in a ring, a pearl in each, open a {@link #TIDE_PORTAL}. */
	public static final Block TIDE_FRAME = register("tide_gate_frame", TideFrameBlock::new,
		AbstractBlock.Settings.create().mapColor(MapColor.CYAN).strength(1.5f, 6f).sounds(BlockSoundGroup.STONE).nonOpaque()
			.luminance(s -> s.get(TideFrameBlock.PEARLED) ? 3 : 0));
	public static final Block TIDE_PORTAL = registerBlock("tide_gate_portal", TidePortalBlock::new,
		AbstractBlock.Settings.create().mapColor(MapColor.WATER_BLUE).strength(-1f, 3600000f).dropsNothing().nonOpaque()
			.sounds(BlockSoundGroup.GLASS).luminance(s -> 7).pistonBehavior(PistonBehavior.BLOCK)
			.solidBlock((s, w, p) -> false).suffocates((s, w, p) -> false).blockVision((s, w, p) -> false));

	public static final BlockEntityType<TubeBlockEntity> TUBE_BE = blockEntity("tube", TubeBlockEntity::new, SMALL_TUBE, LARGE_TUBE);
	public static final BlockEntityType<TankBlockEntity> TANK_BE = blockEntity("tank_controller", TankBlockEntity::new, TANK);
	public static final BlockEntityType<NurseryBlockEntity> NURSERY_BE = blockEntity("nursery", NurseryBlockEntity::new, NURSERY_DRY, NURSERY_WET, NURSERY_SOUL, NURSERY_LAVA, NURSERY_END, NURSERY_FRAME, NURSERY_CONTROLLER);
	public static final BlockEntityType<TideGateBlockEntity> TIDE_GATE_BE = blockEntity("tide_gate", TideGateBlockEntity::new, TIDE_GATE);

	static { TidePortal.registerPoi(TIDE_PORTAL); }

	private static Block nursery(String name) { return register(name, ModAutomation::nurseryBlock, nurserySettings(false)); }

	/** A floor with something in it. Its item is only for stacks from old worlds ({@link OldFloorItem}), so it is not in {@link #ITEMS}. */
	private static Block filledFloor(String name, boolean lava) {
		Block block = registerBlock(name, ModAutomation::nurseryBlock, nurserySettings(lava));
		registerItem(name, s -> new OldFloorItem(block, s));
		return block;
	}

	private static NurseryBlock nurseryBlock(AbstractBlock.Settings s) { return new NurseryBlock(s, NurseryBlockEntity::new, () -> ModAutomation.NURSERY_BE); }

	private static AbstractBlock.Settings nurserySettings(boolean lava) {
		return metal().nonOpaque().luminance(s -> lava ? 12 : s.get(Climate.CLIMATE) ? Climate.LUMINANCE : 0);
	}

	private static AbstractBlock.Settings glass() {
		return AbstractBlock.Settings.create().strength(0.6f).sounds(BlockSoundGroup.GLASS).nonOpaque();
	}

	/** See-through like glass: no suffocation, no blocked view. */
	private static AbstractBlock.Settings clear() {
		return glass().solidBlock((s, w, p) -> false).suffocates((s, w, p) -> false).blockVision((s, w, p) -> false);
	}

	private static AbstractBlock.Settings metal() {
		return AbstractBlock.Settings.create().strength(2.5f).sounds(BlockSoundGroup.COPPER);
	}

	private static Block registerBlock(String name, Function<AbstractBlock.Settings, Block> factory, AbstractBlock.Settings settings) {
		RegistryKey<Block> key = RegistryKey.of(RegistryKeys.BLOCK, Identifier.of(Cheloniculture.MOD_ID, name));
		return Registry.register(Registries.BLOCK, key, factory.apply(settings.registryKey(key)));
	}

	private static Block register(String name, Function<AbstractBlock.Settings, Block> factory, AbstractBlock.Settings settings) {
		Block block = registerBlock(name, factory, settings);
		ITEMS.add(registerItem(name, s -> new BlockItem(block, s)));
		return block;
	}

	private static Item registerItem(String name, Function<Item.Settings, Item> factory) {
		RegistryKey<Item> key = RegistryKey.of(RegistryKeys.ITEM, Identifier.of(Cheloniculture.MOD_ID, name));
		return Registry.register(Registries.ITEM, key, factory.apply(new Item.Settings().registryKey(key).useBlockPrefixedTranslationKey()));
	}

	private static <T extends net.minecraft.block.entity.BlockEntity> BlockEntityType<T> blockEntity(String name, FabricBlockEntityTypeBuilder.Factory<T> factory, Block... blocks) {
		return Registry.register(Registries.BLOCK_ENTITY_TYPE, Identifier.of(Cheloniculture.MOD_ID, name), FabricBlockEntityTypeBuilder.create(factory, blocks).build());
	}

	public static void register() {} // forces class load (and therefore registration)

	private ModAutomation() {}
}
