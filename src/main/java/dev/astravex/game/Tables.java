package dev.astravex.game;

import com.google.gson.Gson;

import java.io.Reader;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Fixed numbers of the game: collections, skill levels, accessories and the museum. Made by tools/make_progress.py. */
public final class Tables {
	/** @param n its name @param c its category @param t how much every tier needs */
	public record Collection(String n, String c, long[] t) {
	}

	/** @param t its rarity @param u the better versions it can become @param s whether it can't be traded */
	public record Accessory(int t, List<String> u, int s) {
		public List<String> better() {
			return u == null ? List.of() : u;
		}
	}

	/** @param x how much museum XP it gives @param c its category @param b what counts as donated with it @param i the parts of a set */
	public record Exhibit(int x, String c, String b, List<String> i) {
	}

	public Map<String, Collection> collections = new LinkedHashMap<>();
	public Map<String, long[]> skills = new LinkedHashMap<>();
	public Map<String, Accessory> accessories = new LinkedHashMap<>();
	public Map<String, Exhibit> museum = new LinkedHashMap<>();

	public static Tables load(Reader reader) {
		return new Gson().fromJson(reader, Tables.class);
	}
}
