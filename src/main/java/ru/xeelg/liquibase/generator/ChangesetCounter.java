package ru.xeelg.liquibase.generator;

import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;

/**
 * Счётчик номеров changeset'ов, хранящийся в текстовом файле.
 */
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class ChangesetCounter {

    Path counterFile;

    /**
     * Читает номер changeset из файла счётчика и сохраняет обратно number + 1.
     */
    public String next() throws IOException {
        long number = Long.parseLong(Files.readString(counterFile, StandardCharsets.UTF_8).trim());
        Files.writeString(counterFile, Long.toString(number + 1), StandardCharsets.UTF_8,
                StandardOpenOption.WRITE, StandardOpenOption.TRUNCATE_EXISTING);
        return String.format("%02d", number);
    }

    /**
     * Сбрасывает счётчик в {@code 1}.
     */
    public void reset() throws IOException {
        Files.writeString(counterFile, "1", StandardCharsets.UTF_8,
                StandardOpenOption.WRITE, StandardOpenOption.TRUNCATE_EXISTING);
    }
}