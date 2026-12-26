import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;

/**
 * Счётчик номеров changeset'ов, хранящийся в текстовом файле.
 */
public class ChangesetCounter {

    private final Path counterFile;

    /**
     * @param counterFile файл со счётчиком
     */
    public ChangesetCounter(Path counterFile) {
        this.counterFile = counterFile;
    }

    /**
     * Читает номер changeset из файла счётчика и сохраняет обратно number + 1.
     */
    String next() throws IOException {
        long number = Long.parseLong(Files.readString(counterFile, StandardCharsets.UTF_8).trim());
        Files.writeString(counterFile, Long.toString(number + 1), StandardCharsets.UTF_8,
                StandardOpenOption.WRITE, StandardOpenOption.TRUNCATE_EXISTING);
        return String.format("%02d", number);
    }

    /** Сбрасывает счётчик в {@code 1}. */
    void reset() throws IOException {
        Files.writeString(counterFile, "1", StandardCharsets.UTF_8,
                StandardOpenOption.WRITE, StandardOpenOption.TRUNCATE_EXISTING);
    }
}