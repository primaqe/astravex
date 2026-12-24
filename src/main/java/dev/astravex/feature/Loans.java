package dev.astravex.feature;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** What was lent to others or borrowed from them, and the last trades it can be noted from. */
public final class Loans {
	private static final Pattern MENU = Pattern.compile("You\\s{2,}(\\w{2,16})");
	private static final Pattern JOINED = Pattern.compile("(?:Friend|Guild) > (?:\\[.+?] )?(\\w{2,16}) joined\\.");
	private static final Pattern NEARBY = Pattern.compile("\\[\\d+] (?:\\[.+?] )?(\\w{2,16})\\b.*");
	private static final int TRADES = 6;
	private static final long REMIND_MS = 60 * 60_000;

	public static final class Loan {
		public String player;
		public String id;
		public String item;
		public long count;
		public boolean lent;
		public long time;
	}

	/** @param count positive if the player got them */
	public record Part(String id, String name, long count) {
	}

	public static final class Trade {
		public String player;
		public long time;
		public List<Part> parts = new ArrayList<>();
	}

	private final List<Loan> loans;
	private final List<Trade> trades;
	private final Map<String, Long> reminded = new HashMap<>();
	private Map<String, Part> open;
	private String partner;
	private long left;

	public Loans(List<Loan> loans, List<Trade> trades) {
		this.loans = loans;
		this.trades = trades;
	}

	/** @return who the player trades with in this menu, or null */
	public static String partner(String title) {
		Matcher matcher = title == null ? null : MENU.matcher(title);
		return matcher != null && matcher.matches() ? matcher.group(1) : null;
	}

	/** Items lie in the menu during a trade and come back if it is cancelled, so only the sum tells what happened. */
	public void moved(String player, String id, String name, long count) {
		if (open == null || !player.equals(partner)) {
			open = new LinkedHashMap<>();
			partner = player;
		}
		open.merge(id, new Part(id, name, count), (a, b) -> new Part(id, a.name, a.count + b.count));
	}

	/** Call regularly. @param trading who the open menu is a trade with, or null @return loans that came back with a trade that just ended */
	public List<String> tick(String trading, long now) {
		if (open == null) return List.of();
		if (partner.equals(trading)) {
			left = now;
			return List.of();
		}
		if (now - left < 2000) return List.of();
		Trade trade = new Trade();
		trade.player = partner;
		trade.time = now;
		open.values().stream().filter(part -> part.count != 0).forEach(trade.parts::add);
		open = null;
		if (trade.parts.isEmpty()) return List.of();
		trades.addFirst(trade);
		if (trades.size() > TRADES) trades.removeLast();
		return returned(trade);
	}

	private List<String> returned(Trade trade) {
		List<String> done = new ArrayList<>();
		for (Part part : trade.parts) {
			long rest = Math.abs(part.count);
			for (Loan loan : List.copyOf(loans)) {
				if (rest == 0 || !loan.player.equalsIgnoreCase(trade.player) || !part.id.equals(loan.id) || loan.lent != part.count > 0) continue;
				long back = Math.min(rest, loan.count);
				rest -= back;
				loan.count -= back;
				done.add((back > 1 ? back + "x " : "") + loan.item + (loan.lent ? " is back from " : " is back with ") + loan.player);
				if (loan.count == 0) loans.remove(loan);
			}
		}
		return done;
	}

	public void add(String player, String id, String item, long count, boolean lent, long now) {
		Loan loan = new Loan();
		loan.player = player;
		loan.id = id;
		loan.item = item;
		loan.count = count;
		loan.lent = lent;
		loan.time = now;
		loans.addFirst(loan);
	}

	/** Notes everything of a trade that went one way. */
	public void note(Trade trade, boolean lent, long now) {
		for (Part part : trade.parts) {
			if (part.count > 0 != lent) add(trade.player, part.id, part.name, Math.abs(part.count), lent, now);
		}
		trades.remove(trade);
	}

	public static String joined(String message) {
		Matcher matcher = JOINED.matcher(message);
		return matcher.matches() ? matcher.group(1) : null;
	}

	/** @return the names of real players in the player list */
	public static Set<String> nearby(List<String> list) {
		Set<String> names = new HashSet<>();
		for (String line : list) {
			Matcher matcher = NEARBY.matcher(line);
			if (matcher.matches()) names.add(matcher.group(1));
		}
		return names;
	}

	/** @return what is open with this player, at most once an hour */
	public List<Loan> remind(String player, long now) {
		List<Loan> with = loans.stream().filter(loan -> loan.player.equalsIgnoreCase(player)).toList();
		if (with.isEmpty() || now - reminded.getOrDefault(player.toLowerCase(), -REMIND_MS) < REMIND_MS) return List.of();
		reminded.put(player.toLowerCase(), now);
		return with;
	}

	public List<Loan> loans() {
		return loans;
	}

	public List<Trade> trades() {
		return trades;
	}
}
