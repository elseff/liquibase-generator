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
public final class AppOptions {

    private static final Path CONFIG_FILE = Path.of("src/main/resources/application.yaml");

    private AppOptions() {
    }

    /**
     * Читает настройку output_mode из YAML-конфигурации.
     */
    public static OutputMode readOutputMode() throws IOException {
        String value = readSetting("output_mode");
        if (value == null || value.isEmpty()) {
            return OutputMode.SEPARATE_FILES;
        }
        try {
            return OutputMode.valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Неизвестное значение changelog_output: " + value);
        }
    }

    /**
     * Читает boolean-настройку clean_changelogs_output из YAML-конфигурации.
     */
    public static boolean readCleanChangelogsOutput() throws IOException {
        return readBooleanSetting("clean_changelogs_output");
    }

    /**
     * Читает строковую настройку task_name из YAML-конфигурации.
     */
    public static String readTaskName() throws IOException {
        return readSetting("task_name");
    }

    /**
     * Читает boolean-настройку generate_multiplle_files из YAML-конфигурации.
     */
    public static boolean readGenerateMultipleFiles() throws IOException {
        return readBooleanSetting("generate_multiplle_files");
    }

    public static boolean readBooleanSetting(String key) throws IOException {
        return Boolean.parseBoolean(readSetting(key));
    }

    public static String readSetting(String key) throws IOException {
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