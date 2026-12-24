package dev.astravex.feature;

import dev.astravex.game.Text;
import net.minecraft.nbt.CompoundTag;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Since when the player has an item, what it cost and what was killed with it. Only for items that SkyBlock tells apart. */
public final class ItemStories {
	private static final int MOST = 3000;
	private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH);

	public static final class Story {
		/** When it was got, or 0 if the player had it before. */
		public long got;
		/** Where it came from, or null. */
		public String from;
		public double paid;
		public long kills;
		public long seen;
	}

	private final Map<String, Story> stories;

	public ItemStories(Map<String, Story> stories) {
		this.stories = stories;
	}

	/** @param where how it came into the inventory, null if it was there already @return whether this is a new item */
	public boolean seen(String uuid, String name, ItemHistory.Where where, List<Trades.Lot> lots, long now) {
		Story story = stories.get(uuid);
		if (story != null) {
			story.seen = now;
			return false;
		}
		story = new Story();
		story.seen = now;
		if (where != null && where.way() != ItemHistory.Way.STORAGE) {
			story.got = now;
			story.from = where.name();
			for (Trades.Lot lot : lots) {
				if (lot.count == 1 && Text.plain(lot.item).equals(name)) story.paid = lot.coins;
			}
		}
		stories.put(uuid, story);
		if (stories.size() > MOST) stories.entrySet().stream().min(Comparator.comparingLong(entry -> entry.getValue().seen)).map(Map.Entry::getKey).ifPresent(stories::remove);
		return true;
	}

	public boolean kill(String uuid) {
		Story story = uuid == null ? null : stories.get(uuid);
		if (story == null) return false;
		story.kills++;
		return true;
	}

	/** @return lines for its description, label and value in turns */
	public List<String[]> lines(CompoundTag tag, boolean kills, ZoneId zone) {
		List<String[]> lines = new ArrayList<>();
		Story story = stories.get(tag.getStringOr("uuid", ""));
		long made = tag.getLongOr("timestamp", 0);
		if (made > 1_500_000_000_000L) lines.add(new String[]{"Made on", day(made, zone)});
		if (story == null) return lines;
		if (story.got > 0) lines.add(new String[]{"Yours since", day(story.got, zone) + (story.from == null || story.from.isEmpty() ? "" : ", " + story.from)});
		if (story.paid > 0) lines.add(new String[]{"You paid", Text.coins(story.paid)});
		if (kills && story.kills > 0) lines.add(new String[]{"Kills with it", Text.count(story.kills)});
		return lines;
	}

	private static String day(long time, ZoneId zone) {
		return DAY.format(Instant.ofEpochMilli(time).atZone(zone));
	}
}
