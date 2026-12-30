package org.devines.paratech.command;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.block.Blocks;
import net.minecraft.entity.decoration.painting.PaintingEntity;
import net.minecraft.entity.decoration.painting.PaintingVariant;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.tag.PaintingVariantTags;
import net.minecraft.util.math.Box;
import org.devines.paratech.Paratech;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.BiConsumer;

/** The mod's paintings (JSON variants, drawn by {@code tools/gen_paratech_textures.py}): a wall with all of them, and the part of {@link Selftest} for them. */
final class PaintingChecks {
	/** A painting on the wall: its name, and the block its lower left corner covers, to the right and up. */
	private record Spot(String name, int right, int up) {}

	private static final List<Spot> WALL = List.of(
		new Spot("hill_drone", -8, 1), new Spot("picnic", -3, 0), new Spot("reading_room", 1, 0), new Spot("candle", 6, 1),
		new Spot("stairwell", -8, 4), new Spot("mill", -5, 4), new Spot("afterglow", -2, 4), new Spot("turned", 1, 4), new Spot("neighbor", 4, 4), new Spot("passerby", 7, 4));

	static void rig(Rig rig) {
		for (PaintingEntity old : rig.world.getEntitiesByClass(PaintingEntity.class, new Box(rig.at(5, 0, 3)).expand(10, 5, 10), p -> variant(p.getVariant()).isPresent())) old.discard();
		for (PaintingEntity painting : hang(rig)) rig.world.spawnEntity(painting);
	}

	/** Builds the wall, and the paintings in their places, not yet in the world. */
	private static List<PaintingEntity> hang(Rig rig) {
		rig.clear(1, 6, -9, 9, 7);
		rig.fill(6, 6, -9, 9, 0, 6, Blocks.WHITE_CONCRETE);
		var variants = rig.world.getRegistryManager().getOrThrow(RegistryKeys.PAINTING_VARIANT);
		List<PaintingEntity> out = new ArrayList<>();
		for (Spot s : WALL) variants.getOptional(RegistryKey.of(RegistryKeys.PAINTING_VARIANT, Paratech.id(s.name))).ifPresent(v ->
			// vanilla counts from the middle block, the one to the left of and below the middle when there are two
			out.add(new PaintingEntity(rig.world, rig.at(5, s.right + (v.value().width() - 1) / 2, s.up + (v.value().height() - 1) / 2), rig.forward.getOpposite(), v)));
		return out;
	}

	private static Optional<RegistryKey<PaintingVariant>> variant(RegistryEntry<PaintingVariant> v) { return v.getKey().filter(k -> k.getValue().getNamespace().equals(Paratech.MOD_ID)); }

	static void run(Rig rig, BiConsumer<Boolean, String> check) {
		var variants = rig.world.getRegistryManager().getOrThrow(RegistryKeys.PAINTING_VARIANT);
		var ours = variants.streamEntries().filter(v -> variant(v).isPresent()).toList();
		check.accept(ours.size() == WALL.size() && WALL.stream().allMatch(s -> ours.stream().anyMatch(v -> v.matchesId(Paratech.id(s.name)))), "the rig has every painting, " + ours.size());
		JsonObject lang = JsonParser.parseReader(new InputStreamReader(file("lang/en_us.json"), StandardCharsets.UTF_8)).getAsJsonObject();
		for (var v : ours) {
			String name = v.registryKey().getValue().getPath();
			check.accept(v.isIn(PaintingVariantTags.PLACEABLE), name + " can come from a painting item");
			for (String part : new String[]{"title", "author"}) check.accept(lang.has("painting.paratech." + name + "." + part), name + " has no " + part);
			check.accept(v.value().title().isPresent() && v.value().author().isPresent(), name + " shows its title and author");
			try (InputStream in = file("textures/painting/" + v.value().assetId().getPath() + ".png")) {
				var size = in == null ? null : javax.imageio.ImageIO.read(in);
				check.accept(size != null && size.getWidth() == 16 * v.value().width() && size.getHeight() == 16 * v.value().height(), name + " has a picture of its size");
			} catch (java.io.IOException e) { check.accept(false, name + "'s picture can't be read"); }
		}
		List<PaintingEntity> hung = hang(rig);   // only tried for size: an entity this far out might not be found again to clear away
		for (PaintingEntity a : hung) {
			String name = variant(a.getVariant()).orElseThrow().getValue().getPath();
			check.accept(a.canStayAttached(), name + " fits on the wall");
			check.accept(hung.stream().noneMatch(b -> b != a && b.getBoundingBox().contract(0.01).intersects(a.getBoundingBox().contract(0.01))), name + " covers no other");
		}
		// a world saved with one whose variant is gone, as when the mod is switched off, still loads it as some other painting
		NbtCompound saved = hung.get(0).writeNbt(new NbtCompound());
		check.accept(saved.getString("variant").equals("paratech:" + WALL.get(0).name), "a painting saves which it is, " + saved.get("variant"));
		saved.putString("variant", "paratech:gone");
		PaintingEntity back = new PaintingEntity(net.minecraft.entity.EntityType.PAINTING, rig.world);
		back.readNbt(saved);
		check.accept(back.getVariant() != null && back.getVariant().hasKeyAndValue(), "one whose variant is gone becomes another");
	}

	private static InputStream file(String path) { return PaintingChecks.class.getResourceAsStream("/assets/paratech/" + path); }

	private PaintingChecks() {}
}
