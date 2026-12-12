package jellyfinprogress.store;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;

import jellyfinprogress.model.ProgressRecord;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.file.*;
import java.util.*;

/**
 * Single-process JSON store with temp-file replacement; not intended for
 * concurrent processes.
 */
public final class JsonFileProgressStore implements ProgressStore {
	private static final TypeReference<List<ProgressRecord>> TYPE = new TypeReference<>() {
	};
	private final Path path;
	private final ObjectMapper mapper = new ObjectMapper().registerModule(new JavaTimeModule());

	public JsonFileProgressStore(Path path) {
		this.path = path.toAbsolutePath();
	}

	@Override
	public synchronized void upsert(ProgressRecord record) throws IOException {
		Map<String, ProgressRecord> records = loadByKey();
		records.put(record.key(), record);
		persist(records);
	}

	@Override
	public synchronized List<ProgressRecord> all() throws IOException {
		var result = new ArrayList<>(loadByKey().values());
		result.sort(Comparator.comparing(ProgressRecord::userId).thenComparing(ProgressRecord::itemId));
		return List.copyOf(result);
	}

	private Map<String, ProgressRecord> loadByKey() throws IOException {
		if (!Files.exists(path))
			return new LinkedHashMap<>();
		List<ProgressRecord> stored = mapper.readValue(path.toFile(), TYPE);
		Map<String, ProgressRecord> map = new LinkedHashMap<>();
		for (var item : stored)
			map.put(item.key(), item);
		return map;
	}

	private void persist(Map<String, ProgressRecord> records) throws IOException {
		Path parent = path.getParent();
		if (parent != null)
			Files.createDirectories(parent);
		Path temp = path.resolveSibling(path.getFileName() + ".tmp");
		byte[] bytes = mapper.writerWithDefaultPrettyPrinter().writeValueAsBytes(records.values());
		try (FileChannel channel = FileChannel.open(temp, StandardOpenOption.CREATE,
				StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE)) {
			ByteBuffer buffer = ByteBuffer.wrap(bytes);
			while (buffer.hasRemaining())
				channel.write(buffer);
			channel.force(true);
		}
		try {
			Files.move(temp, path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
		} catch (AtomicMoveNotSupportedException e) {
			Files.move(temp, path, StandardCopyOption.REPLACE_EXISTING);
		}
	}
}
