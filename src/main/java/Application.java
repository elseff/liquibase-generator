import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.*;

public class Application {

    private static final Path COUNTER_FILE = Path.of("src/main/resources/changeset-counter.txt");
    private static final TypeMapper TYPE_MAPPER = new TypeMapper();

    public static final Set<String> COLUMN_NAME_MAPPINGS = Set.of("параметр", "имяатрибутавбд", "атрибут");
    public static final Set<String> DATATYPE_MAPPINGS = Set.of("datatype", "типданных", "тип");
    public static final Set<String> NOT_NULL_MAPPINGS = Set.of("об.", "обязательность", "notnull", "об");

    public static void main(String[] args) throws IOException {

        String inputDirectoryOption = AppOptions.readOption("input_directory");
        exitOnFail(inputDirectoryOption == null || inputDirectoryOption.isEmpty(), "please enter valid input directory");
        String outputDirectoryOption = AppOptions.readOption("output_directory");
        exitOnFail(outputDirectoryOption == null || outputDirectoryOption.isEmpty(), "please enter valid output directory");
        Path inputDirectory = Path.of(inputDirectoryOption);
        Path outputDirectory = Path.of(outputDirectoryOption);

        if (AppOptions.isCleanOutputDirectory()) {
            cleanDirectory(outputDirectory);
        }
        boolean resetChangesetCounter = AppOptions.isResetChangesetCounter();
        if (resetChangesetCounter) {
            resetChangesetCounter(COUNTER_FILE);
        }
        OutputMode outputMode = AppOptions.getOutputMode();
        exitOnFail(outputMode == null, "please enter valid output mode");
        String taskName = AppOptions.getTaskName();
        exitOnFail(taskName == null || taskName.isEmpty(), "please enter valid task name");

        List<String> csvFiles = findCsvFiles(inputDirectory);
        if (csvFiles.isEmpty()) {
            System.out.println("there is no files to process");
            return;
        }

        List<String> selectedFiles;
        if (AppOptions.isGenerateMultipleFiles()) {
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
            changesets.add(buildChangeset(inputDirectory, csvFile, taskName));
        }

        Files.createDirectories(outputDirectory);
        if (outputMode == OutputMode.ONE_FILE) {
            StringBuilder body = new StringBuilder();
            for (GeneratedChangeset cs : changesets) {
                body.append(cs.xml()).append('\n');
            }
            String xml = Templates.CHANGELOG_XML_TEMPLATE.replace("{changesets}", body.toString());
            Path out = outputDirectory.resolve("changelog.xml");
            Files.writeString(out, xml, StandardOpenOption.CREATE_NEW); // не перезаписывает файл
            System.out.println("Создан " + out);
        } else {
            for (GeneratedChangeset cs : changesets) {
                Path out = outputDirectory.resolve("%s_%s.xml".formatted(cs.table(), cs.number()));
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
    static GeneratedChangeset buildChangeset(Path directory, String csvFile, String taskName) throws IOException {
        String table = csvFile.split("\\.")[0];
        if (table == null || table.isEmpty()) {
            System.err.println("Please enter a valid table name");
            System.exit(1);
        }
        boolean isSplitCsvFileNameBySpace = AppOptions.isSplitCsvFilenameBySpace();
        if (isSplitCsvFileNameBySpace) {
            String[] splitParts = table.split(" ");
            table = splitParts[splitParts.length - 1].replaceAll("[()]", "");
        }
        boolean isResultTableLowerCase = AppOptions.isResultTableLowerCase();
        if (isResultTableLowerCase) {
            table = table.toLowerCase();
        }
        String number = nextChangesetNumber(COUNTER_FILE);

        String text = Files.readString(directory.resolve(csvFile), StandardCharsets.UTF_8).replace("\uFEFF", "");
        List<List<String>> rows = parse(text);
        if (rows == null || rows.isEmpty()) {
            throw new IllegalArgumentException("пустые rows");
        }
        List<String> header = rows.get(0);
        int nameIndex = -1;
        int dataTypeIndex = -1;
        int notNullColumnIndex = -1;
        for (int i = 0; i < header.size(); i++) {
            String columnName = header.get(i).toLowerCase().replace(" ", "");
            if (COLUMN_NAME_MAPPINGS.contains(columnName)) {
                nameIndex = i;
            } else if (DATATYPE_MAPPINGS.contains(columnName)) {
                dataTypeIndex = i;
            } else if (NOT_NULL_MAPPINGS.contains(columnName)) {
                notNullColumnIndex = i;
            }
        }
        List<Integer> columnNames = Arrays.asList(nameIndex, dataTypeIndex, notNullColumnIndex);
        exitOnFail(columnNames.contains(-1), String.format("не удалось определить колонку %s in file %s", Arrays.toString(columnNames.toArray()), csvFile));

        StringBuilder columns = new StringBuilder();
        for (List<String> row : rows.subList(1, rows.size())) {
            if (row.size() < 3) throw new IllegalArgumentException("Мало полей в строке: " + row);
            String name = row.get(nameIndex);
            boolean isIdentifier = name.equalsIgnoreCase("id") || name.equalsIgnoreCase("global_id");
            String dataType = row.get(dataTypeIndex);
            String notNull = row.get(notNullColumnIndex);
            columns.append(column(name, dataType, notNull, isIdentifier));
        }

        String changeset = Templates.CREATE_TABLE_XML_TEMPLATE
                .replace("{taskName}", escape(taskName))
                .replace("{number}", number)
                .replace("{columns}", columns)
                .replace("{table}", escape(table));

        return new GeneratedChangeset(table, number, changeset);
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
     * Ищет файлы с расширением .csv
     */
    static List<String> findCsvFiles(Path directory) throws IOException {
        try (var stream = Files.list(directory)) {
            return stream
                    .filter(Files::isRegularFile)
                    .filter(p -> p.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".csv"))
                    .map(p -> p.getFileName().toString())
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

    static void resetChangesetCounter(Path counterFile) throws IOException {
        Files.writeString(counterFile, "1", StandardCharsets.UTF_8,
                StandardOpenOption.WRITE, StandardOpenOption.TRUNCATE_EXISTING);
    }

    static String column(String name, String csvDataType, String notNull, boolean isIdentifier) {
        TypeMapper.MappedType mappedDataType = TYPE_MAPPER.map(csvDataType);

        StringBuilder sb = new StringBuilder();
        String pad = Templates.pad8;
        if (mappedDataType.comment() != null) {
            sb.append(pad).append(Templates.FIXME_COMMENT_XML_TEMPLATE.replace("{comment}", mappedDataType.comment()));
        }
        sb.append(pad).append("<column name=\"").append(escape(name))
                .append("\" type=\"${").append(mappedDataType.placeholder()).append("}\"");
        if (notNull.equalsIgnoreCase("true") || notNull.equalsIgnoreCase("да")) {
            sb.append(">\n").append(pad);
            if (isIdentifier) {
                sb.append(Templates.pad4).append("<constraints nullable=\"false\" primaryKey=\"true\" primaryKeyName=\"pk_{table}\"/>\n");
            } else {
                sb.append(Templates.pad4).append("<constraints nullable=\"false\"/>\n");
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

    private static void exitOnFail(boolean condition, String message) {
        if (condition) {
            System.err.println(message);
            System.exit(1);
        }
    }
}
