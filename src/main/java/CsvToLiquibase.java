import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class CsvToLiquibase {

    private static final Path COUNTER_FILE = Path.of("src/main/resources/changeset-counter.txt");

    public static void main(String[] args) throws IOException {
        String csvFile = findCsvFile();
        if (csvFile == null || csvFile.isEmpty()) {
            System.out.println("please enter valid csv file name");
            System.exit(1);
        }
        //System.out.println("Enter the task name");
//        String taskName = scanner.next();
        String taskName = "GROUPRECEPTI-2";
        if (taskName == null || taskName.isEmpty()) {
            System.out.println("please enter valid task name");
            System.exit(1);
        }
        System.out.printf("Task name is %s\n", taskName);
        String table = csvFile.split("\\.")[0];
        if (table == null || table.isEmpty()) {
            System.err.println("Please enter a valid table name");
            System.exit(1);
        }
        System.out.printf("table name is %s\n", table);
        String number = nextChangesetNumber(COUNTER_FILE);
        System.out.printf("changeset number is %s\n", number);
        Path dir = Path.of(args.length > 3 ? args[3] : ".");

        String text = Files.readString(Path.of(csvFile), StandardCharsets.UTF_8).replace("\uFEFF", "");
        List<List<String>> rows = parse(text);
        if (rows.isEmpty() || rows.get(0).size() < 3 || !rows.get(0).get(2).equalsIgnoreCase("NOT NULL")) {
            throw new IllegalArgumentException("Ожидается заголовок: Атрибут;DATATYPE;NOT NULL;...");
        }

        StringBuilder columns = new StringBuilder();
        for (List<String> row : rows.subList(1, rows.size())) {
            if (row.size() < 3) throw new IllegalArgumentException("Мало полей в строке: " + row);
            String name = row.get(0);
            //if (name.equalsIgnoreCase("id")) continue; // id уже есть в шаблоне
            boolean isId = name.equalsIgnoreCase("id") || name.equalsIgnoreCase("global_id");
            columns.append(column(name, row.get(1), row.get(2), isId));
        }

        String xml = """
                <?xml version="1.0" encoding="UTF-8"?>
                <databaseChangeLog
                        xmlns="http://www.liquibase.org/xml/ns/dbchangelog"
                        xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
                        xsi:schemaLocation="http://www.liquibase.org/xml/ns/dbchangelog http://www.liquibase.org/xml/ns/dbchangelog/dbchangelog-3.8.xsd">
                
                    <!-- {table} -->
                    <changeSet id="{taskName}.{number}" author="ktelabs">
                        <validCheckSum>1:any</validCheckSum>
                
                        <preConditions onFail="MARK_RAN">
                            <not>
                                <tableExists tableName="{table}"/>
                            </not>
                        </preConditions>
                
                        <createTable tableName="{table}">
                {columns}        </createTable>
                
                        <rollback>
                            <dropTable tableName="{table}"/>
                        </rollback>
                    </changeSet>
                </databaseChangeLog>
                """
                .replace("{taskName}", escape(taskName))
                .replace("{table}", escape(table))
                .replace("{number}", number)
                .replace("{columns}", columns);

        Files.createDirectories(dir);
        Path out = dir.resolve(table + ".xml");
        Files.writeString(out, xml, StandardOpenOption.CREATE_NEW); // не перезаписывает файл
        System.out.println("Создан " + out);
    }

    /**
     * Ищет первый файл с расширением .csv в корне проекта.
     */
    static String findCsvFile() throws IOException {
        try (var stream = Files.list(Path.of("."))) {
            return stream
                    .filter(Files::isRegularFile)
                    .filter(p -> p.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".csv"))
                    .map(p -> p.getFileName().toString())
                    .findFirst()
                    .orElse(null);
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

    static String column(String name, String csvType, String notNull, boolean isId) {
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
            if (isId) {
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
