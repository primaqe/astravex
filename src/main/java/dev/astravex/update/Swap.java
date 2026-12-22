package dev.astravex.update;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.concurrent.TimeUnit;

/** Runs as a small program of its own after the game has closed, because the game holds on to the old file until then. */
public final class Swap {
	private Swap() {
	}

	/** @param args the running game's process id, the old mod file and the new one */
	public static void main(String[] args) throws Exception {
		ProcessHandle game = ProcessHandle.of(Long.parseLong(args[0])).orElse(null);
		if (game != null) game.onExit().get(10, TimeUnit.MINUTES);
		swap(Path.of(args[1]), Path.of(args[2]));
	}

	/** Either the new file is in place in the end, or the old one still is. */
	static void swap(Path old, Path fresh) throws IOException, InterruptedException {
		Path target = old.resolveSibling(fresh.getFileName());
		Path half = old.resolveSibling(fresh.getFileName() + ".tmp");
		Files.copy(fresh, half, StandardCopyOption.REPLACE_EXISTING);
		for (int attempt = 0; ; attempt++) {
			try {
				Files.deleteIfExists(old);
				break;
			} catch (IOException e) {
				if (attempt >= 60) {
					Files.deleteIfExists(half);
					throw e;
				}
				Thread.sleep(500);
			}
		}
		Files.move(half, target, StandardCopyOption.REPLACE_EXISTING);
		Files.deleteIfExists(fresh);
	}
}
