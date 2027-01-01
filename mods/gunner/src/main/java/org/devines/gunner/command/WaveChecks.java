package org.devines.gunner.command;

import net.fabricmc.fabric.api.entity.FakePlayer;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Difficulty;
import net.minecraft.world.GameMode;
import org.devines.gunner.Arsenal;
import org.devines.gunner.Gun;
import org.devines.gunner.ModData;
import org.devines.gunner.Tuning;
import org.devines.gunner.mob.Doglin;
import org.devines.gunner.wave.WaveSpots;
import org.devines.gunner.wave.Waves;
import org.devines.packcore.Light;

import java.util.List;
import java.util.function.BiConsumer;

/** The part of {@link Selftest} for Grunt Waves: when they come, how many, and from where. */
final class WaveChecks {
	private static final int WIDE = 56;

	private final ServerWorld world;
	private final FakePlayer player;
	private final BlockPos here;
	private final BiConsumer<Boolean, String> check;

	WaveChecks(ServerWorld world, FakePlayer player, BlockPos here, BiConsumer<Boolean, String> check) {
		this.world = world;
		this.player = player;
		this.here = here;
		this.check = check;
	}

	void run() {
		Difficulty was = world.getDifficulty();
		GameMode mode = player.interactionManager.getGameMode();
		Waves.Clock clock = player.getAttached(ModData.WAVES);
		Long armed = player.getAttached(ModData.ARMED_SINCE);
		try {
			world.getServer().setDifficulty(Difficulty.NORMAL, true);
			player.changeGameMode(GameMode.SURVIVAL);
			clock();
			open();
			cave();
		} finally {
			world.getServer().setDifficulty(was, true);
			player.changeGameMode(mode);
			player.setAttached(ModData.WAVES, clock);
			player.setAttached(ModData.ARMED_SINCE, armed);
		}
	}

	private void clock() {
		Arsenal.forget(player);
		boolean before = Waves.runs(player);
		player.setAttached(ModData.ARMED_SINCE, 0L);
		check.accept(!before && Waves.runs(player), "a player's time runs from their first gun on");
		player.changeGameMode(GameMode.CREATIVE);
		boolean creative = Waves.runs(player);
		player.changeGameMode(GameMode.SURVIVAL);
		world.getServer().setDifficulty(Difficulty.PEACEFUL, true);
		check.accept(!creative && !Waves.runs(player), "not in Creative, nor in Peaceful");
		world.getServer().setDifficulty(Difficulty.NORMAL, true);

		player.removeAttached(ModData.WAVES);
		Waves.pass(player, 1);
		Waves.pass(player, 11_000); // a night slept through
		Waves.pass(player, -500);   // somebody turned the clock back
		Waves.pass(player, 0);      // or stopped it
		check.accept(Waves.clock(player).time() == 11_003, "a slept night counts, a clock that is set doesn't, got " + Waves.clock(player).time());
		Waves.set(player, new Waves.Clock(0, Tuning.WAVE_EVERY - 5_000));
		Waves.pass(player, 11_000);
		check.accept(Waves.clock(player).left() == Tuning.WAVE_WARNINGS[0], "no night skips a warning, " + Waves.clock(player).left() + " ticks left");
		check.accept(Tuning.WAVE_EVERY == 480_000 && Waves.clock(player).fought() == 0, "20 days between waves");
		int last = 0;
		for (int i = 1; i < 40; i++) { check.accept(Tuning.waveSize(i) >= last && Tuning.waveSize(i) <= Tuning.WAVE_MOST, "waves grow, up to a point"); last = Tuning.waveSize(i); }
		check.accept(Tuning.waveSize(1) == 2 && Tuning.waveSize(2) == 3 && last == 12, "from 2, one more each time, to 12, got " + last);
	}

	private void set(BlockPos p, BlockState state) { world.setBlockState(p, state, Block.NOTIFY_LISTENERS | Block.FORCE_STATE); }

