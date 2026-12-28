package ru.xeelg.liquibase.generator;

import ru.xeelg.liquibase.generator.model.OutputMode;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

/**
 * Чтение настроек приложения из YAML-конфигурации.
 *
 * <p>Конфигурация читается построчно: значение — это текст после первого вхождения
 * {@code ключ:} в строке, внешние кавычки по желанию снимаются.</p>
 */
@Component
public class AppOptions {

    private final Path CONFIG_FILE = Path.of("src/main/resources/application.yaml");

    /**
     * Читает настройку output_mode из YAML-конфигурации.
     */
    public OutputMode getOutputMode() throws IOException {
        String value = readOption("output_mode");
        if (value == null || value.isEmpty()) {
            return OutputMode.ONE_FILE;
        }
        try {
            return OutputMode.valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    /**
     * Читает boolean-настройку clean_output_directory из YAML-конфигурации.
     */
    public boolean isCleanOutputDirectory() throws IOException {
        return readOptionBool("clean_output_directory");
    }

    /**
     * Читает строковую настройку task_name из YAML-конфигурации.
     */
    public String getTaskName() throws IOException {
        return readOption("task_name");
    }

    /**
     * Читает boolean-настройку generate_multiplle_files из YAML-конфигурации.
     */
    public boolean isGenerateMultipleFiles() throws IOException {
        return readOptionBool("generate_multiplle_files");
    }

    public boolean isResultTableLowerCase() throws IOException {
        return readOptionBool("result_table_lower_case");
    }

    public boolean isSplitCsvFilenameBySpace() throws IOException {
        return readOptionBool("split_csv_filename_by_space");
    }

    public boolean isResetChangesetCounter() throws IOException {
        return readOptionBool("reset_changeset_counter");
    }

    /**
     * Читает boolean-настройку generate_entities из YAML-конфигурации.
     */
    public boolean isGenerateEntities() throws IOException {
        return readOptionBool("generate_entities");
    }

    /**
     * Читает строковую настройку entity_output_directory из YAML-конфигурации.
     */
    public String getEntityOutputDirectory() throws IOException {
        return readOption("entity_output_directory");
    }

    /**
     * Читает строковую настройку entity_package из YAML-конфигурации.
     */
    public String getEntityPackage() throws IOException {
        return readOption("entity_package");
    }

    public boolean readOptionBool(String key) throws IOException {
        return Boolean.parseBoolean(readOption(key));
    }

    public String readOption(String key) throws IOException {
        String prefix = key + ":";
        for (String line : Files.readAllLines(CONFIG_FILE, StandardCharsets.UTF_8)) {
            String trimmed = line.trim();
            if (trimmed.startsWith(prefix)) {
                String value = trimmed.substring(prefix.length()).trim();
                if (value.length() >= 2
                        && ((value.startsWith("\"") && value.endsWith("\""))
                        || (value.startsWith("'") && value.endsWith("'")))) {
                    value = value.substring(1, value.length() - 1);
                }
                return value;
            }
        }
        return null;
    }
}