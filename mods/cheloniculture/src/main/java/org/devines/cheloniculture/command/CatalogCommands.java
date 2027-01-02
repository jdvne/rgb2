package org.devines.cheloniculture.command;

import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.mojang.serialization.JsonOps;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.fabricmc.fabric.impl.attachment.sync.AttachmentChange;
import net.fabricmc.fabric.impl.attachment.sync.AttachmentTargetInfo;
import net.minecraft.entity.passive.TurtleEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import org.devines.cheloniculture.ModAttachments;
import org.devines.cheloniculture.ModItems;
import org.devines.cheloniculture.TurtleHooks;
import org.devines.cheloniculture.genetics.Catalog;
import org.devines.cheloniculture.genetics.Gene;
import org.devines.cheloniculture.genetics.Genome;
import org.devines.cheloniculture.genetics.Trait;
import org.devines.cheloniculture.genetics.TurtleType;
import org.devines.cheloniculture.genetics.TurtleTypes;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiConsumer;

/** {@code /cheloniculture catalog fill [type]|some|almost|clear}: sets what the player has scanned. And the self-test of the catalog. */
final class CatalogCommands {
	static LiteralArgumentBuilder<ServerCommandSource> node(SuggestionProvider<ServerCommandSource> types) {
		return CommandManager.literal("catalog")
			.then(CommandManager.literal("fill").executes(c -> set(c, full(Catalog.EMPTY, TurtleTypes.all())))
				.then(CommandManager.argument("type", StringArgumentType.word()).suggests(types).executes(c -> {
					String id = StringArgumentType.getString(c, "type");
					if (!TurtleTypes.exists(id)) { c.getSource().sendError(Text.literal("Unknown type: " + id)); return 0; }
					return set(c, full(Catalog.of(c.getSource().getPlayerOrThrow()), List.of(TurtleTypes.byId(id))));
				})))
			.then(CommandManager.literal("some").executes(c -> set(c, some())))
			.then(CommandManager.literal("almost").executes(c -> set(c, almost())))
			.then(CommandManager.literal("clear").executes(c -> set(c, Catalog.EMPTY)));
	}

	private static int set(CommandContext<ServerCommandSource> c, Catalog catalog) throws CommandSyntaxException {
		Catalog.set(c.getSource().getPlayerOrThrow(), catalog);
		c.getSource().sendFeedback(() -> Text.literal("Turtle Types " + Catalog.percent(catalog.typeShare()) + ", Complete Genome " + Catalog.percent(catalog.genomeShare())), false);
		return 1;
	}

	private static Genome at(TurtleType type, List<Trait> genes, float level) {
		Map<Gene, Float> values = new EnumMap<>(Gene.class);
		for (Gene g : Gene.values()) values.put(g, level);
		return Genome.of(type, genes, values, false);
	}

	/** As if turtles with every gene and every value of these types had been scanned. */
	private static Catalog full(Catalog catalog, List<TurtleType> types) {
		for (TurtleType type : types) {
			for (Trait gene : Trait.values()) catalog = catalog.with(at(type, List.of(gene), 5));
			for (int level = 0; level <= Gene.MAX_LEVEL; level++) catalog = catalog.with(at(type, List.of(), level));
		}
		return catalog;
	}

	/** Every other type, each with a few genes and values. */
	private static Catalog some() {
		Catalog catalog = Catalog.EMPTY;
		List<TurtleType> all = TurtleTypes.all();
		Trait[] genes = Trait.values();
		for (int i = 0; i < all.size(); i += 2) for (int k = 0; k <= i % 5; k++)
			catalog = catalog.with(at(all.get(i), List.of(genes[(i + k * 5) % genes.length], genes[(i + k * 5 + 7) % genes.length]), 3 + k));
		return catalog;
	}

	/** Everything but the Thorny gene on a vanilla turtle. */
	private static Catalog almost() {
		Catalog catalog = full(Catalog.EMPTY, TurtleTypes.all().stream().filter(t -> t != TurtleTypes.GREEN).toList());
		for (Trait gene : Trait.values()) if (gene != Trait.THORNY) catalog = catalog.with(at(TurtleTypes.GREEN, List.of(gene), 5));
		return catalog;
	}

	// ---- self-test -------------------------------------------------------------------------------------------------

