package ru.xeelg.liquibase.generator.utils;

import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

@Component
public class FileUtils {

    /**
     * Удаляет всё содержимое директории, если она существует.
     */
    public  void cleanDirectory(Path dir) throws IOException {
        if (!Files.exists(dir)) {
            return;
        }
        try (var stream = Files.walk(dir)) {
            List<Path> paths = stream.sorted(Comparator.reverseOrder()).toList();
            for (Path path : paths) {
                if (!path.equals(dir)) {
                    Files.deleteIfExists(path);
                }
            }
        }
        System.out.println("Директория очищена: " + dir);
    }

    /**
     * Ищет файлы с расширением .csv
     */
    public List<String> findCsvFiles(Path directory) throws IOException {
        try (var stream = Files.list(directory)) {
            return stream
                    .filter(Files::isRegularFile)
                    .filter(p -> p.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".csv"))
                    .map(p -> p.getFileName().toString())
                    .toList();
        }
    }
}
