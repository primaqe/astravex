package dev.astravex.feature;

import java.util.Arrays;

/** Which of the player's own slots are locked, and which are tied to a place in the hotbar. Behaves like the slot locking of NotEnoughUpdates. */
public final class SlotLocks {
	/** Hotbar 0 to 8, inventory 9 to 35, armor 36 to 39. */
	public static final int SLOTS = 40;
	/** The SkyBlock menu, which can't be moved anyway. */
	public static final int MENU = 8;
	private static final int HOTBAR = 9;
	private static final int NONE = -1;

	/** What is saved. */
	public static final class Data {
		public boolean[] locked = new boolean[SLOTS];
		public int[] bound = none();

		private static int[] none() {
			int[] bound = new int[SLOTS];
			Arrays.fill(bound, NONE);
			return bound;
		}

		boolean broken() {
			return locked == null || bound == null || locked.length != SLOTS || bound.length != SLOTS || Arrays.stream(bound).anyMatch(slot -> slot < NONE || slot >= SLOTS);
		}
	}

	public enum Way { PASS, BLOCK, SWAP }

	/** What happens instead of a click. @param slot the inventory or armor slot to exchange with the hotbar slot */
	public record Answer(Way way, int slot, int hotbar) {
		private static final Answer PASS = new Answer(Way.PASS, NONE, NONE);
		private static final Answer BLOCK = new Answer(Way.BLOCK, NONE, NONE);
	}

	private final Data data;

	public SlotLocks(Data data) {
		this.data = data;
		if (data.broken()) reset();
	}

	public static boolean valid(int slot) {
		return slot >= 0 && slot < SLOTS && slot != MENU;
	}

	private static boolean hotbar(int slot) {
		return slot >= 0 && slot < HOTBAR;
	}

	public boolean locked(int slot) {
		return valid(slot) && data.locked[slot];
	}

	/** @return the slot this one is tied to, or -1 */
	public int bound(int slot) {
		return valid(slot) ? data.bound[slot] : NONE;
	}

	/** @return whether nothing may leave this slot */
	public boolean kept(int slot, boolean boundToo) {
		return locked(slot) || boundToo && bound(slot) != NONE;
	}

	/** The key was pressed over a slot. @return whether it is locked now */
	public boolean toggle(int slot) {
		if (!valid(slot)) return false;
		data.locked[slot] = !data.locked[slot];
		data.bound[slot] = NONE;
		if (data.locked[slot] && hotbar(slot)) {
			for (int i = 0; i < SLOTS; i++) {
				if (data.bound[i] == slot) data.bound[i] = NONE;
			}
		}
		return data.locked[slot];
	}

	/** Several slots can lead to one place in the hotbar, which itself leads to the last of them. @return whether anything changed */
	public boolean bind(int slot, int hotbar) {
		if (!valid(slot) || !valid(hotbar) || hotbar(slot) || !hotbar(hotbar) || data.locked[hotbar]) return false;
		if (data.bound[slot] == hotbar && data.bound[hotbar] == slot && !data.locked[slot]) return false;
		data.locked[slot] = false;
		data.bound[slot] = hotbar;
		data.bound[hotbar] = slot;
		return true;
	}

	/** The mouse left all slots while the key was still held. @return whether anything changed */
	public boolean release(int slot) {
		if (!valid(slot) || data.bound[slot] == NONE && !data.locked[slot]) return false;
		if (data.bound[slot] != NONE) data.bound[data.bound[slot]] = NONE;
		data.bound[slot] = NONE;
		data.locked[slot] = false;
		return true;
	}

	/**
	 * @param number the hotbar slot of a pressed number key, or -1
	 * @param shift whether this click would move the whole stack
	 * @param binding whether tied slots are switched on
	 * @param boundToo whether tied slots are locked as well
	 */
	public Answer click(int slot, int number, boolean shift, boolean binding, boolean boundToo) {
		if (!valid(slot)) return number >= 0 && kept(number, binding && boundToo) ? Answer.BLOCK : Answer.PASS;
		if (data.locked[slot] || number >= 0 && kept(number, binding && boundToo)) return Answer.BLOCK;
		int other = data.bound[slot];
		if (!binding || other == NONE) return Answer.PASS;
		if (!shift) return boundToo ? Answer.BLOCK : Answer.PASS;
		if (!hotbar(slot)) {
			if (data.locked[other]) return Answer.PASS;
			data.bound[other] = slot;
			return new Answer(Way.SWAP, slot, other);
		}
		if (data.locked[other] || data.bound[other] != slot) {
			data.bound[slot] = NONE;
			return Answer.PASS;
		}
		return new Answer(Way.SWAP, other, slot);
	}

	public int count() {
		int count = 0;
		for (int i = 0; i < SLOTS; i++) {
			if (data.locked[i] || i >= HOTBAR && data.bound[i] != NONE) count++;
		}
		return count;
	}

	public void reset() {
		data.locked = new boolean[SLOTS];
		data.bound = Data.none();
	}
}
