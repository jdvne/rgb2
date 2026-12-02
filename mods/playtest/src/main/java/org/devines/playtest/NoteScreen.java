package org.devines.playtest;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;

/** Type a note for the current item (shown to the agent in `./dev results`). Enter saves, Esc cancels. */
public class NoteScreen extends Screen {
	private final Checklist list;
	private final Checklist.Item item;
	private TextFieldWidget field;
	private String draft; // survives window resizes, which rebuild the widgets

	public NoteScreen(Checklist list, Checklist.Item item) {
		super(Text.literal("Playtest note"));
		this.list = list; this.item = item;
	}

	@Override
	protected void init() {
		field = new TextFieldWidget(textRenderer, width / 2 - 150, height / 2 - 10, 300, 20, Text.literal("note"));
		field.setMaxLength(500);
		if (draft == null) {
			Results.Entry e = Playtest.RESULTS.get(list.id(), item.id());
			draft = e != null ? e.note() : "";
		}
		field.setText(draft);
		field.setChangedListener(t -> draft = t);
		addDrawableChild(field);
		setInitialFocus(field);
		addDrawableChild(ButtonWidget.builder(Text.literal("Save"), b -> save()).dimensions(width / 2 - 100, height / 2 + 20, 98, 20).build());
		addDrawableChild(ButtonWidget.builder(Text.literal("Cancel"), b -> close()).dimensions(width / 2 + 2, height / 2 + 20, 98, 20).build());
	}

	private void save() { Playtest.RESULTS.setNote(list, item, field.getText()); close(); }

	@Override
	public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
		if (keyCode == 257 || keyCode == 335) { save(); return true; } // Enter / keypad enter
		// The stock text field turns Backspace/Delete into "delete the whole word" when it thinks Ctrl/Cmd is held (a stuck or
		// remapped modifier does this). Notes are short; always delete a single character (or the selection).
		if (field != null && field.isFocused() && keyCode == 259) { field.eraseCharacters(-1); return true; }
		if (field != null && field.isFocused() && keyCode == 261) { field.eraseCharacters(1); return true; }
		return super.keyPressed(keyCode, scanCode, modifiers);
	}

	@Override
	public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
		super.render(ctx, mouseX, mouseY, delta);
		ctx.drawCenteredTextWithShadow(textRenderer, Text.literal("Note for: " + item.text()), width / 2, height / 2 - 30, 0xFFFFFFFF);
	}
}
