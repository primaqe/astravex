package dev.astravex.game;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;

import java.io.Reader;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** What can be added to which item, dye colors and helmet skins. Made by tools/make_upgrades.py. */
public final class Upgrades {
	private static final Upgrades EMPTY = new Upgrades();

	/**
	 * @param c its category @param d whether it belongs into dungeons @param s what each star costs, as pairs of item and amount
	 * @param g its gemstone slots: the kind, then what unlocking costs
	 */
	public record Item(String c, int d, List<List<JsonArray>> s, List<JsonArray> g) {
		public List<Map<String, Long>> stars() {
			List<Map<String, Long>> stars = new ArrayList<>();
			if (s != null) s.forEach(star -> stars.add(costs(star)));
			return stars;
		}

		public List<Slot> slots() {
			List<Slot> slots = new ArrayList<>();
			Map<String, Integer> count = new LinkedHashMap<>();
			if (g != null) {
				for (JsonArray slot : g) {
					List<JsonArray> costs = new ArrayList<>();
					for (int i = 1; i < slot.size(); i++) costs.add(slot.get(i).getAsJsonArray());
					String kind = slot.get(0).getAsString();
					slots.add(new Slot(kind, kind + "_" + (count.merge(kind, 1, Integer::sum) - 1), costs(costs)));
				}
			}
			return slots;
		}
	}

	/** @param key its name in the item's own data */
	public record Slot(String kind, String key, Map<String, Long> costs) {
	}

	/** By category, all enchantments that fit. */
	public Map<String, List<String>> enchants = new LinkedHashMap<>();
	/** An item can only have one of each group. */
	public List<List<String>> pools = List.of();
	public Map<String, Integer> levels = new LinkedHashMap<>();
	public Map<String, Item> items = new LinkedHashMap<>();
	/** More than one color for dyes that change. */
	public Map<String, int[]> dyes = new LinkedHashMap<>();
	/** Name, picture and the helmet it is for. */
	public Map<String, List<String>> skins = new LinkedHashMap<>();

	public static Upgrades load(Reader reader) {
		return new Gson().fromJson(reader, Upgrades.class);
	}

	public static Upgrades empty() {
		return EMPTY;
	}

	private static Map<String, Long> costs(List<JsonArray> pairs) {
		Map<String, Long> costs = new LinkedHashMap<>();
		for (JsonArray pair : pairs) {
			JsonElement amount = pair.get(1);
			costs.merge(pair.get(0).getAsString(), amount.getAsLong(), Long::sum);
		}
		return costs;
	}
}
