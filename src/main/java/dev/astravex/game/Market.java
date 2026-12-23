package dev.astravex.game;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Duration;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Market prices from Hypixel's public bazaar API and a public list of lowest BINs. The requests are plain downloads that carry
 * nothing about the player.
 */
public final class Market {
	private static final URI BAZAAR = URI.create("https://api.hypixel.net/v2/skyblock/bazaar");
	private static final URI LOWEST_BINS = URI.create("https://lb.tricked.pro/lowestbins");
	private static final java.util.List<String> TIERS = java.util.List.of("COMMON", "UNCOMMON", "RARE", "EPIC", "LEGENDARY", "MYTHIC");
	private static final long REFRESH_MS = 3 * 60_000;
	private static final long RETRY_MS = 5 * 60_000;

	/** What an item costs right now and what it sells for right now; on the auction house both are the lowest BIN. */
	public record Price(double buy, double sell, boolean bazaar) {
	}

	private static final class Data {
		long time;
		Map<String, Price> prices = new HashMap<>();
		/** How many the bazaar's customers bought and sold at once in the last seven days. */
		Map<String, long[]> weeks = new HashMap<>();
	}

	private final Catalog catalog;
	private final JsonFile<Data> file;
	private volatile Data data;
	private volatile long nextRefresh;
	private volatile boolean fresh;

	public Market(Catalog catalog, Path cache) throws IOException {
		this.catalog = catalog;
		this.file = new JsonFile<>(cache, Data.class);
		Data cached = file.read(d -> d.prices != null);
		this.data = cached == null ? new Data() : cached;
		this.nextRefresh = data.time + REFRESH_MS;
	}

	/** Without downloads, for tests. */
	public Market(Catalog catalog, Map<String, Price> prices) {
		this.catalog = catalog;
		this.file = null;
		this.data = new Data();
		this.data.prices = prices;
	}

	public long time() {
		return data.time;
	}

	/** @return true once after every download */
	public boolean pollFresh() {
		boolean result = fresh;
		fresh = false;
		return result;
	}

	/** Enchantments, shards, pets and runes are sold but missing in Hypixel's item list, so the catalog learns them from here. */
	public void teach(Catalog catalog) {
		for (String id : data.prices.keySet()) {
			if (!id.matches("(ENCHANTMENT_|SHARD_|RUNE-).*|PET-.*[A-Z]")) continue;
			Look look = new Look(id.startsWith("ENCHANTMENT_") ? "minecraft:enchanted_book" : id.startsWith("PET-") ? "minecraft:bone" : "minecraft:prismarine_shard", null, null, -1, false);
			int tier = id.startsWith("PET-") ? Math.max(0, TIERS.indexOf(id.substring(id.lastIndexOf('-') + 1))) : 2;
			catalog.add(new Catalog.Item(id, Catalog.title(id), tier, 0, look));
		}
	}

	/** @return null if nobody sells it */
	public Price of(String id) {
		if (id == null) return null;
		Map<String, Price> prices = data.prices;
		Price price = prices.get(id);
		if (price != null) return price;
		if (id.startsWith("ENCHANTMENT_")) return prices.get(id.replaceFirst("ENCHANTMENT_(.*)_(\\d+)", "ENCHANTED_BOOK-$1-$2"));
		return id.contains("-") ? prices.get(id.replace('-', ':')) : null;
	}

	/** What one of these brings when sold now, or 0. */
	public double sell(String id, String name) {
		Price price = of(id);
		if (price == null && name != null && name.endsWith(" Shard")) price = of("SHARD_" + name.substring(0, name.length() - 6).toUpperCase(Locale.ROOT).replace(' ', '_'));
		double npc = catalog.byId(id) == null ? 0 : catalog.byId(id).npc();
		return price == null ? npc : Math.max(price.sell, npc);
	}

	/** Call regularly; downloads in the background when it is time to. */
	public void tick(boolean enabled, long now, Consumer<Exception> onError) {
		if (!enabled || now < nextRefresh) return;
		nextRefresh = now + REFRESH_MS;
		Thread.ofVirtual().name("astravex-market").start(() -> {
			try (HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(15)).followRedirects(HttpClient.Redirect.NORMAL).build()) {
				Data next = new Data();
				next.time = now;
				JsonObject bazaar = get(client, BAZAAR);
				next.prices = read(bazaar, get(client, LOWEST_BINS));
				next.weeks = weeks(bazaar);
				data = next;
				fresh = true;
				file.write(next);
			} catch (IOException | RuntimeException e) {
				nextRefresh = now + RETRY_MS;
				onError.accept(e);
			} catch (InterruptedException e) {
				Thread.currentThread().interrupt();
			}
		});
	}

	private static JsonObject get(HttpClient client, URI uri) throws IOException, InterruptedException {
		HttpRequest request = HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(40)).header("User-Agent", "Astravex-Mod").build();
		HttpResponse<InputStream> response = client.send(request, HttpResponse.BodyHandlers.ofInputStream());
		try (InputStreamReader reader = new InputStreamReader(response.body(), StandardCharsets.UTF_8)) {
			if (response.statusCode() != 200) throw new IOException(uri.getHost() + " answered " + response.statusCode());
			return JsonParser.parseReader(reader).getAsJsonObject();
		}
	}

	/** @param offer whether to wait for buyers instead of selling at once @return how many change hands that way in a day, -1 if unknown */
	public long perDay(String id, boolean offer) {
		Map<String, long[]> weeks = data.weeks;
		if (weeks == null || id == null) return -1;
		long[] week = weeks.getOrDefault(id, weeks.get(id.replace('-', ':')));
		return week == null ? -1 : week[offer ? 0 : 1] / 7;
	}

	private static Map<String, long[]> weeks(JsonObject bazaar) {
		Map<String, long[]> weeks = new HashMap<>();
		for (Map.Entry<String, JsonElement> product : bazaar.getAsJsonObject("products").entrySet()) {
			JsonObject status = product.getValue().getAsJsonObject().getAsJsonObject("quick_status");
			weeks.put(product.getKey(), new long[]{status.get("buyMovingWeek").getAsLong(), status.get("sellMovingWeek").getAsLong()});
		}
		return weeks;
	}

	static Map<String, Price> read(JsonObject bazaar, JsonObject lowestBins) {
		Map<String, Price> prices = new HashMap<>();
		for (Map.Entry<String, JsonElement> bin : lowestBins.entrySet()) {
			double price = bin.getValue().getAsDouble();
			if (price > 0) prices.put(bin.getKey(), new Price(price, price, false));
		}
		for (Map.Entry<String, JsonElement> product : bazaar.getAsJsonObject("products").entrySet()) {
			JsonObject status = product.getValue().getAsJsonObject().getAsJsonObject("quick_status");
			double buy = status.get("buyPrice").getAsDouble();
			double sell = status.get("sellPrice").getAsDouble();
			if (buy > 0 || sell > 0) prices.put(product.getKey(), new Price(buy, sell, true));
		}
		return prices;
	}
}
