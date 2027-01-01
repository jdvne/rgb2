package org.devines.paratech.world;

import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.WrittenBookContentComponent;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.text.RawFilteredPair;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;

/** The book on a Quiet Library's lectern: a poem for each other structure, none of them named. The poems are in the language file, a page each. */
public final class LibraryPoems {
	/** What the pages after the first are about, in order. A new structure takes a name here and a page {@code book.paratech.poems.<n>}. */
	public static final List<String> SUBJECTS = List.of("large drone", "small drone", "paraspatial staircase", "basalt obelisk", "micro-factory", "sealed chamber");
	/** Pages other mods add for their structures, as language keys; they come last. A mod adds its own while the game starts. */
	public static final List<String> MORE = new ArrayList<>();
	/** Written on every copy, so not translated; a title has room for 32 letters. */
	private static final String TITLE = "Things Among the Birches", AUTHOR = "a quiet reader";

	/** The first page, one for each subject, and those of other mods. */
	public static int pages() { return 1 + SUBJECTS.size() + MORE.size(); }

	public static String page(int i) { return i <= SUBJECTS.size() ? "book.paratech.poems." + i : MORE.get(i - SUBJECTS.size() - 1); }

	public static ItemStack book() {
		ItemStack book = new ItemStack(Items.WRITTEN_BOOK);
		List<RawFilteredPair<Text>> pages = IntStream.range(0, pages()).mapToObj(i -> RawFilteredPair.of((Text) Text.translatable(page(i)))).toList();
		book.set(DataComponentTypes.WRITTEN_BOOK_CONTENT, new WrittenBookContentComponent(RawFilteredPair.of(TITLE), AUTHOR, 0, pages, true));
		return book;
	}

	private LibraryPoems() {}
}
