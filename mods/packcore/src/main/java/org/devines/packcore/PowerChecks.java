package org.devines.packcore;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.nbt.NbtOps;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.text.Text;
import net.minecraft.text.TextCodecs;
import org.devines.packcore.Power.Unit;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.function.BiConsumer;
import java.util.regex.Pattern;

/** For self-tests: how power is shown, which every mod with powered machines shares. */
public final class PowerChecks {
	/** An amount with its unit written out in a language file, where it can't follow the player's choice. */
	private static final Pattern WRITTEN_OUT = Pattern.compile("(\\d|%s|%\\d\\$s)\\s*(SPU|RF)\\b");

	/** The units, the text a server sends, and the saved choice. */
	public static void run(RegistryWrapper.WrapperLookup registries, BiConsumer<Boolean, String> check) {
		shows(check, 0, "0", "0");
		shows(check, 10, "1", "10");
		shows(check, 7, "0.7", "7");
		shows(check, 1_234, "123.4", "1,234");
		shows(check, 100_000, "10,000", "100,000");
		shows(check, -5, "-0.5", "-5");
		shows(check, -12_340, "-1,234", "-12,340");
		shows(check, Integer.MAX_VALUE, "214,748,364.7", "2,147,483,647");
		shows(check, Long.MAX_VALUE, "922,337,203,685,477,580.7", "9,223,372,036,854,775,807");
		shows(check, Long.MIN_VALUE, "-922,337,203,685,477,580.8", "-9,223,372,036,854,775,808");
		check.accept(Power.spu(3) == 30, "3 SPU are 30 RF");

		Unit was = Power.shown();
		try {
			// as a client gets it: sent once, read in whichever unit it shows
			var ops = registries.getOps(NbtOps.INSTANCE);
			Text sent = Text.literal("").append(Text.translatable("%s / %s", Power.asNumber(1_234), Power.asText(50_000)));
			Text got = TextCodecs.CODEC.parse(ops, TextCodecs.CODEC.encodeStart(ops, sent).getOrThrow()).getOrThrow();
			for (int again = 0; again < 2; again++) {
				Power.show(Unit.SPU);
				check.accept(got.getString().equals("123.4 / 5,000 SPU"), "a server's text reads in SPU, got " + got.getString());
				Power.show(Unit.RF);
				check.accept(got.getString().equals("1,234 / 50,000 RF"), "the same text reads in RF, got " + got.getString());
			}
		} finally {
			Power.show(was);
		}

		try {
			Path dir = Files.createTempDirectory("packcore"), file = dir.resolve("config/client.json");
			check.accept(PowerSetting.load(file) == Unit.SPU, "SPU until a player chooses");
			for (Unit unit : new Unit[]{Unit.RF, Unit.SPU}) {
				PowerSetting.save(file, unit);
				check.accept(PowerSetting.load(file) == unit, unit + " is remembered");
			}
			Files.deleteIfExists(file);
			Files.deleteIfExists(file.getParent());
			Files.deleteIfExists(dir);
		} catch (java.io.IOException e) {
			check.accept(false, "couldn't use a temporary file: " + e);
		}
	}

	private static void shows(BiConsumer<Boolean, String> check, long rf, String spu, String asRf) {
		check.accept(Power.number(rf, Unit.SPU).equals(spu) && Power.text(rf, Unit.SPU).equals(spu + " SPU"), rf + " RF read " + spu + " SPU, got " + Power.text(rf, Unit.SPU));
		check.accept(Power.number(rf, Unit.RF).equals(asRf) && Power.text(rf, Unit.RF).equals(asRf + " RF"), rf + " RF read " + asRf + " RF, got " + Power.text(rf, Unit.RF));
	}

	/** No text a player reads has an amount in a fixed unit. Commands may. */
	public static void language(String modId, BiConsumer<Boolean, String> check) {
		try {
			Path file = FabricLoader.getInstance().getModContainer(modId).orElseThrow().findPath("assets/" + modId + "/lang/en_us.json").orElseThrow();
			JsonObject lang = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
			for (String key : lang.keySet()) if (!key.startsWith("command."))
				check.accept(!WRITTEN_OUT.matcher(lang.get(key).getAsString()).find(), key + " leaves the unit of power to the player");
		} catch (java.io.IOException | RuntimeException e) {
			check.accept(false, "couldn't read the language file of " + modId + ": " + e);
		}
	}

	private PowerChecks() {}
}
