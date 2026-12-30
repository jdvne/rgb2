package org.devines.paratech.bridge;

import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtList;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.PersistentState;
import org.devines.paratech.Paratech;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Every bridge of a dimension and which one it is linked to, saved with the dimension. The links are here and not in the bridges
 * so that both ends always agree, and either can be linked or broken while the other's chunk isn't loaded.
 */
public final class Bridges extends PersistentState {
	public enum Result { LINKED, SAME, GONE, KIND, FAR }

	private static final class Node {
		final BridgeKind kind;
		@Nullable BlockPos partner;

		Node(BridgeKind kind) { this.kind = kind; }
	}

	private static final Type<Bridges> TYPE = new Type<>(Bridges::new, Bridges::read, null);
	private final Map<BlockPos, Node> nodes = new HashMap<>();

	public static Bridges of(ServerWorld world) { return world.getPersistentStateManager().getOrCreate(TYPE, Paratech.MOD_ID + "_bridges"); }

	/** A new bridge stands here, linked to nothing, whatever was here before. */
	public void placed(BlockPos pos, BridgeKind kind) {
		broken(pos);
		nodes.put(pos.toImmutable(), new Node(kind));
		markDirty();
	}

	/** One stands here; it may not have been placed the usual way. */
	public void known(BlockPos pos, BridgeKind kind) {
		Node node = nodes.get(pos);
		if (node == null || node.kind != kind) placed(pos, kind);
	}

	/** None stands here any more: its partner is free again. */
	public void broken(BlockPos pos) {
		if (!nodes.containsKey(pos)) return;
		unlink(pos);
		nodes.remove(pos);
		markDirty();
	}

	@Nullable
	public BlockPos partner(BlockPos pos) {
		Node node = nodes.get(pos);
		return node == null ? null : node.partner;
	}

	/** The links whose line passes within {@code range} of a point, each once: the nearest {@code max} of them, always in the same order. */
	List<BridgeTrails.Trail> near(Vec3d point, double range, int max) {
		record Found(BridgeTrails.Trail trail, double off) {}
		List<Found> found = new ArrayList<>();
		nodes.forEach((pos, node) -> {
			if (node.partner == null || pos.asLong() > node.partner.asLong()) return;
			Vec3d a = pos.toCenterPos(), way = node.partner.toCenterPos().subtract(a);
			double off = a.add(way.multiply(Math.clamp(point.subtract(a).dotProduct(way) / way.lengthSquared(), 0, 1))).squaredDistanceTo(point);
			if (off < range * range) found.add(new Found(new BridgeTrails.Trail(pos, node.partner, node.kind), off));
		});
		return found.stream().sorted(Comparator.comparingDouble(Found::off)).limit(max).map(Found::trail).sorted(Comparator.comparingLong(t -> t.a().asLong())).toList();
	}

	/** Join two; whatever either was linked to before is left without a partner. */
	public Result link(BlockPos a, BlockPos b) {
		if (a.equals(b)) return Result.SAME;
		Node from = nodes.get(a), to = nodes.get(b);
		if (from == null || to == null) return Result.GONE;
		if (from.kind != to.kind) return Result.KIND;
		if (BridgeKind.distance(a, b) > from.kind.reach) return Result.FAR;
		unlink(a);
		unlink(b);
		from.partner = b.toImmutable();
		to.partner = a.toImmutable();
		markDirty();
		return Result.LINKED;
	}

	private void unlink(BlockPos pos) {
		Node node = nodes.get(pos);
		if (node.partner == null) return;
		Node other = nodes.get(node.partner);
		if (other != null) other.partner = null;
		node.partner = null;
		markDirty();
	}

	static Bridges read(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
		Bridges out = new Bridges();
		for (NbtElement e : nbt.getList("Bridges", NbtElement.COMPOUND_TYPE)) {
			NbtCompound c = (NbtCompound) e;
			Node node = new Node(c.getBoolean("Power") ? BridgeKind.POWER : BridgeKind.ITEM);
			if (c.contains("Partner")) node.partner = BlockPos.fromLong(c.getLong("Partner"));
			out.nodes.put(BlockPos.fromLong(c.getLong("Pos")), node);
		}
		// links that aren't mutual are none
		out.nodes.forEach((pos, node) -> {
			Node other = node.partner == null ? null : out.nodes.get(node.partner);
			if (other == null || other.kind != node.kind || !pos.equals(other.partner)) node.partner = null;
		});
		return out;
	}

	@Override
	public NbtCompound writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
		NbtList list = new NbtList();
		nodes.forEach((pos, node) -> {
			NbtCompound c = new NbtCompound();
			c.putLong("Pos", pos.asLong());
			c.putBoolean("Power", node.kind == BridgeKind.POWER);
			if (node.partner != null) c.putLong("Partner", node.partner.asLong());
			list.add(c);
		});
		nbt.put("Bridges", list);
		return nbt;
	}
}
