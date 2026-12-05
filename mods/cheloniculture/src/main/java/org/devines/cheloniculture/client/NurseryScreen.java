package org.devines.cheloniculture.client;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.DyeItem;
import net.minecraft.util.Identifier;
import org.devines.cheloniculture.climate.Climate;
import net.minecraft.text.Text;
import org.devines.cheloniculture.automation.MachineScreenHandler;
import org.devines.cheloniculture.automation.NurseryBlockEntity;
import org.devines.cheloniculture.automation.StoredTurtle;

import java.util.List;

/** The nursery: eight places with each hatchling's growth, and what they dropped while growing up. */
public class NurseryScreen extends MachineScreen {
	private static final int CW = 52, CH = 40;

	/** The climate mark under the mouse; shown through {@link #hover}. */
	private List<Text> badgeTip;

	public NurseryScreen(MachineScreenHandler handler, PlayerInventory inventory, Text title) { super(handler, inventory, title); }

	@Override
	void drawMachine(DrawContext ctx, int mouseX, int mouseY) {
		if (!(client.world.getBlockEntity(handler.pos) instanceof NurseryBlockEntity nursery)) return;
		List<StoredTurtle> turtles = nursery.occupants();
		Text count = Text.translatable("gui.cheloniculture.tank.count", turtles.size(), NurseryBlockEntity.CAPACITY);
		ctx.drawText(textRenderer, count, x + backgroundWidth - 8 - textRenderer.getWidth(count), y + 5, MUTED, false);

		// which dimension the floors recreate, on the title line right after the title
		org.devines.cheloniculture.automation.NurseryRealm realm = nursery.master().realm();
		int rx = x + 8 + textRenderer.getWidth(title) + 8;
		ctx.getMatrices().push();
		ctx.getMatrices().translate(rx, y + 5, 0);
		ctx.getMatrices().scale(0.5f, 0.5f, 1f);
		ctx.drawItem(new net.minecraft.item.ItemStack(realm.icon), 0, 0);
		ctx.getMatrices().pop();
		Text realmName = Text.translatable(realm.langKey());
		ctx.drawText(textRenderer, realmName, rx + 10, y + 5, MUTED, false);
		if (mouseX >= rx - 2 && mouseX < rx + 12 + textRenderer.getWidth(realmName) && mouseY >= y + 3 && mouseY < y + 14)
			hover = List.of(Text.translatable("gui.cheloniculture.nursery.realm", realmName), Text.translatable("gui.cheloniculture.nursery.realm.tip").formatted(net.minecraft.util.Formatting.GRAY));

		var sample = handler.slots.get(NurseryBlockEntity.SLOT_BIOME).getStack();
		var here = ClimateBadge.machine(handler.pos, sample, handler.layout == MachineScreenHandler.CLIMATE_NURSERY);
		badgeTip = null;
		int left = x + (backgroundWidth - 4 * CW) / 2;
		for (int i = 0; i < NurseryBlockEntity.CAPACITY; i++) {
			int cx = left + (i % 4) * CW, cy = y + 23 + (i / 4) * (CH + 6);
			StoredTurtle t = i < turtles.size() ? turtles.get(i) : null;
			card(ctx, cx + 1, cy, CW - 2, CH - 7, t, mouseX, mouseY);
			int grown = handler.data.get(i);
			bar(ctx, cx + 1, cy + CH - 6, CW - 2, 6, t == null ? 0 : grown, grown >= 1000 ? WARN : GOOD);
			double away = t == null ? 1 : realm.growth(t.genome().turtleType());
			if (t != null && ClimateBadge.draw(ctx, textRenderer, here.factor(t.genome().turtleType()) * away, cx + CW - 10, cy + 2, mouseX, mouseY)) {
				badgeTip = new java.util.ArrayList<>(ClimateBadge.tooltip(t.genome().turtleType(), here));
				if (away < 1) badgeTip.add(Text.translatable(away == 0 ? "gui.cheloniculture.nursery.realm.frozen" : "gui.cheloniculture.nursery.realm.stunted",
					Text.translatable(org.devines.cheloniculture.automation.NurseryRealm.home(t.genome().turtleType()).langKey())).formatted(net.minecraft.util.Formatting.RED));
			}
			if (t == null) centered(ctx, Text.translatable("gui.cheloniculture.nursery.empty"), cx + CW / 2, cy + 13, MUTED, CW - 8);
			else if (grown >= 1000) centered(ctx, Text.translatable("gui.cheloniculture.nursery.grown"), cx + CW / 2, cy + 23, WARN, CW - 6);
			else if (away == 0) centered(ctx, Text.translatable("gui.cheloniculture.nursery.frozen"), cx + CW / 2, cy + 23, ClimateBadge.FROZEN, CW - 6);
		}
		if (badgeTip != null) hover = badgeTip; // the mark's explanation beats the card's
		silhouette(ctx, NurseryBlockEntity.SLOT_FOOD, "seagrass");
		bar(ctx, x + 11, y + 142, 18, 6, handler.data.get(8), GOOD); // drains as the current seagrass is eaten
		centered(ctx, Text.translatable("gui.cheloniculture.nursery.collected"), x + backgroundWidth / 2, y + 112, MUTED, backgroundWidth - 16);
		if (handler.layout == MachineScreenHandler.CLIMATE_NURSERY) drawClimate(ctx);
	}

	/** The climate row: what is in the sample slot and the lamp slot. */
	private void drawClimate(DrawContext ctx) {
		silhouette(ctx, NurseryBlockEntity.SLOT_BIOME, "nursery_biome");
		silhouette(ctx, NurseryBlockEntity.SLOT_LAMP, "nursery_dye");
		var sampleSlot = handler.slots.get(NurseryBlockEntity.SLOT_BIOME);
		var lampSlot = handler.slots.get(NurseryBlockEntity.SLOT_LAMP);
		Identifier biome = Climate.biomeOf(sampleSlot.getStack());
		Text biomeText = biome != null ? Climate.biomeName(biome) : Text.translatable("gui.cheloniculture.climate.no_sample");
		ctx.drawText(textRenderer, textRenderer.trimToWidth(biomeText.getString(), 88), x + sampleSlot.x + 22, y + sampleSlot.y + 4, biome != null ? TEXT : MUTED, false);
		Text lamp = lampSlot.getStack().getItem() instanceof DyeItem d ? Text.translatable("color.minecraft." + d.getColor().getName())
			: Text.translatable("gui.cheloniculture.climate.warm_white");
		int color = 0xFF000000 | Climate.color(Climate.lightOf(lampSlot.getStack()));
		ctx.drawText(textRenderer, textRenderer.trimToWidth(lamp.getString(), 82), x + lampSlot.x + 22, y + lampSlot.y + 4, color, false);
	}
}
