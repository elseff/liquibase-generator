import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Scanner;

public class CsvToLiquibase {

    private static final Path COUNTER_FILE = Path.of("src/main/resources/changeset-counter.txt");
    private static final Path CONFIG_FILE = Path.of("src/main/resources/application.yaml");
    private static final Path CHANGELOGS_DIR = Path.of("./output/changelogs");

    public static void main(String[] args) throws IOException {
        if (readCleanChangelogsOutput()) {
            cleanDirectory(CHANGELOGS_DIR);
        }
        OutputMode outputMode = readOutputMode();
        System.out.println("Changelog: " + outputMode);
        String taskName = readTaskName();
        if (taskName == null || taskName.isEmpty()) {
            System.out.println("please enter valid task name");
            System.exit(1);
        }
        System.out.printf("Task name is %s\n", taskName);

        List<String> csvFiles = findCsvFiles();
        if (csvFiles.isEmpty()) {
            System.out.println("please enter valid csv file name");
            System.exit(1);
        }

        List<String> selectedFiles;
        if (readGenerateMultipleFiles()) {
            selectedFiles = csvFiles;
        } else {
            String csvFile = selectCsvFile(csvFiles);
            if (csvFile == null || csvFile.isEmpty()) {
                System.out.println("please enter valid csv file name");
                System.exit(1);
            }
            selectedFiles = List.of(csvFile);
        }

        List<GeneratedChangeset> changesets = new ArrayList<>();
        for (String csvFile : selectedFiles) {
            changesets.add(buildChangeset(csvFile, taskName));
        }

        Files.createDirectories(CHANGELOGS_DIR);
        if (outputMode == OutputMode.ONE_FILE) {
            StringBuilder body = new StringBuilder();
            for (GeneratedChangeset cs : changesets) {
                body.append(cs.xml()).append('\n');
            }
            String xml = Templates.CHANGELOG_XML_TEMPLATE.replace("{changeset}", body.toString());
            Path out = CHANGELOGS_DIR.resolve("changelog.xml");
            Files.writeString(out, xml, StandardOpenOption.CREATE_NEW); // не перезаписывает файл
            System.out.println("Создан " + out);
        } else {
            for (GeneratedChangeset cs : changesets) {
                Path out = CHANGELOGS_DIR.resolve("%s_%s.xml".formatted(cs.table(), cs.number()));
                Files.writeString(out, cs.xml(), StandardOpenOption.CREATE_NEW); // не перезаписывает файл
                System.out.println("Создан " + out);
            }
        }
    }

    /**
     * Сгенерированный changeset: имя таблицы, номер и XML-текст.
     */
    record GeneratedChangeset(String table, String number, String xml) {
    }

    /**
     * Генерирует changeset для одного CSV-файла.
     */
    static GeneratedChangeset buildChangeset(String csvFile, String taskName) throws IOException {
        String table = csvFile.split("\\.")[0];
        if (table == null || table.isEmpty()) {
            System.err.println("Please enter a valid table name");
            System.exit(1);
        }
        System.out.printf("table name is %s\n", table);
        String number = nextChangesetNumber(COUNTER_FILE);
        System.out.printf("changeset number is %s\n", number);

        String text = Files.readString(Path.of(csvFile), StandardCharsets.UTF_8).replace("\uFEFF", "");
        List<List<String>> rows = parse(text);
        if (rows.isEmpty() || rows.get(0).size() < 3 || !rows.get(0).get(2).equalsIgnoreCase("NOT NULL")) {
            throw new IllegalArgumentException("Ожидается заголовок: Атрибут;DATATYPE;NOT NULL;...");
        }

        StringBuilder columns = new StringBuilder();
        for (List<String> row : rows.subList(1, rows.size())) {
            if (row.size() < 3) throw new IllegalArgumentException("Мало полей в строке: " + row);
            String name = row.get(0);
            boolean isIdentifier = name.equalsIgnoreCase("id") || name.equalsIgnoreCase("global_id");
            columns.append(column(name, row.get(1), row.get(2), isIdentifier));
        }

        String changeset = Templates.CREATE_TABLE_XML_TEMPLATE
                .replace("{taskName}", escape(taskName))
                .replace("{number}", number)
                .replace("{columns}", columns)
                .replace("{table}", escape(table));

        return new GeneratedChangeset(table, number, changeset);
    }

