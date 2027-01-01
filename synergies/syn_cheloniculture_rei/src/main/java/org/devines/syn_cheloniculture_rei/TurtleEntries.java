package org.devines.syn_cheloniculture_rei;

import com.mojang.serialization.Codec;
import me.shedaniel.math.Rectangle;
import me.shedaniel.rei.api.client.entry.renderer.EntryRenderer;
import me.shedaniel.rei.api.client.gui.widgets.Tooltip;
import me.shedaniel.rei.api.client.gui.widgets.TooltipContext;
import me.shedaniel.rei.api.common.entry.EntrySerializer;
import me.shedaniel.rei.api.common.entry.EntryStack;
import me.shedaniel.rei.api.common.entry.comparison.ComparisonContext;
import me.shedaniel.rei.api.common.entry.type.EntryDefinition;
import me.shedaniel.rei.api.common.entry.type.EntryType;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.registry.tag.TagKey;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import org.devines.cheloniculture.client.TurtlePortrait;
import org.devines.cheloniculture.genetics.Marker;
import org.devines.cheloniculture.genetics.TurtleType;
import org.devines.cheloniculture.genetics.TurtleTypes;

import java.util.List;
import java.util.stream.Stream;

/** Turtle types as first-class REI entries: they are searchable, and R / U on one walks the breeding tree. */
final class TurtleEntries implements EntryDefinition<TurtleType> {
	private static final EntryRenderer<TurtleType> RENDERER = new Renderer();
	static final EntryType<TurtleType> TYPE = EntryType.deferred(Identifier.of("cheloniculture", "turtle_type"));
	static final TurtleEntries DEFINITION = new TurtleEntries();

	static EntryStack<TurtleType> of(TurtleType type) { return EntryStack.of(DEFINITION, type); }

	static Text name(TurtleType type) { return Text.translatable(type.langKey()); }

	@Override public Class<TurtleType> getValueType() { return TurtleType.class; }
	@Override public EntryType<TurtleType> getType() { return TYPE; }
	@Override public EntryRenderer<TurtleType> getRenderer() { return RENDERER; }
	@Override public Identifier getIdentifier(EntryStack<TurtleType> entry, TurtleType v) { return Identifier.of("cheloniculture", v.id()); }
	@Override public boolean isEmpty(EntryStack<TurtleType> entry, TurtleType v) { return false; }
	@Override public TurtleType copy(EntryStack<TurtleType> entry, TurtleType v) { return v; }
	@Override public TurtleType normalize(EntryStack<TurtleType> entry, TurtleType v) { return v; }
	@Override public TurtleType wildcard(EntryStack<TurtleType> entry, TurtleType v) { return v; }
	@Override public long hash(EntryStack<TurtleType> entry, TurtleType v, ComparisonContext context) { return v.id().hashCode(); }
	@Override public boolean equals(TurtleType a, TurtleType b, ComparisonContext context) { return a.id().equals(b.id()); }
	@Override public Text asFormattedText(EntryStack<TurtleType> entry, TurtleType v) { return name(v); }
	@Override public Stream<? extends TagKey<?>> getTagsFor(EntryStack<TurtleType> entry, TurtleType v) { return Stream.empty(); }

	@Override
	public EntrySerializer<TurtleType> getSerializer() {
		return new EntrySerializer<>() {
			@Override public Codec<TurtleType> codec() { return Codec.STRING.xmap(TurtleTypes::byId, TurtleType::id); }
			@Override public PacketCodec<RegistryByteBuf, TurtleType> streamCodec() { return PacketCodecs.STRING.xmap(TurtleTypes::byId, TurtleType::id).cast(); }
		};
	}

	private static final class Renderer implements EntryRenderer<TurtleType> {
		@Override
		public void render(EntryStack<TurtleType> entry, DrawContext graphics, Rectangle bounds, int mouseX, int mouseY, float delta) {
			TurtlePortrait.draw(graphics, entry.getValue(), bounds.x, bounds.y, bounds.width, bounds.height);
		}

		@Override
		public Tooltip getTooltip(EntryStack<TurtleType> entry, TooltipContext context) {
			TurtleType t = entry.getValue();
			List<Text> lines = new java.util.ArrayList<>(List.of(name(t)));
			for (Marker m : t.markers()) lines.add(Text.translatable(m.langKey()).withColor(m.color & 0xFFFFFF));
			lines.add(Text.literal("Cheloniculture").formatted(Formatting.BLUE, Formatting.ITALIC));
			return Tooltip.create(context.getPoint(), lines);
		}
	}
}
