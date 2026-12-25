package dev.astravex.ui;

import dev.astravex.Astravex;
import dev.astravex.Watcher;
import dev.astravex.feature.Bestiary;
import dev.astravex.feature.GearLab;
import dev.astravex.feature.GhostRuns;
import dev.astravex.feature.Collections;
import dev.astravex.feature.MoneyCoach;
import dev.astravex.extra.Extras;
import dev.astravex.feature.ShoppingList;
import dev.astravex.feature.Skills;
import dev.astravex.Style;
import dev.astravex.feature.PetXp;
import dev.astravex.feature.SlayerLog;
import dev.astravex.game.Text;
import dev.astravex.ui.Ui.Icon;
import dev.astravex.ui.Ui.Type;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Information on the normal game screen: a movable stack of small cards, and notices at the top. */
public final class Hud {
	private static final int WIDTH = 132;
	private static final long NOTICE_MS = 7000;

	private record Notice(String title, List<String> lines, boolean good, long time) {
	}

	/** @param more a second line, or null */
	private record Card(Icon icon, String title, String value, int valueColor, String text, String more, List<Entry> list) {
		Card(Icon icon, String title, String value, int valueColor, String text) {
			this(icon, title, value, valueColor, text, null, List.of());
		}

		Card(Icon icon, String title, String value, int valueColor, String text, String more) {
			this(icon, title, value, valueColor, text, more, List.of());
		}

		int height() {
			return !list.isEmpty() ? 21 + list.size() * 10 : more == null ? 28 : 38;
		}
	}

	private record Entry(String name, String value) {
	}

	private static String callout;
	private static long calloutTime;
	private static double copiedX;
	private static double copiedY;
	private static long copiedTime;