    /**
     * Читает настройку output_mode из YAML-конфигурации.
     */
    static OutputMode readOutputMode() throws IOException {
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
    static boolean readCleanChangelogsOutput() throws IOException {
        return readBooleanSetting("clean_changelogs_output");
    }

    /**
     * Читает строковую настройку task_name из YAML-конфигурации.
     */
    static String readTaskName() throws IOException {
        return readSetting("task_name");
    }

    /**
     * Читает boolean-настройку generate_multiplle_files из YAML-конфигурации.
     */
    static boolean readGenerateMultipleFiles() throws IOException {
        return readBooleanSetting("generate_multiplle_files");
    }

    static boolean readBooleanSetting(String key) throws IOException {
        return Boolean.parseBoolean(readSetting(key));
    }

    static String readSetting(String key) throws IOException {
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

    /**
     * Удаляет всё содержимое директории, если она существует.
     */
    static void cleanDirectory(Path dir) throws IOException {
        if (!Files.exists(dir)) {
            return;
        }
        try (var stream = Files.walk(dir)) {
            List<Path> paths = stream.sorted((a, b) -> b.compareTo(a)).toList();
            for (Path path : paths) {
                if (!path.equals(dir)) {
                    Files.deleteIfExists(path);
                }
            }
        }
        System.out.println("Директория очищена: " + dir);
    }

    /**
     * Ищет файлы с расширением .csv в корне проекта.
     */
    static List<String> findCsvFiles() throws IOException {
        try (var stream = Files.list(Path.of("."))) {
            return stream
                    .filter(Files::isRegularFile)
                    .filter(p -> p.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".csv"))
                    .map(p -> p.getFileName().toString())
                    .sorted()
                    .toList();
        }
    }

    /**
     * Если файлов несколько, выводит их списком и предлагает выбрать по номеру.
     */
    static String selectCsvFile(List<String> csvFiles) {
        if (csvFiles.size() == 1) {
            return csvFiles.get(0);
        }

        System.out.println("Найдено несколько CSV файлов:");
        for (int i = 0; i < csvFiles.size(); i++) {
            System.out.printf("%d. %s%n", i + 1, csvFiles.get(i));
        }

        Scanner scanner = new Scanner(System.in);
        while (true) {
            System.out.print("Введите номер файла: ");
            if (!scanner.hasNext()) {
                return null;
            }
            String input = scanner.next();
            try {
                int choice = Integer.parseInt(input);
                if (choice >= 1 && choice <= csvFiles.size()) {
                    return csvFiles.get(choice - 1);
                }
            } catch (NumberFormatException ignored) {
            }
            System.out.println("Некорректный номер, попробуйте снова");
        }
    }

    /**
     * Читает номер changeset из файла счётчика и сохраняет обратно number + 1.
     */
    static String nextChangesetNumber(Path counterFile) throws IOException {
        long number = Long.parseLong(Files.readString(counterFile, StandardCharsets.UTF_8).trim());
        Files.writeString(counterFile, Long.toString(number + 1), StandardCharsets.UTF_8,
                StandardOpenOption.WRITE, StandardOpenOption.TRUNCATE_EXISTING);
        return String.format("%02d", number);
    }

    static String column(String name, String csvType, String notNull, boolean isIdentifier) {
        String type = csvType.replaceAll("\\s", "").toUpperCase(Locale.ROOT);
        String base = type;
        String mapped;
        String comment = null;
        switch (base) {
            case "STRING" -> mapped = "varchar.2000.type";
            case "INT" -> mapped = "integer.type";
            case "FLAG(BOOLEAN)" -> mapped = "boolean.type";
            case "DATE" -> mapped = "date.type";
            case "NUMBER" -> {
                mapped = "bigint.type";
                comment = "проверить BIGINT, в CSV: " + csvType;
            }
            default -> {
                mapped = "FIXME.type";
                comment = "неизвестный тип: " + csvType;
            }
        }
        if (base.equals("STRING") && !type.equals("STRING")) comment = "проверить длину, в CSV: " + csvType;

        StringBuilder sb = new StringBuilder();
        String pad = " ".repeat(12);
        if (comment != null) {
            sb.append(pad).append("<!-- FIXME: ").append(comment.replace("--", "- -")).append(" -->\n");
        }
        sb.append(pad).append("<column name=\"").append(escape(name))
                .append("\" type=\"${").append(mapped).append("}\"");
        if (notNull.equalsIgnoreCase("true")) {
            sb.append(">\n").append(pad);
            if (isIdentifier) {
                sb.append("    <constraints nullable=\"false\" primaryKey=\"true\" primaryKeyName=\"pk_{table}\"/>\n");
            } else {
                sb.append("    <constraints nullable=\"false\"/>\n");
            }
            sb.append(pad).append("</column>\n");
        } else {
            sb.append("/>\n");
        }
        return sb.toString();
    }

    static List<List<String>> parse(String text) {
        List<List<String>> rows = new ArrayList<>();
        List<String> row = new ArrayList<>();
        StringBuilder field = new StringBuilder();
        boolean quoted = false;
        String s = text + "\n";
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '"') {
                if (quoted && i + 1 < s.length() && s.charAt(i + 1) == '"') {
                    field.append('"');
                    i++;
                } else {
                    quoted = !quoted;
                }
            } else if (!quoted && (c == ';' || c == '\n')) {
                row.add(field.toString().trim());
                field.setLength(0);
                if (c == '\n') {
                    if (row.stream().anyMatch(v -> !v.isEmpty())) rows.add(row);
                    row = new ArrayList<>();
                }
            } else {
                field.append(c);
            }
        }
        if (quoted) throw new IllegalArgumentException("Незакрытая кавычка в CSV");
        return rows;
    }

    static String escape(String v) {
        return v.replace("&", "&amp;").replace("<", "&lt;").replace("\"", "&quot;");
    }
}
