package org.devines.tryitout;

import net.minecraft.item.ItemConvertible;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.devines.packcore.PackCore;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * One interactive tutorial: a few steps, each explained in text and optionally backed by server code that builds a scene
 * in the sandbox or changes the one already there. Make one with {@link #builder(Identifier)} and register it from your
 * mod's {@link TutorialProvider} (the {@code "tryitout"} entrypoint).
 *
 * <p>Text comes from the lang file, keyed by the id {@code ns:path}:
 * <pre>
 * tutorial.ns.path                 title
 * tutorial.ns.path.summary         one paragraph under the title
 * tutorial.ns.path.&lt;step&gt;          step title
 * tutorial.ns.path.&lt;step&gt;.text     step body (\n for a line break)
 * </pre>
 * A summary or step body with {@code %s} in it gets those from {@link Builder#with}.
 */
public record Tutorial(Identifier id, List<String> mods, Supplier<ItemStack> icon, int order, List<Object> args, List<Step> steps) {

	public enum Kind {
		/** Explanation only. */
		TEXT,
		/** Wipes the player's sandbox plot, takes them there, then builds. Always available. */
		SCENE,
		/** Acts on the scene already built (fast-forward, add more turtles, ...). Only while this tutorial's scene is up. */
		ACTION
	}

	/**
	 * @param run    server code, null for {@link Kind#TEXT}
	 * @param survival the player is in survival for this scene, so blocks take time to mine and drop things
	 * @param args   what fills the {@code %s} in its body
	 * @param checks selftest-only expectations, run after {@code run} by {@code /tryitout selftest}
	 */
	public record Step(String id, Kind kind, Consumer<Scene> run, boolean survival, List<Object> args, List<Check> checks) {}

	public record Check(String what, Predicate<Scene> test) {}

	public String key() { return "tutorial." + id.getNamespace() + "." + id.getPath(); }

	public Text title() { return Text.translatable(key()); }

	public Text summary() { return Text.translatable(key() + ".summary", args.toArray()); }

	public Text stepTitle(int i) { return Text.translatable(key() + "." + steps.get(i).id()); }

	public Text stepText(int i) { return Text.translatable(key() + "." + steps.get(i).id() + ".text", steps.get(i).args().toArray()); }

	/** Shown only while every mod it covers is installed and not soft-disabled. */
	public boolean available() { return mods.stream().allMatch(PackCore::isEnabled); }

	public static Builder builder(Identifier id) { return new Builder(id); }

	public static final class Builder {
		private final Identifier id;
		private final List<String> mods = new ArrayList<>();
		private final List<Object> args = new ArrayList<>();
		private final List<Step> steps = new ArrayList<>();
		private Supplier<ItemStack> icon = () -> ItemStack.EMPTY;
		private int order = 100;

		private Builder(Identifier id) { this.id = id; }

		/** The mods this tutorial is about (several for a synergy). Defaults to the id's namespace. Groups it in the menu. */
		public Builder mods(String... ids) { mods.addAll(List.of(ids)); return this; }

		public Builder icon(Supplier<ItemConvertible> item) { this.icon = () -> new ItemStack(item.get()); return this; }

		public Builder iconStack(Supplier<ItemStack> stack) { this.icon = stack; return this; }

		/** Lower comes first within its group. */
		public Builder order(int order) { this.order = order; return this; }

		public Builder text(String stepId) { return add(stepId, Kind.TEXT, null); }

		public Builder scene(String stepId, Consumer<Scene> build) { return add(stepId, Kind.SCENE, build); }

		public Builder action(String stepId, Consumer<Scene> act) { return add(stepId, Kind.ACTION, act); }

		/** The scene added last is played in survival, until the next scene: for mining, harvesting and anything else creative skips. */
		public Builder survival() {
			if (steps.isEmpty() || steps.getLast().kind() != Kind.SCENE) throw new IllegalStateException("survival() needs a scene right before it");
			Step s = steps.removeLast();
			steps.add(new Step(s.id(), s.kind(), s.run(), true, s.args(), s.checks()));
			return this;
		}

		/**
		 * What fills the {@code %s} in the body of the step added last, or in the summary if there is no step yet. An amount of
		 * power goes in as {@link org.devines.packcore.Power#asText}, so it reads in the player's unit.
		 */
		public Builder with(Object... values) {
			(steps.isEmpty() ? args : steps.getLast().args()).addAll(List.of(values));
			return this;
		}

		/** A selftest expectation for the step added last. */
		public Builder expect(String what, Predicate<Scene> test) {
			if (steps.isEmpty()) throw new IllegalStateException("expect() needs a step before it");
			steps.getLast().checks().add(new Check(what, test));
			return this;
		}

		private Builder add(String stepId, Kind kind, Consumer<Scene> run) {
			if (steps.stream().anyMatch(s -> s.id().equals(stepId))) throw new IllegalArgumentException("Duplicate step " + stepId + " in " + id);
			steps.add(new Step(stepId, kind, run, false, new ArrayList<>(), new ArrayList<>()));
			return this;
		}

		public Tutorial build() {
			if (steps.isEmpty()) throw new IllegalStateException(id + " has no steps");
			if (steps.stream().anyMatch(s -> s.kind() == Kind.ACTION) && steps.stream().noneMatch(s -> s.kind() == Kind.SCENE))
				throw new IllegalStateException(id + " has actions but no scene to act on");
			return new Tutorial(id, mods.isEmpty() ? List.of(id.getNamespace()) : List.copyOf(mods), icon, order, List.copyOf(args), List.copyOf(steps));
		}

		/** Build and add to {@link TryItOut#register}. */
		public Tutorial register() { return TryItOut.register(build()); }
	}
}
