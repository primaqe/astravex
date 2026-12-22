package dev.astravex.update;

import com.google.gson.JsonParser;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.junit.jupiter.api.Assertions.*;

class UpdaterTest {
	private static final String NAME = "astravex-1.1.0+mc26.2.jar";

	private static byte[] jar(String id, String version) throws IOException {
		ByteArrayOutputStream bytes = new ByteArrayOutputStream();
		try (ZipOutputStream zip = new ZipOutputStream(bytes)) {
			zip.putNextEntry(new ZipEntry("fabric.mod.json"));
			zip.write("{\"id\":\"%s\",\"version\":\"%s\"}".formatted(id, version).getBytes(StandardCharsets.UTF_8));
		}
		return bytes.toByteArray();
	}

	private static String release(String version, String name, String url, String digest) {
		return "{\"tag_name\":\"v%s\",\"body\":\"News\",\"assets\":[{\"name\":\"other.jar\",\"browser_download_url\":\"https://x\"},{\"name\":\"%s\",\"browser_download_url\":\"%s\",\"digest\":%s}]}".formatted(version, name, url, digest);
	}

	private static Updater.State settle(Updater updater, Updater.State busy) throws InterruptedException {
		for (int i = 0; i < 200 && updater.state() == busy; i++) Thread.sleep(25);
		return updater.state();
	}

	/** @return the state after looking and downloading */
	private static Updater.State update(Path folder, byte[] file, boolean rightChecksum) throws Exception {
		HttpServer server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
		String address = "http://127.0.0.1:" + server.getAddress().getPort();
		String digest = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(rightChecksum ? file : new byte[0]));
		byte[] json = release("1.1.0", NAME, address + "/file", "\"sha256:" + digest + "\"").getBytes(StandardCharsets.UTF_8);
		server.createContext("/", exchange -> {
			byte[] answer = exchange.getRequestURI().getPath().equals("/file") ? file : json;
			exchange.sendResponseHeaders(200, answer.length);
			exchange.getResponseBody().write(answer);
			exchange.close();
		});
		server.start();
		try {
			Updater updater = new Updater(folder, "1.0.0+mc26.2", "26.2", URI.create(address + "/latest"), false);
			updater.tick(false, 1);
			assertEquals(Updater.State.IDLE, updater.state(), "looked although it is switched off");
			updater.tick(true, 1);
			assertEquals(Updater.State.AVAILABLE, settle(updater, Updater.State.CHECKING));
			assertTrue(updater.pollNews());
			assertFalse(updater.pollNews());
			assertEquals("1.1.0", updater.offered());
			assertFalse(Files.exists(folder.resolve(NAME)), "downloaded without being asked");
			updater.download();
			return settle(updater, Updater.State.LOADING);
		} finally {
			server.stop(0);
		}
	}

	@Test
	void onlyTheRightFileIsAccepted(@TempDir Path folder) throws Exception {
		assertEquals(Updater.State.FAILED, update(folder.resolve("a"), jar("astravex", "1.1.0+mc26.2"), false));
		assertEquals(Updater.State.FAILED, update(folder.resolve("b"), jar("somethingelse", "1.1.0"), true));
		assertEquals(Updater.State.FAILED, update(folder.resolve("c"), jar("astravex", "1.0.5"), true));
		assertFalse(Files.exists(folder.resolve("a").resolve(NAME)));
		assertFalse(Files.exists(folder.resolve("b").resolve(NAME)));
		assertEquals(Updater.State.READY, update(folder.resolve("d"), jar("astravex", "1.1.0+mc26.2"), true));
		assertTrue(Files.exists(folder.resolve("d").resolve(NAME)));
	}

	@Test
	void onlyGitHubIsTrusted(@TempDir Path folder) throws Exception {
		Updater updater = new Updater(folder, "1.0.0", "26.2", URI.create("https://example.invalid/latest"), true);
		updater.check(0);
		assertEquals(Updater.State.FAILED, settle(updater, Updater.State.CHECKING));
		assertEquals(Updater.State.UNCONNECTED, new Updater(folder, "1.0.0", "26.2", "").state());
		assertEquals(Updater.State.UNCONNECTED, new Updater(folder, "1.0.0", "26.2", "not a repository").state());
	}

	@Test
	void versionsAreCompared() {
		assertTrue(Updater.compare("1.10.0", "1.9.3+mc26.2") > 0);
		assertTrue(Updater.compare("1.0.0", "1.0.0+mc26.2") == 0);
		assertTrue(Updater.compare("1.1", "1.0.9") > 0);
		assertTrue(Updater.compare("1.1.0-beta", "1.1.0") < 0);
		assertTrue(Updater.compare("0.9", "1.0.0") < 0);
	}

	@Test
	void filesForOtherVersionsOfTheGameAreIgnored() {
		assertNull(Updater.read(JsonParser.parseString(release("1.1.0", "astravex-1.1.0+mc27.0.jar", "https://x", "null")).getAsJsonObject(), "26.2"));
		assertEquals("", Updater.read(JsonParser.parseString(release("1.1.0", NAME, "https://x", "null")).getAsJsonObject(), "26.2").sha256());
	}

	/** Really starts the little program that exchanges the files. */
	@Test
	void theOldFileIsReplaced(@TempDir Path folder) throws Exception {
		Path old = Files.writeString(Files.createDirectories(folder.resolve("mods folder")).resolve("astravex-1.0.0+mc26.2.jar"), "old");
		Path other = Files.writeString(folder.resolve("mods folder").resolve("other.jar"), "other");
		Path fresh = Files.writeString(folder.resolve(NAME), "new");
		Process process = new ProcessBuilder(Path.of(System.getProperty("java.home"), "bin", "java").toString(), "-cp", Path.of(Swap.class.getProtectionDomain().getCodeSource().getLocation().toURI()).toString(),
				Swap.class.getName(), "999999999", old.toString(), fresh.toString()).inheritIO().start();
		assertEquals(0, process.waitFor());
		assertFalse(Files.exists(old));
		assertEquals("new", Files.readString(old.resolveSibling(NAME)));
		assertEquals("other", Files.readString(other));
		try (var files = Files.list(old.getParent())) {
			assertEquals(2, files.count());
		}
	}
}