	static void check(ServerWorld world, BlockPos at, BiConsumer<Boolean, String> check) {
		rules(check);
		synced(world, check);
		var player = FakePlayer.get(world);
		var other = FakePlayer.get(world, new GameProfile(UUID.nameUUIDFromBytes("catalog".getBytes()), "catalog"));
		Catalog.set(player, Catalog.EMPTY);
		ItemStack held = player.getMainHandStack(), scanner = new ItemStack(ModItems.GENOME_SCANNER);
		player.setStackInHand(Hand.MAIN_HAND, scanner);

		TurtleEntity turtle = ChelonicultureCommand.spawnTurtle(world, Vec3d.ofBottomCenter(at), TurtleTypes.DIRT, true, false);
		TurtleHooks.setGenome(turtle, at(TurtleTypes.DIRT, List.of(Trait.FAST, Trait.THORNY), 6.6f));
		check.accept(player.interact(turtle, Hand.MAIN_HAND).isAccepted(), "the scanner scans a turtle");
		Catalog mine = Catalog.of(player);
		check.accept(mine.scanned(TurtleTypes.DIRT) && mine.types().size() == 1, "scanning a wild hatchling enters its type in the catalog, got " + mine.types().keySet());
		check.accept(mine.found(TurtleTypes.DIRT, Trait.FAST) && mine.found(TurtleTypes.DIRT, Trait.THORNY) && !mine.found(TurtleTypes.DIRT, Trait.SLOW), "...with its slot genes");
		check.accept(mine.found(TurtleTypes.DIRT, Gene.SPEED, 7) && !mine.found(TurtleTypes.DIRT, Gene.SPEED, 6), "...and its values, 6.6 as 7");
		check.accept(Catalog.of(other).types().isEmpty(), "one player's scan is not another's");
		player.interact(turtle, Hand.MAIN_HAND);
		check.accept(Catalog.of(player) == mine, "scanning the same turtle again changes nothing");
		turtle.discard();
		check.accept(scanner.use(world, player, Hand.MAIN_HAND).isAccepted() && Catalog.of(player) == mine, "used in the air, the scanner answers and records nothing");
		check.accept(ModAttachments.CATALOG.copyOnDeath() && ModAttachments.CATALOG.isPersistent(), "the catalog is saved, and kept through death");
		Catalog.set(player, Catalog.EMPTY);
		player.setStackInHand(Hand.MAIN_HAND, held);
	}

	/** As Fabric syncs it: what the player's client gets is the same catalog, and even a full one leaves room for four times the types. */
	private static void synced(ServerWorld world, BiConsumer<Boolean, String> check) {
		for (Catalog catalog : List.of(Catalog.EMPTY, some(), almost(), full(Catalog.EMPTY, TurtleTypes.all()))) try {
			AttachmentChange sent = AttachmentChange.create(new AttachmentTargetInfo.EntityTarget(0), ModAttachments.CATALOG, catalog, world.getRegistryManager());
			check.accept(catalog.equals(sent.decodeValue(world.getRegistryManager())), "the client gets the catalog of " + catalog.types().size() + " types as it is");
			check.accept(sent.data().length <= 4096, "a synced catalog stays within 4 KB (Fabric stops at 32), got " + sent.data().length + " for " + catalog.types().size() + " types");
		} catch (RuntimeException e) {
			check.accept(false, "a catalog of " + catalog.types().size() + " types can be synced, got " + e.getMessage());
		}
	}

	private static void rules(BiConsumer<Boolean, String> check) {
		Catalog full = full(Catalog.EMPTY, TurtleTypes.all()), almost = almost();
		check.accept(full.typeShare() == 1 && full.genomeShare() == 1, "every gene on every type is 100%, got " + full.genomeShare());
		check.accept(Catalog.percent(almost.typeShare()).equals("100%") && Catalog.percent(almost.genomeShare()).equals("99.9%"), "one gene short is not 100%, got " + Catalog.percent(almost.genomeShare()));
		check.accept(almost.with(at(TurtleTypes.GREEN, List.of(Trait.THORNY), 5)).genomeShare() == 1, "...and the last gene makes it 100%");
		check.accept(Catalog.percent(0).equals("0%") && Catalog.percent(0.29).equals("29%") && Catalog.percent(0.1239).equals("12.3%"), "percentages are rounded down to a tenth");
		check.accept(Catalog.CODEC.parse(JsonOps.INSTANCE, Catalog.CODEC.encodeStart(JsonOps.INSTANCE, some()).getOrThrow()).getOrThrow().equals(some()), "a catalog survives saving");
		check.accept(TurtleTypes.generation(TurtleTypes.RED) == 1 && TurtleTypes.generation(TurtleTypes.SAND) == 6 && TurtleTypes.generation(TurtleTypes.WORLD) == 14, "a Red Turtle is generation 1, a Sand Turtle 6, a World Turtle 14");
		List<TurtleType> order = TurtleTypes.byGeneration();
		check.accept(Set.copyOf(order).equals(Set.copyOf(TurtleTypes.all())) && order.size() == TurtleTypes.all().size(), "the catalog's order has every type once");
		for (int i = 1; i < order.size(); i++)
			if (TurtleTypes.generation(order.get(i - 1)) > TurtleTypes.generation(order.get(i))) check.accept(false, order.get(i).id() + " comes after a type of a later generation");
		for (TurtleType type : TurtleTypes.all()) for (Gene gene : Gene.values()) for (int level = 0; level <= Gene.MAX_LEVEL; level++)
			if (full.found(type, gene, level) != Catalog.possible(type, gene, level)) check.accept(false, type.id() + " " + gene + " " + level + ": what can't be found must not be shown as missing");
	}

	private CatalogCommands() {}
}
