package org.devines.paratech.bridge;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemUsageContext;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.GlobalPos;
import net.minecraft.world.World;
import org.devines.packcore.PackCore;
import org.devines.paratech.ModComponents;

import java.util.List;

/** Click one bridge, then another of its kind, and they are linked. Sneak and use to forget the first. */
public class LinkingToolItem extends Item {
	/** The bridge clicked first. */
	public record First(GlobalPos at, BridgeKind kind) {
		public static final Codec<First> CODEC = RecordCodecBuilder.create(i -> i.group(GlobalPos.CODEC.fieldOf("at").forGetter(First::at), BridgeKind.CODEC.fieldOf("kind").forGetter(First::kind)).apply(i, First::new));
		public static final PacketCodec<io.netty.buffer.ByteBuf, First> PACKET_CODEC = PacketCodec.tuple(GlobalPos.PACKET_CODEC, First::at, BridgeKind.PACKET_CODEC, First::kind, First::new);
	}

	public LinkingToolItem(Settings settings) { super(settings); }

	@Override
	public ActionResult useOnBlock(ItemUsageContext ctx) {
		PlayerEntity player = ctx.getPlayer();
		if (player == null) return ActionResult.PASS;
		if (player.isSneaking()) return clear(ctx.getWorld(), player, ctx.getStack());
		if (!(ctx.getWorld().getBlockState(ctx.getBlockPos()).getBlock() instanceof BridgeBlock bridge)) return ActionResult.PASS;
		if (ctx.getWorld() instanceof ServerWorld world) player.sendMessage(click(world, ctx.getBlockPos(), bridge.kind, ctx.getStack()), true);
		return ActionResult.SUCCESS;
	}

	@Override
	public ActionResult use(World world, PlayerEntity player, Hand hand) { return player.isSneaking() ? clear(world, player, player.getStackInHand(hand)) : ActionResult.PASS; }

	private static ActionResult clear(World world, PlayerEntity player, ItemStack tool) {
		if (tool.get(ModComponents.LINK) == null) return ActionResult.PASS;
		if (!world.isClient) {
			tool.remove(ModComponents.LINK);
			player.sendMessage(Text.translatable("message.paratech.link.cleared").formatted(Formatting.GRAY), true);
		}
		return ActionResult.SUCCESS;
	}

	/** Use the tool on a bridge; returns what to tell the player. */
	public static Text click(ServerWorld world, BlockPos pos, BridgeKind kind, ItemStack tool) {
		Bridges bridges = Bridges.of(world);
		bridges.known(pos, kind);
		First first = tool.get(ModComponents.LINK);
		if (first == null) {
			tool.set(ModComponents.LINK, new First(GlobalPos.create(world.getRegistryKey(), pos.toImmutable()), kind));
			return Text.translatable("message.paratech.link.first", name(kind)).formatted(Formatting.AQUA);
		}
		if (first.at.dimension() != world.getRegistryKey()) return Text.translatable("message.paratech.link.dimension").formatted(Formatting.RED);
		BlockPos from = first.at.pos();
		int distance = BridgeKind.distance(from, pos);
		Bridges.Result result = first.kind == kind ? bridges.link(from, pos) : Bridges.Result.KIND;
		if (result == Bridges.Result.LINKED || result == Bridges.Result.GONE) tool.remove(ModComponents.LINK);
		if (result == Bridges.Result.LINKED) {
			world.playSound(null, pos, SoundEvents.BLOCK_BEACON_ACTIVATE, SoundCategory.BLOCKS, 0.6f, 1.6f);
			PackCore.signal("paratech:linked_" + kind.asString());
		}
		return switch (result) {
			case LINKED -> Text.translatable("message.paratech.link.linked", from.getX(), from.getY(), from.getZ(), distance).formatted(Formatting.GREEN);
			case SAME -> Text.translatable("message.paratech.link.same").formatted(Formatting.GRAY);
			case GONE -> Text.translatable("message.paratech.link.gone").formatted(Formatting.RED);
			case KIND -> Text.translatable("message.paratech.link.kind", name(first.kind)).formatted(Formatting.RED);
			case FAR -> Text.translatable("message.paratech.link.far", distance, kind.reach).formatted(Formatting.RED);
		};
	}

	private static Text name(BridgeKind kind) { return Text.translatable("block.paratech." + kind.asString() + "_bridge"); }

	@Override
	public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType type) {
		First first = stack.get(ModComponents.LINK);
		if (first == null) { tooltip.add(Text.translatable("tooltip.paratech.link.none").formatted(Formatting.GRAY)); return; }
		BlockPos p = first.at.pos();
		tooltip.add(Text.translatable("tooltip.paratech.link.first", name(first.kind), p.getX(), p.getY(), p.getZ()).formatted(Formatting.AQUA));
	}
}
