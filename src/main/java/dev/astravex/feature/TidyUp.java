package dev.astravex.feature;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.ToIntFunction;

/** Finds items that lie in more stacks than they need. */
public final class TidyUp {
	/** @param stacks the smallest first @param frees how many slots become empty when all stacks are filled up */
	public record Pile(String id, String name, long count, int frees, List<ItemIndex.Hit> stacks) {
		public String places() {
			Map<String, Integer> places = new LinkedHashMap<>();
			for (ItemIndex.Hit stack : stacks) places.merge(stack.place().label, 1, Integer::sum);
			List<String> parts = new ArrayList<>();
			places.forEach((label, count) -> parts.add(label + (count > 1 ? " (" + count + ")" : "")));
			return String.join(", ", parts);
		}
	}

	private TidyUp() {
	}

	/** These have slots of their own rules, or can't hold just anything. */
	private static boolean counts(String key) {
		return key.startsWith("ender:") || key.startsWith("backpack:") || key.startsWith("chest:") || key.equals("vault");
	}

	/** @param size how many of an item fit into one slot */
	public static List<Pile> find(Map<String, ItemIndex.Place> places, ToIntFunction<ItemIndex.Entry> size) {
		Map<String, List<ItemIndex.Hit>> stacks = new LinkedHashMap<>();
		places.forEach((key, place) -> {
			if (!counts(key)) return;
			for (ItemIndex.Entry entry : place.entries) {
				if (entry.id() != null) stacks.computeIfAbsent(entry.id(), id -> new ArrayList<>()).add(new ItemIndex.Hit(key, place, entry));
			}
		});
		List<Pile> piles = new ArrayList<>();
		stacks.forEach((id, all) -> {
			// Items that never lie on top of each other can't be put together.
			if (all.size() < 2 || all.stream().allMatch(hit -> hit.entry().count() == 1)) return;
			long count = all.stream().mapToLong(hit -> hit.entry().count()).sum();
			long most = Math.max(size.applyAsInt(all.getFirst().entry()), all.stream().mapToLong(hit -> hit.entry().count()).max().orElse(1));
			int frees = (int) (all.size() - Math.ceilDiv(count, most));
			if (frees <= 0) return;
			all.sort(Comparator.comparingLong(hit -> hit.entry().count()));
			piles.add(new Pile(id, all.getFirst().entry().name(), count, frees, all));
		});
		piles.sort(Comparator.comparingInt(Pile::frees).reversed().thenComparing(Pile::name));
		return piles;
	}
}
