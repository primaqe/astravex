package dev.astravex.feature;

import dev.astravex.Style;

import java.util.Arrays;
import java.util.Locale;
import java.util.regex.Pattern;

/** Decides which messages the player doesn't want to see. */
public final class ChatFilter {
	private static final Pattern LOBBY = Pattern.compile("(?:>>> )?(?:\\[.+?] )?\\w{2,16} (?:joined the lobby!|(?:spooked|slid) into the lobby!)(?: <<<)?|.*(?:found|opened) an? .*Mystery Box.*|\\+\\d+ Mystery Dust.*");
	private static final Pattern TRAVEL = Pattern.compile("Warping\\.\\.\\.|Warping you to .+|Sending to server .+|Warped to .+|Request join for .+|Queuing\\.\\.\\..*|Evacuating.*\\.\\.\\.|You are playing on profile: .+|Profile ID: .+|Welcome to Hypixel SkyBlock!|Latest update: .+|Sending you to .+");
	private static final Pattern BAZAAR = Pattern.compile("(?:\\[Bazaar] )?(?:Putting (?:goods|coins|item) in escrow|Submitting .+|Executing instant .+|Claiming .+|Cancelling .+|Setting up the auction|Processing (?:purchase|bid)|Checking escrow .+|Withdrawing coins|Depositing coins)\\.\\.\\.");
	private static final Pattern ABILITIES = Pattern.compile("Your .+ hit [\\d,]+ enem(?:y|ies) for [\\d,.]+ damage\\.|There are blocks in the way!|This ability is (?:currently )?on cooldown for .+|You do not have enough mana to do this!|Whow! Slow down there!|You can't use this while .+");
	private static final Pattern COMBO = Pattern.compile("\\+\\d+ Kill Combo.*|Your Kill Combo has expired!.*");
	private static final Pattern ADS = Pattern.compile(".*(?:FIRE SALE|Fire Sale|store\\.hypixel\\.net|\\[WATCHDOG ANNOUNCEMENT]).*|Watchdog has banned [\\d,]+ players.*|Staff have banned an additional .+|Blacklisted modifications are a bannable offense!|♨.*");

	private ChatFilter() {
	}

	/** @param text without colors */
	public static boolean hidden(String text, Style.Chat style) {
		if (text.isBlank()) return false;
		if (style.lobby && LOBBY.matcher(text).matches() || style.travel && TRAVEL.matcher(text).matches() || style.bazaar && BAZAAR.matcher(text).matches()
				|| style.abilities && ABILITIES.matcher(text).matches() || style.combo && COMBO.matcher(text).matches() || style.ads && ADS.matcher(text).matches()) return true;
		String low = text.toLowerCase(Locale.ROOT);
		return Arrays.stream(style.words.toLowerCase(Locale.ROOT).split(",")).map(String::strip).anyMatch(word -> word.length() > 1 && low.contains(word));
	}

	/** Lines that only decorate others would look strange as "(2)". */
	public static boolean stacks(String text) {
		return text.chars().filter(Character::isLetterOrDigit).count() >= 3;
	}
}
