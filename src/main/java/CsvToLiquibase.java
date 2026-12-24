import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

/** Запуск: java CsvToLiquibase.java table.csv table_name 01 [папка] */
public class CsvToLiquibase {

    public static void main(String[] args) throws IOException {
        if (args.length < 3) {
            System.err.println("Аргументы: <csv> <таблица> <номер> [папка]");
            System.exit(1);
        }
        String table = args[1];
        String number = args[2];
        Path dir = Path.of(args.length > 3 ? args[3] : "liquibase/src/main/resources");

        String text = Files.readString(Path.of(args[0]), StandardCharsets.UTF_8).replace("\uFEFF", "");
        List<List<String>> rows = parse(text);
        if (rows.isEmpty() || rows.get(0).size() < 3 || !rows.get(0).get(2).equalsIgnoreCase("NOT NULL")) {
            throw new IllegalArgumentException("Ожидается заголовок: Атрибут;DATATYPE;NOT NULL;...");
        }

        StringBuilder columns = new StringBuilder();
        for (List<String> row : rows.subList(1, rows.size())) {
            if (row.size() < 3) throw new IllegalArgumentException("Мало полей в строке: " + row);
            String name = row.get(0);
            if (name.equalsIgnoreCase("id")) continue; // id уже есть в шаблоне
            columns.append(column(name, row.get(1), row.get(2)));
        }

        String xml = """
                <?xml version="1.0" encoding="UTF-8"?>
                <databaseChangeLog
                        xmlns="http://www.liquibase.org/xml/ns/dbchangelog"
                        xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
                        xsi:schemaLocation="http://www.liquibase.org/xml/ns/dbchangelog
                        http://www.liquibase.org/xml/ns/dbchangelog/dbchangelog-latest.xsd">

                    <!-- {table} -->
                    <changeSet id="GROUPRECEPTI-2.{number}" author="ktelabs">
                        <validCheckSum>1:any</validCheckSum>

                        <preConditions onFail="MARK_RAN">
                            <not>
                                <tableExists tableName="{table}"/>
                            </not>
                        </preConditions>

                        <createTable tableName="{table}">
                            <column name="id" type="${bigint.type}">
                                <constraints nullable="false" primaryKey="true" primaryKeyName="{table}_PK"/>
                            </column>
                {columns}        </createTable>

                        <rollback>
                            <dropTable tableName="{table}"/>
                        </rollback>
                    </changeSet>
                </databaseChangeLog>
                """
                .replace("{table}", escape(table))
                .replace("{number}", number)
                .replace("{columns}", columns);

        Files.createDirectories(dir);
        Path out = dir.resolve(table + ".xml");
        Files.writeString(out, xml, StandardOpenOption.CREATE_NEW); // не перезаписывает файл
        System.out.println("Создан " + out);
    }

    static String column(String name, String csvType, String notNull) {
        String type = csvType.replaceAll("\\s", "").toUpperCase(Locale.ROOT);
        String base = type.replaceAll("\\(.*", "");
        String mapped;
        String comment = null;
        switch (base) {
            case "STRING" -> mapped = "varchar.2000.type";
            case "INT" -> mapped = "integer.type";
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
            sb.append(">\n").append(pad).append("    <constraints nullable=\"false\"/>\n")
              .append(pad).append("</column>\n");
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
