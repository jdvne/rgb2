package org.devines.paratech.command;

import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.block.LecternBlock;
import net.minecraft.block.entity.LecternBlockEntity;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.util.Language;
import net.minecraft.util.math.BlockPos;
import org.devines.paratech.world.BuiltPiece;
import org.devines.paratech.world.LibraryLayout;
import org.devines.paratech.world.LibraryPoems;

import java.util.function.BiConsumer;
import java.util.stream.IntStream;

/** The part of {@link Selftest} for the Quiet Library's lectern, its book of poems, and the wood it is built of. */
final class PoemChecks {
	static void run(Rig r, BiConsumer<Boolean, String> check) {
		BlockPos desk = null;
		for (BlockPos p : BlockPos.iterate(r.at(1, -7, 0), r.at(17, 7, LibraryLayout.TOP))) if (r.world.getBlockState(p).isOf(Blocks.LECTERN)) desk = p.toImmutable();
		check.accept(desk != null && shown(r, desk), "the poems lie on the lectern");

		int lecterns = 0, poems = 0;
		for (long seed = 0; seed < 2_000; seed++) {
			LibraryLayout.Plan plan = LibraryLayout.plan(seed);
			if (!plan.table()) lecterns++;
			if (plan.poems()) poems++;
			check.accept(!(plan.table() && plan.poems()) && (plan.table() || plan.blocks().get(LibraryLayout.DESK).get(LecternBlock.HAS_BOOK) == plan.poems()), "library " + seed + " shows a book only where it has one");
			if (seed < 20) for (Block no : new Block[]{Blocks.BIRCH_LOG, Blocks.STONE_BRICKS}) check.accept(plan.blocks().values().stream().noneMatch(s -> s.isOf(no)), "no " + no + " in a library");
		}
		check.accept(Math.abs(poems / (double) lecterns - 0.75) < 0.04, "three lecterns in four have the poems, got " + poems + " of " + lecterns);
		// through the seeds the rig doesn't pick: an empty lectern stays empty
		long bare = 0;
		while (LibraryLayout.plan(bare).table() || LibraryLayout.plan(bare).poems()) bare++;
		BuiltPiece piece = Rigs.library(r, bare);
		check.accept(r.world.getBlockEntity(piece.toWorld(LibraryLayout.DESK)) instanceof LecternBlockEntity l && l.getBook().isEmpty(), "the other lecterns are empty");

		for (int i = 0; i <= LibraryPoems.SUBJECTS.size(); i++) {
			String text = Language.getInstance().get(LibraryPoems.page(i), "");
			String[] lines = text.split("\n");
			check.accept(!text.isBlank() && lines.length <= 14 && IntStream.range(0, lines.length).allMatch(n -> lines[n].length() <= 22), "poem " + i + " is there and fits on its page");
		}
		check.accept(!Language.getInstance().hasTranslation(LibraryPoems.page(LibraryPoems.SUBJECTS.size() + 1)), "every poem written is in the book");
	}

	private static boolean shown(Rig r, BlockPos desk) {
		if (!r.world.getBlockState(desk).get(LecternBlock.HAS_BOOK) || !(r.world.getBlockEntity(desk) instanceof LecternBlockEntity lectern)) return false;
		var content = lectern.getBook().get(DataComponentTypes.WRITTEN_BOOK_CONTENT);
		return content != null && content.pages().size() == LibraryPoems.SUBJECTS.size() + 1;
	}

	private PoemChecks() {}
}
