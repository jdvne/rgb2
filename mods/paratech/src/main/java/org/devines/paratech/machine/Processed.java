package org.devines.paratech.machine;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import org.devines.paratech.Rf;

import java.util.List;

/** How far a processing experiment has got: the cogs it has taken in, and the ticks spent on the next one (or, after the last, on the end). */
public record Processed(int iron, int steel, int scrantonum, int ticks) {
	public static final Processed NONE = new Processed(0, 0, 0, 0);
	public static final Codec<Processed> CODEC = RecordCodecBuilder.create(i -> i.group(
		Codec.intRange(0, Rf.EXPERIMENT_IRON).fieldOf("iron").forGetter(Processed::iron),
		Codec.intRange(0, Rf.EXPERIMENT_STEEL).fieldOf("steel").forGetter(Processed::steel),
		Codec.intRange(0, Rf.EXPERIMENT_SCRANTONUM).fieldOf("scrantonum").forGetter(Processed::scrantonum),
		Codec.intRange(0, Rf.EXPERIMENT_END_TICKS).fieldOf("ticks").forGetter(Processed::ticks)
	).apply(i, Processed::new));
	public static final PacketCodec<ByteBuf, Processed> PACKET_CODEC = PacketCodec.tuple(PacketCodecs.VAR_INT, Processed::iron, PacketCodecs.VAR_INT, Processed::steel,
		PacketCodecs.VAR_INT, Processed::scrantonum, PacketCodecs.VAR_INT, Processed::ticks, Processed::new);
	/** Everything taken in and the end over. */
	public static final Processed ALL = new Processed(Rf.EXPERIMENT_IRON, Rf.EXPERIMENT_STEEL, Rf.EXPERIMENT_SCRANTONUM, Rf.EXPERIMENT_END_TICKS);

	/** Ticks a whole run takes. */
	public static final int TOTAL_TICKS = (Rf.EXPERIMENT_IRON + Rf.EXPERIMENT_STEEL + Rf.EXPERIMENT_SCRANTONUM) * Rf.EXPERIMENT_COG_TICKS + Rf.EXPERIMENT_END_TICKS;

	public int cogs() { return iron + steel + scrantonum; }
	/** The cogs of one kind taken in: 0 iron, 1 carbon steel, 2 scrantonum. */
	public int of(int kind) { return List.of(iron, steel, scrantonum).get(kind); }
	public boolean allCogs() { return iron >= Rf.EXPERIMENT_IRON && steel >= Rf.EXPERIMENT_STEEL && scrantonum >= Rf.EXPERIMENT_SCRANTONUM; }
	public boolean complete() { return allCogs() && ticks >= Rf.EXPERIMENT_END_TICKS; }
	/** Ticks of work done, of {@link #TOTAL_TICKS}. */
	public int ticksDone() { return cogs() * Rf.EXPERIMENT_COG_TICKS + ticks; }

	Processed tick() { return new Processed(iron, steel, scrantonum, ticks + 1); }

	/** One more cog of this kind, and the clock back to 0. */
	Processed cog(int kind) { return new Processed(iron + (kind == 0 ? 1 : 0), steel + (kind == 1 ? 1 : 0), scrantonum + (kind == 2 ? 1 : 0), 0); }
}