	/** A meadow in the sky. */
	private void open() {
		BlockPos lo = here.add(-WIDE, -1, -WIDE), hi = here.add(WIDE, -1, WIDE);
		for (int x = -4; x <= 4; x++) for (int z = -4; z <= 4; z++) world.getChunk((here.getX() >> 4) + x, (here.getZ() >> 4) + z);
		try {
			for (BlockPos p : BlockPos.iterate(lo, hi)) set(p, Blocks.GRASS_BLOCK.getDefaultState());
			check.accept(!WaveSpots.underground(world, player), "a meadow isn't underground");
			for (int i = 0; i < 8; i++) {
				double angle = i * Math.PI / 4;
				List<BlockPos> spots = WaveSpots.find(world, player, angle, 12);
				check.accept(spots.size() == 12 && spots.stream().allMatch(p -> p.getY() == here.getY() && far(p) >= Tuning.WAVE_UNSEEN && far(p) < Tuning.WAVE_FAR + 7), "in the open they come from where they aren't seen appearing, got " + spots);
				if (!spots.isEmpty()) check.accept(Math.cos(Math.atan2(spots.getFirst().getZ() - here.getZ(), spots.getFirst().getX() - here.getX()) - angle) > 0.85, "and from where they were heard");
			}
			Waves.set(player, new Waves.Clock(3, Tuning.WAVE_EVERY - 1));
			List<Doglin> came = Waves.attack(player, 0);
			check.accept(came.size() == 5 && Waves.clock(player).fought() == 4 && Waves.clock(player).time() == 0, "the fourth wave has 5, and then the next 20 days begin, got " + came.size() + " and " + Waves.clock(player));
			check.accept(came.stream().allMatch(d -> d.isPersistent() && d.wave() == 4 && player.getUuid().equals(d.quarry()) && Gun.of(d.getMainHandStack()) != null), "they don't despawn, are armed and know whom they are after");
			came.forEach(Entity::discard);
			for (BlockPos p : BlockPos.iterate(lo, hi)) set(p, Blocks.STONE_BRICKS.getDefaultState());
			check.accept(WaveSpots.find(world, player, 0, 3).isEmpty(), "never on what somebody built");
			Waves.set(player, new Waves.Clock(3, Tuning.WAVE_EVERY - 1));
			for (int i = 0; i <= Tuning.WAVE_GIVE_UP; i++) Waves.pass(player, 1);
			check.accept(Waves.clock(player).fought() == 3 && Waves.clock(player).time() == 0, "a wave with nowhere to come from passes by, got " + Waves.clock(player));
		} finally {
			for (BlockPos p : BlockPos.iterate(lo, hi)) set(p, Blocks.AIR.getDefaultState());
		}
	}

	/** A winding tunnel in a block of stone, and a closed, lit room with a plank floor beside it. */
	private void cave() {
		BlockPos lo = here.add(-12, -3, -12), hi = here.add(44, 14, 12);
		try {
			for (BlockPos p : BlockPos.iterate(lo, hi)) set(p, Blocks.STONE.getDefaultState());
			for (int x = -2; x <= 42; x++) for (int z = x / 12 % 2 == 0 ? -3 : 0; z <= (x / 12 % 2 == 0 ? 0 : 3); z++) for (int y = 0; y < 3; y++) set(here.add(x, y, z), Blocks.AIR.getDefaultState());
			for (BlockPos p : BlockPos.iterate(here.add(20, 6, -6), here.add(34, 8, 6))) set(p, (p.getY() == here.getY() + 6 ? Blocks.OAK_PLANKS : Blocks.AIR).getDefaultState());
			for (int x = lo.getX() >> 4; x <= hi.getX() >> 4; x++) for (int z = lo.getZ() >> 4; z <= hi.getZ() >> 4; z++) Light.settle(world, new BlockPos(x << 4, here.getY(), z << 4));
			check.accept(WaveSpots.underground(world, player), "a tunnel under 12 blocks of stone is underground");
			List<BlockPos> spots = WaveSpots.find(world, player, 0, 6);
			check.accept(spots.size() == 6 && spots.stream().allMatch(p -> p.getY() == here.getY() && far(p) >= Tuning.WAVE_CAVE_NEAR - 1), "underground they come down the tunnel, not in the room over it, got " + spots);
			for (int x = 6; x <= 42; x += 4) for (int z = -3; z <= 3; z++) if (world.getBlockState(here.add(x, 0, z)).isAir()) { set(here.add(x, 0, z), Blocks.TORCH.getDefaultState()); break; }
			for (int x = lo.getX() >> 4; x <= hi.getX() >> 4; x++) for (int z = lo.getZ() >> 4; z <= hi.getZ() >> 4; z++) Light.settle(world, new BlockPos(x << 4, here.getY(), z << 4));
			check.accept(WaveSpots.find(world, player, 0, 6).stream().noneMatch(p -> p.getY() == here.getY()), "and not where it is lit");
		} finally { for (BlockPos p : BlockPos.iterate(lo, hi)) set(p, Blocks.AIR.getDefaultState()); }
	}

	private double far(BlockPos p) { return Vec3d.ofBottomCenter(p).distanceTo(player.getPos()); }
}
