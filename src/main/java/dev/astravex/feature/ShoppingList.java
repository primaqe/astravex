package dev.astravex.feature;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Things to get; what comes into the inventory ticks them off. */
public final class ShoppingList {
	public static final class Need {
		public String id;
		public long need;
		public long got;

		public boolean done() {
			return got >= need;
		}
	}

	private final List<Need> needs;

	public ShoppingList(List<Need> needs) {
		this.needs = needs;
	}

	public void add(String id, long count) {
		if (count <= 0) return;
		Need need = needs.stream().filter(one -> one.id.equals(id) && !one.done()).findFirst().orElse(null);
		if (need == null) {
			needs.removeIf(one -> one.id.equals(id));
			need = new Need();
			need.id = id;
			needs.add(need);
		}
		need.need += count;
	}

	public void addAll(Map<String, Long> parts) {
		parts.forEach(this::add);
	}

	/** @return the entry if these were the last ones missing */
	public Need got(String id, long count) {
		for (Need need : needs) {
			if (!need.id.equals(id) || need.done() || count <= 0) continue;
			need.got = Math.min(need.need, need.got + count);
			return need.done() ? need : null;
		}
		return null;
	}

	public boolean wants(String id) {
		return needs.stream().anyMatch(need -> need.id.equals(id) && !need.done());
	}

	public void tick(Need need) {
		need.got = need.done() ? 0 : need.need;
	}

	public void remove(Need need) {
		needs.remove(need);
	}

	public void clearDone() {
		needs.removeIf(Need::done);
	}

	public List<Need> needs() {
		return needs;
	}

	/** @return what is missing first */
	public List<Need> sorted() {
		List<Need> sorted = new ArrayList<>(needs.stream().filter(need -> !need.done()).toList());
		needs.stream().filter(Need::done).forEach(sorted::add);
		return sorted;
	}

	public long left() {
		return needs.stream().filter(need -> !need.done()).count();
	}
}
