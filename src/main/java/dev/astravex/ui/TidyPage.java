package dev.astravex.ui;

import dev.astravex.Astravex;
import dev.astravex.feature.TidyUp;
import dev.astravex.game.Text;
import dev.astravex.ui.Ui.Type;
import net.minecraft.client.gui.GuiGraphicsExtractor;

import java.util.List;

/** Which stacks could lie together. */
final class TidyPage extends Page {
	private final Astravex mod;
	private final List<TidyUp.Pile> piles;

	TidyPage(Area area, Astravex mod) {
		super(area);
		this.mod = mod;
		piles = TidyUp.find(mod.profile().places, entry -> entry.look() == null ? 64 : entry.look().stack().getMaxStackSize());
	}

	@Override
	String title() {
		return "Tidy up";
	}

	@Override
	String subtitle() {
		int slots = piles.stream().mapToInt(TidyUp.Pile::frees).sum();
		return slots == 0 ? "Items that lie in more stacks than they need" : "Put these together and you free " + slots + (slots == 1 ? " slot" : " slots") + ". Click one to find its smallest stack";
	}

	@Override
	int rowHeight() {
		return 26;
	}

	@Override
	int rowCount() {
		return piles.size();
	}

	@Override
	String emptyText() {
		return "Everything is tidy\nOnly storages you have opened are known: ender chest, backpacks, vault and island chests";
	}

	@Override
	void drawRow(GuiGraphicsExtractor graphics, int index, Area row, boolean hovered, int mouseX, int mouseY) {
		TidyUp.Pile pile = piles.get(index);
		Ui.surface(graphics, row.x(), row.y(), row.width(), row.height(), hovered);
		item(graphics, pile.stacks().getFirst().entry().look(), pile.stacks().getFirst().entry().color(), row.x() + 4, row.y() + 3);
		String frees = "+" + pile.frees() + (pile.frees() == 1 ? " slot" : " slots");
		Ui.right(graphics, Type.BOLD, frees, row.right() - 9, row.y() + 9, Ui.GOOD);
		words(graphics, row, row.x() + 31, row.right() - 17 - Ui.width(Type.BOLD, frees), Text.count(pile.count()) + "x " + pile.name(), pile.stacks().size() + " stacks in " + pile.places());
	}

	@Override
	boolean clickRow(int index, Area row, double x, double y) {
		Finder.go(mod, piles.get(index).stacks().getFirst());
		return true;
	}
}
