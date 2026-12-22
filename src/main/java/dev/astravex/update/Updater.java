package dev.astravex.update;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.astravex.Astravex;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.HexFormat;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Looks for new versions on the mod's GitHub page. Nothing is downloaded before the player asks for it, and a file is only installed
 * if it is exactly the one GitHub lists.
 */
public final class Updater {
	private static final long REPEAT_MS = 60 * 60_000;
	private static final int MAX_BYTES = 64 * 1024 * 1024;
	private static final List<String> HOSTS = List.of("github.com", "api.github.com", "objects.githubusercontent.com", "release-assets.githubusercontent.com");

	public enum State {
		/** There is no page to look at yet. */
		UNCONNECTED,
		IDLE, CHECKING, CURRENT, AVAILABLE, LOADING, READY, FAILED
	}

	record Release(String version, URI file, String name, String sha256, String notes) {
	}

	private final Path folder;
	private final String version;
	private final String game;
	private final URI latest;
	/** false only in tests, which use a server of their own. */
	private final boolean strict;
	private volatile State state;
	private volatile Release release;
	private volatile Path ready;
	private volatile boolean news;
	private volatile long nextCheck;

	/** @param repository like "name/project", empty if there is none */
	public Updater(Path folder, String version, String game, String repository) {
		this(folder, version, game, repository.matches("[\\w.-]+/[\\w.-]+") ? URI.create("https://api.github.com/repos/" + repository + "/releases/latest") : null, true);
	}

	Updater(Path folder, String version, String game, URI latest, boolean strict) {
		this.folder = folder;
		this.version = version;
		this.game = game;
		this.latest = latest;
		this.strict = strict;
		state = latest == null ? State.UNCONNECTED : State.IDLE;
	}

	public State state() {
		return state;
	}

	public String version() {
		return version;
	}

	/** @return the newer version, or null */
	public String offered() {
		return release == null ? null : release.version;
	}

	public String notes() {
		return release == null ? "" : release.notes;
	}

	/** @return true once when a new version was found */
	public boolean pollNews() {
		boolean result = news;
		news = false;
		return result;
	}

	public void tick(boolean enabled, long now) {
		if (enabled && now >= nextCheck && (state == State.IDLE || state == State.CURRENT || state == State.FAILED && release == null)) check(now);
	}

	public void check(long now) {
		if (latest == null || state == State.CHECKING || state == State.LOADING || state == State.READY) return;
		nextCheck = now + REPEAT_MS;
		state = State.CHECKING;
		work(this::look);
	}

	public void download() {
		if (release == null || state != State.AVAILABLE && state != State.FAILED) return;
		state = State.LOADING;
		work(this::load);
	}

	private interface Job {
		void run(HttpClient client) throws IOException, InterruptedException;
	}

