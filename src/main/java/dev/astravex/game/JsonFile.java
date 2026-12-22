package dev.astravex.game;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.function.Predicate;

/** Reads and writes one JSON file without ever leaving a half-written one behind. */
public final class JsonFile<T> {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

	private final Path file;
	private final Class<T> type;

	public JsonFile(Path file, Class<T> type) {
		this.file = file;
		this.type = type;
	}

	/** @return null if there is no usable file; a damaged one is set aside as {@code .broken} rather than overwritten */
	public T read(Predicate<T> valid) throws IOException {
		if (!Files.exists(file)) return null;
		T data = null;
		try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
			data = GSON.fromJson(reader, type);
		} catch (JsonParseException e) {
			// handled below, once the file is closed
		}
		if (data != null && valid.test(data)) return data;
		Files.move(file, file.resolveSibling(file.getFileName() + ".broken"), StandardCopyOption.REPLACE_EXISTING);
		return null;
	}

	public void write(T data) throws IOException {
		Files.createDirectories(file.getParent());
		Path temp = file.resolveSibling(file.getFileName() + ".tmp");
		try (Writer writer = Files.newBufferedWriter(temp, StandardCharsets.UTF_8)) {
			GSON.toJson(data, writer);
		}
		try {
			Files.move(temp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
		} catch (AtomicMoveNotSupportedException e) {
			Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
		}
	}
}
