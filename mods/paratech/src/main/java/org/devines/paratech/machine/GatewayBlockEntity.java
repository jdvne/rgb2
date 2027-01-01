package org.devines.paratech.machine;

import net.minecraft.block.BlockState;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.World;
import org.devines.packcore.PackCore;
import org.devines.packcore.Power;
import org.devines.paratech.Feat;
import org.devines.paratech.ModBlocks;
import org.devines.paratech.Rf;
import org.devines.paratech.world.GatewayResidue;
import org.jetbrains.annotations.Nullable;

/** Stores one teleport's worth of RF. Has no screen. */
public class GatewayBlockEntity extends MachineBlockEntity {
	/** Layers at the bottom of the world that can have bedrock in them. */
	private static final int BEDROCK = 5;

	public GatewayBlockEntity(BlockPos pos, BlockState state) { super(ModBlocks.GATEWAY_EXPERIMENT_BE, pos, state, 0, Role.SINK, Rf.GATEWAY_COST); }

	/** Anywhere in the block's chunk between the bedrock and the build limit, in stone or in midair alike. */
	public static BlockPos roll(World world, BlockPos gateway, Random random) {
		ChunkPos chunk = new ChunkPos(gateway);
		int low = world.getBottomY() + BEDROCK, high = world.getTopYInclusive() - 1; // room for the head
		return new BlockPos(chunk.getStartX() + random.nextInt(16), low + random.nextInt(high - low + 1), chunk.getStartZ() + random.nextInt(16));
	}

	void activate(ServerWorld world, ServerPlayerEntity player) {
		if (energy < Rf.GATEWAY_COST) {
			player.sendMessage(Text.translatable("message.paratech.gateway_power", Power.asNumber(energy), Power.asText(Rf.GATEWAY_COST)), true);
			return;
		}
		setEnergy(energy - Rf.GATEWAY_COST);
		BlockPos to = roll(world, pos, world.getRandom());
		world.spawnParticles(ParticleTypes.REVERSE_PORTAL, player.getX(), player.getBodyY(0.5), player.getZ(), 60, 0.3, 0.6, 0.3, 0.1);
		world.playSound(null, pos, SoundEvents.ENTITY_ENDERMAN_TELEPORT, SoundCategory.BLOCKS, 1, 0.6f);
		player.stopRiding();
		player.requestTeleport(to.getX() + 0.5, to.getY(), to.getZ() + 0.5);
		leaveResidue(world, to);
		PackCore.signal("paratech:gateway");
		Feat.GATEWAY_USED.by(player);
	}

	public static GatewayResidue leaveResidue(ServerWorld world, BlockPos at) {
		GatewayResidue residue = new GatewayResidue(ModBlocks.GATEWAY_RESIDUE, world);
		residue.setPosition(at.toBottomCenterPos());
		world.spawnEntity(residue);
		return residue;
	}

	@Nullable @Override public ScreenHandler createMenu(int syncId, PlayerInventory inv, PlayerEntity player) { return null; }
}