	private void work(Job job) {
		Thread.ofVirtual().name("astravex-update").start(() -> {
			try (HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(15)).followRedirects(HttpClient.Redirect.NORMAL).build()) {
				job.run(client);
			} catch (IOException | RuntimeException e) {
				Astravex.LOGGER.warn("Update failed: {}", e.toString());
				state = State.FAILED;
			} catch (InterruptedException e) {
				state = State.FAILED;
				Thread.currentThread().interrupt();
			}
		});
	}

	private HttpResponse<InputStream> get(HttpClient client, URI uri) throws IOException, InterruptedException {
		trust(uri);
		HttpRequest request = HttpRequest.newBuilder(uri).timeout(Duration.ofMinutes(3)).header("User-Agent", "Astravex-Mod").build();
		HttpResponse<InputStream> response = client.send(request, HttpResponse.BodyHandlers.ofInputStream());
		trust(response.uri());
		if (response.statusCode() != 200) {
			response.body().close();
			throw new IOException(uri.getHost() + " answered " + response.statusCode());
		}
		return response;
	}

	private void trust(URI uri) throws IOException {
		if (strict && (!"https".equals(uri.getScheme()) || !HOSTS.contains(uri.getHost()))) throw new IOException("Not a GitHub address: " + uri.getHost());
	}

	private void look(HttpClient client) throws IOException, InterruptedException {
		Release found;
		try (Reader reader = new InputStreamReader(get(client, latest).body(), StandardCharsets.UTF_8)) {
			found = read(JsonParser.parseReader(reader).getAsJsonObject(), game);
		}
		boolean newer = found != null && compare(found.version, version) > 0;
		release = newer ? found : null;
		news = newer;
		state = newer ? State.AVAILABLE : State.CURRENT;
	}

	/** @return null if there is no file for this version of the game */
	static Release read(JsonObject json, String game) {
		String version = json.get("tag_name").getAsString().replaceFirst("^v", "");
		JsonArray files = json.getAsJsonArray("assets");
		for (JsonElement element : files) {
			JsonObject file = element.getAsJsonObject();
			String name = file.get("name").getAsString();
			if (!name.matches("astravex-[\\w.+-]+\\.jar") || name.contains("sources") || !name.contains("mc" + game + ".jar")) continue;
			String digest = file.has("digest") && !file.get("digest").isJsonNull() ? file.get("digest").getAsString() : "";
			String notes = json.has("body") && !json.get("body").isJsonNull() ? json.get("body").getAsString().strip() : "";
			return new Release(version, URI.create(file.get("browser_download_url").getAsString()), name, digest.replaceFirst("^sha256:", ""), notes);
		}
		return null;
	}

	/** Compares like people do: 1.10 is newer than 1.9, and 1.2 is newer than 1.2-beta. */
	static int compare(String a, String b) {
		String[] left = a.split("\\+")[0].split("-", 2);
		String[] right = b.split("\\+")[0].split("-", 2);
		int[] first = numbers(left[0]);
		int[] second = numbers(right[0]);
		for (int i = 0; i < Math.max(first.length, second.length); i++) {
			int result = Integer.compare(i < first.length ? first[i] : 0, i < second.length ? second[i] : 0);
			if (result != 0) return result;
		}
		if (left.length != right.length) return Integer.compare(right.length, left.length);
		return left.length == 1 ? 0 : left[1].compareTo(right[1]);
	}

	private static int[] numbers(String version) {
		Matcher matcher = Pattern.compile("\\d{1,9}").matcher(version);
		return matcher.results().mapToInt(result -> Integer.parseInt(result.group())).toArray();
	}

	private void load(HttpClient client) throws IOException, InterruptedException {
		Release wanted = release;
		if (wanted.sha256.length() != 64) throw new IOException("GitHub lists no checksum for " + wanted.name);
		byte[] bytes;
		try (InputStream body = get(client, wanted.file).body()) {
			bytes = body.readNBytes(MAX_BYTES + 1);
		}
		if (bytes.length > MAX_BYTES) throw new IOException("The file is too large");
		if (!HexFormat.of().formatHex(sha256(bytes)).equalsIgnoreCase(wanted.sha256)) throw new IOException("The file is not the one GitHub lists");
		Files.createDirectories(folder);
		Path file = folder.resolve(wanted.name);
		Files.write(file, bytes);
		if (!isMod(file, wanted.version)) {
			Files.deleteIfExists(file);
			throw new IOException("The file is not version " + wanted.version + " of Astravex");
		}
		ready = file;
		state = State.READY;
	}

	private static byte[] sha256(byte[] bytes) {
		try {
			return MessageDigest.getInstance("SHA-256").digest(bytes);
		} catch (NoSuchAlgorithmException e) {
			throw new IllegalStateException(e);
		}
	}

	private static boolean isMod(Path file, String version) throws IOException {
		try (ZipFile zip = new ZipFile(file.toFile())) {
			ZipEntry entry = zip.getEntry("fabric.mod.json");
			if (entry == null) return false;
			try (Reader reader = new InputStreamReader(zip.getInputStream(entry), StandardCharsets.UTF_8)) {
				JsonObject json = JsonParser.parseReader(reader).getAsJsonObject();
				return json.get("id").getAsString().equals("astravex") && compare(json.get("version").getAsString(), version) == 0;
			}
		}
	}

	/** Call when the game closes. @param installed the file the mod runs from */
	public void install(Path installed) {
		if (state != State.READY || !installed.toString().endsWith(".jar") || !Files.isRegularFile(installed)) return;
		try {
			// Runs from a copy of its own, so that no mod file is in use while they are exchanged.
			Path code = folder.resolve("swap");
			Path target = code.resolve("dev/astravex/update/Swap.class");
			Files.createDirectories(target.getParent());
			try (InputStream in = Swap.class.getResourceAsStream("Swap.class")) {
				Files.write(target, in.readAllBytes());
			}
			String java = ProcessHandle.current().info().command().orElse(Path.of(System.getProperty("java.home"), "bin", "java").toString());
			new ProcessBuilder(java, "-cp", code.toString(), Swap.class.getName(), Long.toString(ProcessHandle.current().pid()), installed.toAbsolutePath().toString(), ready.toAbsolutePath().toString())
					.redirectErrorStream(true).redirectOutput(folder.resolve("install.log").toFile()).start();
		} catch (IOException e) {
			Astravex.LOGGER.error("Could not install the update", e);
		}
	}
}
