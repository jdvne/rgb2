package org.devines.paratech.command;

import org.devines.paratech.memetic.SplitVision;
import org.devines.paratech.memetic.SplitVision.View;

import java.util.function.BiConsumer;

/** The self test's part for the geometry of Split Vision. What the client makes of it can only be seen. */
final class SplitVisionChecks {
	/** The ordinary view of a 16:9 screen at a field of view of 70. */
	private static final double HIGH = Math.tan(Math.toRadians(35)), WIDE = HIGH * 16 / 9;

	static void run(BiConsumer<Boolean, String> check) {
		for (double at = 0; at <= 1; at += 0.25) for (boolean right : new boolean[]{false, true}) {
			double x = right ? at : -at;
			double[] same = SplitVision.view(WIDE, HIGH, 0, 1, 6, 1).source(right, x, at);
			check.accept(near(same[0], x) && near(same[1], at), "with the eyes together the view is the ordinary one, at " + x);
			View still = SplitVision.view(WIDE, HIGH, 1, 0, 6, 1);
			double[] one = still.source(right, x, at), other = still.source(!right, -x, at);
			check.accept(near(one[0], -other[0]) && near(one[1], other[1]), "without the lazy eye the halves are mirror images, at " + x);
		}
		check.accept(SplitVision.view(WIDE, HIGH, 1, 0, 3, 1).equals(SplitVision.view(WIDE, HIGH, 1, 0, 9, 1)), "with Distortion Effects off the eyes keep still");

		View view = SplitVision.view(WIDE, HIGH, 1, 1, 0, 1);
		double side = Math.toDegrees(Math.atan(view.source(true, 1, 0)[0] * view.wide()));
		check.accept(side > 60 && side < 75, "you see further to the side than before (51 degrees), " + side);

		// wherever the lazy eye is and whatever the screen: no point of it lies outside the picture, and the other eye sees what is ahead
		for (double screen : new double[]{1, 4 / 3d, 16 / 9d, 21 / 9d, 32 / 9d}) for (double fov : new double[]{30, 70, 110}) for (long seed = 0; seed < 6; seed++) for (double split = 0; split <= 1; split += 0.25) for (double time = 0; time < 40; time += 2.5) {
			double high = Math.tan(Math.toRadians(fov / 2)), wide = high * screen;
			View v = SplitVision.view(wide, high, split, 1, time, seed);
			double most = 0;
			for (boolean right : new boolean[]{false, true}) {
				for (double x = 0; x <= 1; x += 0.25) for (double y = -1; y <= 1; y += 0.5) {
					double[] from = v.source(right, right ? x : -x, y);
					most = Math.max(most, Math.max(Math.abs(from[0]), Math.abs(from[1])));
				}
				double[] aim = v.aim(right);
				if (aim == null) { check.accept(right != SplitVision.leftIsLazy(seed), "only the lazy eye may lose sight of what is ahead"); continue; }
				double[] ahead = v.source(right, aim[0], aim[1]);
				check.accept(near(ahead[0], 0) && near(ahead[1], 0), "a crosshair is at what is straight ahead, off by " + ahead[0] + ", " + ahead[1]);
			}
			check.accept(most <= 1 + 1e-9, "the picture is wide enough, " + most + " at " + screen + ", fov " + fov + ", split " + split);
		}

		int left = 0;
		for (long seed = 0; seed < 50; seed++) {
			if (SplitVision.leftIsLazy(seed)) left++;
			SplitVision.Eye last = SplitVision.stray(0, seed);
			check.accept(last.yaw() == 0 && last.pitch() == 0, "the lazy eye starts from its place");
			double fastest = 0, farthest = 0, in = 0, out = 0, up = 0;
			for (int i = 1; i < 60 * 30; i++) {
				SplitVision.Eye now = SplitVision.stray(i / 30d, seed);
				fastest = Math.max(fastest, Math.toDegrees(Math.hypot(now.yaw() - last.yaw(), now.pitch() - last.pitch())) * 30);
				in = Math.max(in, -Math.toDegrees(now.yaw()));
				out = Math.max(out, Math.toDegrees(now.yaw()));
				up = Math.max(up, Math.abs(Math.toDegrees(now.pitch())));
				farthest = Math.max(farthest, Math.toDegrees(Math.hypot(now.yaw(), now.pitch())));
				last = now;
			}
			check.accept(fastest < 4 && farthest > 1, "it wanders, slowly and without a jump: " + fastest + " degrees a second, " + farthest + " far");
			check.accept(in <= SplitVision.STRAY_IN && out <= SplitVision.STRAY_OUT && up <= SplitVision.STRAY_UP, "and not too far: " + in + " in, " + out + " out, " + up + " up");
		}
		check.accept(left > 10 && left < 40, "some have a lazy left eye, others a right one, " + left + " of 50");

		// turning apart, and looking with one eye: no jump on the way, whatever the lazy eye does meanwhile
		double[] last = null;
		for (int i = 0; i <= 100; i++) {
			double[] now = SplitVision.view(WIDE, HIGH, SplitVision.smooth(i / 100d), 1, 5 + i / 100d, 3).source(true, 0.5, 0.5);
			if (last != null) check.accept(Math.hypot(now[0] - last[0], now[1] - last[1]) < 0.02, "the eyes turn apart smoothly");
			last = now;
		}
		check.accept(SplitVision.twoEyes(0.75) == 0 && SplitVision.twoEyes(0.1) == 0, "aiming a gun or looking through a spyglass takes one eye");
		check.accept(SplitVision.twoEyes(0.85) == 1 && SplitVision.twoEyes(1.15) == 1, "a drawn bow or a sprint doesn't");
	}

	private static boolean near(double a, double b) { return Math.abs(a - b) < 1e-9; }

	private SplitVisionChecks() {}
}