	/** Shows a few words large in the middle of the screen. @param test whether the player only tries it, which works anywhere */
	public static void callout(String text, boolean test) {
		if (!test && !Layout.shown(Layout.Part.CALLOUT)) return;
		callout = text;
		calloutTime = System.currentTimeMillis();
		if (Extras.style().callouts.sound) Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_PLING.value(), 1.4f, 0.6f));
	}

	private static void drawCallout(GuiGraphicsExtractor graphics) {
		Style.Callouts style = Extras.style().callouts;
		double age = (System.currentTimeMillis() - calloutTime) / 1000.0;
		if (callout == null || !style.on || age > style.seconds) return;
		drawCallout(graphics, callout, Ui.easeOut(age / 0.18) * Math.clamp((style.seconds - age) / 0.3, 0, 1));
	}

	private static void drawCallout(GuiGraphicsExtractor graphics, String words, double shown) {
		Style.Callouts style = Extras.style().callouts;
		Type type = List.of(Type.TITLE, Type.BIG, Type.HUGE).get(Math.clamp(style.size, 0, 2));
		Component text = Ui.rich(type, Component.literal(words), 0xFF000000 | style.color);
		int width = Ui.width(text);
		int x = (graphics.guiWidth() - width) / 2;
		// Long texts on small screens get smaller, everything else is drawn in its exact size.
		float scale = Math.min(1, (graphics.guiWidth() - 20f) / width);
		int alpha = (int) (shown * 255);
		if (alpha < 8) return;
		int tall = style.size == 0 ? 9 : style.size == 1 ? 16 : 23;
		int left = scale < 1 ? 10 : x;
		int base = Math.round(graphics.guiHeight() * style.height);
		Layout.begin(graphics, Layout.Part.CALLOUT, new Area(left - 6, base + (int) ((2 - tall) * scale), (int) (width * scale) + 12, (int) ((tall + 8) * scale)));
		graphics.pose().translate(left, base - Math.round((1 - shown) * 6));
		if (scale < 1) graphics.pose().scale(scale, scale);
		Ui.shadow(graphics, -6, 2 - tall, width + 12, tall + 8, (int) (shown * 0x90) << 24);
		graphics.text(Minecraft.getInstance().font, text, 0, 0, alpha << 24 | 0xFFFFFF, true);
		Layout.end(graphics);
	}

	/** A message in the chat was copied. */
	public static void copied(double x, double y) {
		copiedX = x;
		copiedY = y;
		copiedTime = System.currentTimeMillis();
	}

	/** Above the chat's text. */
	public static void drawCopied(GuiGraphicsExtractor graphics) {
		double age = (System.currentTimeMillis() - copiedTime) / 1000.0;
		if (age > 1) return;
		int alpha = (int) (Math.clamp((1 - age) / 0.3, 0, 1) * 255);
		int width = Ui.width(Type.BODY, "Copied") + 14;
		int x = (int) copiedX + 8;
		int y = (int) (copiedY - 14 - Ui.easeOut(age / 0.3) * 4);
		if (alpha < 8) return;
		graphics.nextStratum();
		Ui.round(graphics, x, y, width, 15, 7, Ui.alpha(0x111117, alpha * 9 / 10));
		Ui.border(graphics, x, y, width, 15, 7, Ui.alpha(Ui.ACCENT, alpha * 2 / 3));
		Ui.text(graphics, Type.BODY, "Copied", x + 7, y + 4, Ui.alpha(Ui.TEXT, alpha));
	}

	private static final List<Notice> NOTICES = new ArrayList<>();

	private Hud() {
	}

	public static void notice(String title, List<String> lines, boolean good, boolean sound) {
		if (!Layout.shown(Layout.Part.NOTICES)) return;
		NOTICES.removeIf(notice -> notice.title.equals(title));
		NOTICES.add(new Notice(title, lines.size() > 7 ? lines.subList(0, 7) : List.copyOf(lines), good, System.currentTimeMillis()));
		if (NOTICES.size() > 3) NOTICES.removeFirst();
		if (sound) Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(good ? SoundEvents.PLAYER_LEVELUP : SoundEvents.NOTE_BLOCK_BASS.value(), good ? 1.4f : 0.8f, 0.6f));
	}

	public static void draw(GuiGraphicsExtractor graphics, Astravex mod, Watcher watcher) {
		if (Minecraft.getInstance().gui.screen() instanceof EditScreen) return;
		LocalPlayer self = Minecraft.getInstance().player;
		if (self != null) ComboMeter.edge(graphics, watcher.health(self, System.currentTimeMillis()));
		Crosshair.draw(graphics, watcher.cooldown());
		Gauges.draw(graphics, mod.settings().style, watcher);
		ComboMeter.draw(graphics, watcher.combo());
		// They would shine through the page that lies above them.
		if (!SideBoard.listShown() && !(Minecraft.getInstance().gui.screen() instanceof MainScreen screen && screen.live())) {
			if (Layout.shown(Layout.Part.CARDS)) drawCards(graphics, mod, cards(mod, watcher));
			drawNotices(graphics, Island.bottom());
			drawCallout(graphics);
			graphics.nextStratum();
		}
		Island.draw(graphics);
	}

	private static List<Card> cards(Astravex mod, Watcher watcher) {
		List<Card> cards = new ArrayList<>();
		long now = System.currentTimeMillis();
		LocalPlayer player = Minecraft.getInstance().player;
		SidePanel.Content here = Minecraft.getInstance().gui.screen() == null ? Helpers.here(mod) : null;
		if (here != null) {
			List<Entry> list = here.rows().stream().map(row -> new Entry(row.name(), row.gain().isEmpty() ? row.value() : row.gain() + "  " + row.value())).toList();
			cards.add(new Card(here.icon(), here.title(), here.value(), Ui.ACCENT_TEXT, list.isEmpty() ? here.hint() : "", null, list));
		}
		GhostRuns.Course running = mod.ghosts.running();
		if (running != null) {
			double gap = mod.ghosts.gap(player.getX(), player.getY(), player.getZ(), now);
			cards.add(new Card(Icon.GHOST, running.name, Text.clock(mod.ghosts.elapsed(now)), Ui.TEXT, Double.isNaN(gap) ? "First run, no ghost yet"
					: String.format(Locale.ROOT, "%.1fs %s your best", Math.abs(gap) / 1000, gap > 0 ? "behind" : "ahead of")));
		} else if (mod.ghosts.armed() != null) {
			cards.add(new Card(Icon.GHOST, mod.ghosts.armed().name, "Ready", Ui.ACCENT_TEXT, "Leave the circle to start"));
		}
		if (watcher.recording() != null) {
			GearLab.Stats stats = GearLab.stats(watcher.recording().hits);
			cards.add(new Card(Icon.LAB, watcher.recording() == mod.shared.labA ? "Recording A" : "Recording B", Text.coins(stats.perSecond()) + "/s", Ui.TEXT,
					stats.hits() + " hits  ·  " + Math.round(stats.seconds()) + "s of fighting"));
		}
		SlayerLog slayer = watcher.slayer();
		if (mod.settings().style.slayer.on && slayer.active()) {
			long fight = slayer.fight(now);
			String kills = slayer.kills() == 0 ? "No boss killed yet" : slayer.kills() + (slayer.kills() == 1 ? " boss" : " bosses") + ", " + Text.clock(slayer.average()) + " on average";
			String next = slayer.bossesLeft() < 0 ? "" : slayer.maxed() ? "Highest level" : slayer.bossesLeft() + " to LVL " + slayer.nextLevel() + " (" + Text.coins(slayer.xpLeft()) + " XP)";
			String cost = slayer.cost() < 0 ? "" : Text.coins(slayer.cost()) + " each";
			String more = next.isEmpty() || cost.isEmpty() ? next + cost : next + "  ·  " + cost;
			cards.add(new Card(Icon.SLAYER, slayer.title(), fight >= 0 ? Text.clock(fight) : slayer.last() >= 0 ? Text.clock(slayer.last()) : "...", fight >= 0 ? Ui.ACCENT_TEXT : Ui.TEXT, kills, more.isEmpty() ? null : more));
		}
		PetXp pet = watcher.petXp();
		if (mod.settings().style.petCard.on && pet.active()) {
			double speed = pet.perHour(now);
			String left = Text.coins(pet.left()) + " XP left" + (speed > 0 ? ", " + Text.duration((long) (pet.left() / speed * 3600)) : "");
			PetXp.Offer candy = pet.candy(id -> mod.market.of(id) == null ? 0 : mod.market.of(id).buy());
			cards.add(new Card(Icon.PET, pet.name() + " " + pet.level(), Math.round(pet.part() * 1000) / 10.0 + "%", Ui.ACCENT_TEXT, left,
					candy == null ? null : "Or " + candy.count() + "x " + mod.catalog.name(candy.id()).replace(" Carrot Candy", " Candy") + ": " + Text.coins(candy.price())));
		}
		Bestiary.Family family = mod.settings().style.bestiary.on && mod.settings().style.bestiary.card ? watcher.bestiaryCard(now) : null;
		if (family != null) {
			cards.add(new Card(Icon.BESTIARY, family.name, family.left() == 0 ? "Done" : Text.count(family.left()), family.left() == 0 ? Ui.GOOD : Ui.TEXT,
					family.left() == 0 ? "Tier " + family.tier + " reached" : "kills left to tier " + family.tier));
		}
		Style.Goals goals = mod.settings().style.goals;
		Skills.Goal skill = goals.skills && goals.skillCard ? watcher.skillCard(now) : null;
		if (skill != null && skill.level() < mod.skills().most(skill.name())) {
			cards.add(new Card(Icon.SKILL, skill.name() + " to " + skill.goal(), skill.seconds() < 0 ? "..." : Text.duration(skill.seconds()), Ui.ACCENT_TEXT,
					Text.coins(skill.left()) + " XP left" + (skill.perHour() > 0 ? "  ·  " + Text.coins(skill.perHour()) + "/h" : "")));
		}
		Collections.Goal collection = goals.collections && goals.collectionCard ? watcher.collectionCard(now) : null;
		if (collection != null) {
			boolean done = collection.tier() == 0;
			cards.add(new Card(Icon.GOALS, done ? collection.name() : collection.name() + " " + collection.tier(), done ? "Maxed" : collection.seconds() < 0 ? "..." : Text.duration(collection.seconds()), done ? Ui.GOOD : Ui.ACCENT_TEXT,
					(done ? Text.count(collection.have()) + " collected" : Text.count(collection.left()) + " left") + (collection.perHour() > 0 ? "  ·  " + Text.coins(collection.perHour()) + "/h" : "")));
		}
		Style.Shopping shopping = mod.settings().style.shopping;
		if (shopping.on && shopping.card && mod.shopping().left() > 0 && !Helpers.shopping(mod)) {
			List<Entry> list = new ArrayList<>();
			List<ShoppingList.Need> needs = mod.shopping().sorted().stream().filter(need -> !need.done()).toList();
			int most = Math.max(1, Math.round(shopping.lines));
			for (ShoppingList.Need need : needs.subList(0, Math.min(most, needs.size()))) list.add(new Entry(mod.catalog.name(need.id), Text.coins(need.got) + "/" + Text.coins(need.need)));
			cards.add(new Card(Icon.CART, "Shopping list", needs.size() + " left", Ui.ACCENT_TEXT, "", null, list));
		}
		MoneyCoach.Session session = mod.coach().current();
		if (mod.settings().moneyHud && session != null) {
			boolean enough = session.seconds >= 60;
			double perHour = (session.income - session.cost) / Math.max(1, session.seconds) * 3600;
			cards.add(new Card(Icon.MONEY, session.activity, enough ? Text.coins(perHour) + "/h" : "...", perHour >= 0 ? Ui.GOLD : Ui.BAD,
					Text.coins(session.income - session.cost) + " in " + Text.duration((long) session.seconds) + (mod.coach().paused() ? "  ·  paused" : "")));
		}
		return cards;
	}

	private static Area place(Astravex mod, int screenWidth, int screenHeight, List<Card> cards) {
		int height = Math.max(28, cards.stream().mapToInt(card -> card.height() + 4).sum() - 4);
		return new Area((int) Math.round(mod.settings().hudX * (screenWidth - WIDTH)), (int) Math.round(mod.settings().hudY * (screenHeight - height)), WIDTH, height);
	}

	private static void drawCards(GuiGraphicsExtractor graphics, Astravex mod, List<Card> cards) {
		if (cards.isEmpty()) return;
		Area place = place(mod, graphics.guiWidth(), graphics.guiHeight(), cards);
		Layout.begin(graphics, Layout.Part.CARDS, place);
		int y = place.y();
		for (Card card : cards) {
			int x = place.x();
			Ui.shadow(graphics, x, y, WIDTH, card.height(), 0x70000000);
			Ui.round(graphics, x, y, WIDTH, card.height(), 6, Ui.PANEL);
			Ui.border(graphics, x, y, WIDTH, card.height(), 6, 0x2CFFFFFF);
			Ui.icon(graphics, card.icon, x + 8, y + 5, 8, card.icon.color);
			Ui.right(graphics, Type.BOLD, card.value, x + WIDTH - 8, y + 6, card.valueColor);
			Ui.text(graphics, Type.BODY, Ui.trim(Type.BODY, card.title, WIDTH - 34 - Ui.width(Type.BOLD, card.value)), x + 21, y + 6, Ui.TEXT);
			for (int i = 0; i < card.list.size(); i++) {
				Entry entry = card.list.get(i);
				Ui.right(graphics, Type.SMALL, entry.value, x + WIDTH - 8, y + 18 + i * 10, Ui.TEXT);
				Ui.text(graphics, Type.SMALL, Ui.trim(Type.SMALL, entry.name, WIDTH - 22 - Ui.width(Type.SMALL, entry.value)), x + 8, y + 18 + i * 10, Ui.MUTED);
			}
			Ui.text(graphics, Type.SMALL, Ui.trim(Type.SMALL, card.text, WIDTH - 16), x + 8, y + 17, Ui.MUTED);
			if (card.more != null) Ui.text(graphics, Type.SMALL, Ui.trim(Type.SMALL, card.more, WIDTH - 16), x + 8, y + 27, Ui.MUTED);
			y += card.height() + 4;
		}
		Layout.end(graphics);
	}

	private static int width(Notice notice, int screenWidth) {
		int width = Ui.width(Type.BOLD, notice.title) + 32;
		for (String line : notice.lines) width = Math.max(width, Ui.width(Type.BODY, line) + 20);
		return Math.min(Math.max(150, width), screenWidth - 20);
	}

	private static void drawNotices(GuiGraphicsExtractor graphics, int y) {
		long now = System.currentTimeMillis();
		NOTICES.removeIf(notice -> now - notice.time > NOTICE_MS + notice.lines.size() * 700L);
		paint(graphics, NOTICES, y, now);
	}

	private static void paint(GuiGraphicsExtractor graphics, List<Notice> notices, int y, long now) {
		if (notices.isEmpty()) return;
		int widest = notices.stream().mapToInt(notice -> width(notice, graphics.guiWidth())).max().orElse(0);
		int tall = notices.stream().mapToInt(notice -> 29 + notice.lines.size() * 11).sum() - 6;
		Layout.begin(graphics, Layout.Part.NOTICES, new Area((graphics.guiWidth() - widest) / 2, y, widest, tall));
		for (Notice notice : notices) {
			double in = Ui.easeOut((now - notice.time) / 260.0);
			double out = Math.clamp((notice.time + NOTICE_MS + notice.lines.size() * 700L - now) / 300.0, 0, 1);
			int color = notice.good ? Ui.ACCENT : Ui.BAD;
			int width = width(notice, graphics.guiWidth());
			int height = 23 + notice.lines.size() * 11;
			int x = (graphics.guiWidth() - width) / 2;
			int top = y - (int) ((1 - in * out) * (height + 20));
			Ui.shadow(graphics, x, top, width, height, 0x90000000);
			Ui.round(graphics, x, top, width, height, 7, 0xE80C0C12);
			Ui.border(graphics, x, top, width, height, 7, Ui.alpha(color, 0x90));
			Ui.icon(graphics, notice.good ? Icon.CHECK : Icon.ALERT, x + 10, top + 7, 9, color);
			Ui.text(graphics, Type.BOLD, notice.title, x + 23, top + 8, Ui.TEXT);
			for (int i = 0; i < notice.lines.size(); i++) Ui.text(graphics, Type.BODY, Ui.trim(Type.BODY, notice.lines.get(i), width - 20), x + 10, top + 20 + i * 11, Ui.MUTED);
			y += (int) ((height + 6) * in * out);
		}
		Layout.end(graphics);
	}

	private static final List<Card> EXAMPLES = List.of(new Card(Icon.GHOST, "Hub race", "0:42.3", Ui.TEXT, "1.2s ahead of your best"),
			new Card(Icon.MONEY, "Mining: Dwarven Mines", "12.4M/h", Ui.GOLD, "6.2M in 30m 0s"));

	/** Everything at once with made-up contents, for the editor. */
	static void examples(GuiGraphicsExtractor graphics, Astravex mod) {
		long now = System.currentTimeMillis();
		drawCards(graphics, mod, EXAMPLES);
		SideBoard.example(graphics);
		Gauges.examples(graphics, mod.settings().style);
		ComboMeter.example(graphics);
		drawCallout(graphics, "§eAll blood mobs are out", 1);
		Island.example(graphics);
		paint(graphics, List.of(new Notice("Ready check", List.of("Notices appear here"), true, now - 1000)), Island.bottom(), now);
	}
}
