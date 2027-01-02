package org.devines.gunner.world;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.entity.BarrelBlockEntity;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.ContainerLootComponent;
import net.minecraft.entity.SpawnReason;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.loot.LootTable;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtHelper;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.structure.StructureContext;
import net.minecraft.structure.StructurePiece;
import net.minecraft.text.Text;
import net.minecraft.util.BlockRotation;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.StructureWorldAccess;
import net.minecraft.world.gen.StructureAccessor;
import net.minecraft.world.gen.chunk.ChunkGenerator;
import org.devines.gunner.Gunner;
import org.devines.gunner.Tuning;
import org.devines.gunner.mob.Doglin;
import org.devines.gunner.mob.ModMobs;
import org.devines.gunner.world.OutpostLayout.Stock;
import org.devines.gunner.world.OutpostLayout.Variant;

import java.util.Locale;
import java.util.Map;

/** An {@link Outpost}'s one piece. Its origin is the ground block in the middle of the yard; the box begins above that, because the ground is shaped to meet a box's foot. */
public class OutpostPiece extends StructurePiece {
	public static RegistryKey<LootTable> loot(Stock stock) { return RegistryKey.of(RegistryKeys.LOOT_TABLE, Gunner.id("chests/outpost_" + stock.name().toLowerCase(Locale.ROOT))); }

	/** As far down as the yard is filled up where the ground falls away. */
	private static final int FOOTING = Tuning.OUTPOST_SLOPE + 10;

	private final Variant variant;
	private final BlockPos origin;
	private final BlockRotation rotation;
	private final long seed;
	private final OutpostLayout.Plan plan;

	public OutpostPiece(Variant variant, BlockPos origin, BlockRotation rotation, long seed) {
		super(ModStructures.PIECE, 0, box(origin));
		this.variant = variant;
		this.origin = origin;
		this.rotation = rotation;
		this.seed = seed;
		plan = OutpostLayout.plan(variant, seed);
	}

	public OutpostPiece(NbtCompound nbt) {
		super(ModStructures.PIECE, nbt);
		variant = Variant.valueOf(nbt.getString("Variant"));
		origin = NbtHelper.toBlockPos(nbt, "Origin").orElse(BlockPos.ORIGIN);
		rotation = BlockRotation.values()[nbt.getInt("Rot")];
		seed = nbt.getLong("Seed");
		plan = OutpostLayout.plan(variant, seed);
	}

	static BlockBox box(BlockPos origin) {
		int r = OutpostLayout.WIDE;
		return BlockBox.create(origin.add(-r, 1, -r), origin.add(r, OutpostLayout.TOP, r));
	}

	@Override
	protected void writeNbt(StructureContext context, NbtCompound nbt) {
		nbt.putString("Variant", variant.name());
		nbt.put("Origin", NbtHelper.fromBlockPos(origin));
		nbt.putInt("Rot", rotation.ordinal());
		nbt.putLong("Seed", seed);
	}

	public Variant variant() { return variant; }
	public BlockPos origin() { return origin; }
	public OutpostLayout.Plan plan() { return plan; }
	public BlockPos toWorld(BlockPos local) { return origin.add(local.rotate(rotation)); }

	@Override
	public void generate(StructureWorldAccess world, StructureAccessor structures, ChunkGenerator generator, Random random, BlockBox chunkBox, ChunkPos chunkPos, BlockPos pivot) { build(world, chunkBox); }

	/** The part inside {@code clip}, garrison included. Also used by the commands and the self test. */
	public void build(StructureWorldAccess world, BlockBox clip) {
		for (int x = -OutpostLayout.WIDE; x <= OutpostLayout.WIDE; x++) for (int z = -OutpostLayout.WIDE; z <= OutpostLayout.WIDE; z++) {
			BlockPos ground = toWorld(new BlockPos(x, 0, z));
			if (!OutpostLayout.inside(x, z) || !clip.contains(ground)) continue;
			for (int y = 1; y <= OutpostLayout.TOP; y++) if (!world.getBlockState(ground.up(y)).isAir()) set(world, ground.up(y), Blocks.AIR.getDefaultState());
			for (int y = 1; y <= FOOTING && !world.getBlockState(ground.down(y)).isOpaqueFullCube(); y++) set(world, ground.down(y), (y < 3 ? Blocks.PACKED_MUD : Blocks.STONE).getDefaultState());
		}
		for (Map.Entry<BlockPos, BlockState> e : plan.blocks().entrySet()) {
			BlockPos at = toWorld(e.getKey());
			if (clip.contains(at) && !e.getValue().isAir()) set(world, at, e.getValue().rotate(rotation));
		}
		for (OutpostLayout.Crate c : plan.crates()) {
			BlockPos at = toWorld(c.at());
			if (clip.contains(at) && world.getBlockEntity(at) instanceof BarrelBlockEntity barrel) fill(barrel, c.stock(), seed ^ c.at().asLong());
		}
		for (OutpostLayout.Post p : plan.posts()) if (clip.contains(toWorld(p.at()))) garrison(world, toWorld(p.at()), p.holds());
	}

	private static void fill(BarrelBlockEntity barrel, Stock stock, long seed) {
		ItemStack named = new ItemStack(Items.BARREL);
		named.set(DataComponentTypes.CUSTOM_NAME, Text.translatable(switch (stock) { case AMMO -> "container.gunner.ammo_crate"; case WEAPONS -> "container.gunner.weapon_crate"; case SNIPER -> "container.gunner.sniper_crate"; }));
		named.set(DataComponentTypes.CONTAINER_LOOT, new ContainerLootComponent(loot(stock), seed));
		barrel.readComponents(named);
	}

	/** One who was there from the beginning, and stays. */
	private static void garrison(StructureWorldAccess world, BlockPos at, boolean holds) {
		Doglin d = ModMobs.DOGLIN.create(world.toServerWorld(), SpawnReason.STRUCTURE);
		if (d == null) return;
		d.setPersistent();
		d.refreshPositionAndAngles(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, world.getRandom().nextFloat() * 360, 0);
		d.initialize(world, world.getLocalDifficulty(at), SpawnReason.STRUCTURE, null);
		d.setPost(at, holds);
		world.spawnEntityAndPassengers(d);
	}

	private static void set(StructureWorldAccess world, BlockPos pos, BlockState state) { world.setBlockState(pos, state, Block.NOTIFY_LISTENERS | Block.FORCE_STATE); }
}
