package ru.xeelg.liquibase.generator;

import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import ru.xeelg.liquibase.generator.utils.CsvUtils;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Set;

/**
 * Чтение CSV-спецификации таблицы: имя таблицы, строки и индексы колонок заголовка.
 */
@Component
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class CsvTableParser {

    private static final Set<String> COLUMN_NAME_MAPPINGS = Set.of("параметр", "имяатрибутавбд", "атрибут");
    private static final Set<String> DATATYPE_MAPPINGS = Set.of("datatype", "типданных", "тип");
    private static final Set<String> NOT_NULL_MAPPINGS = Set.of("об.", "обязательность", "notnull", "об");

    AppOptions appOptions;
    CsvUtils csvUtils;

    /**
     * Данные одной CSV-спецификации таблицы.
     *
     * @param table             имя таблицы (с учётом настроек из конфига)
     * @param displayName       отображаемое имя из первой части имени файла (до скобок)
     * @param rows              строки данных без заголовка
     * @param nameIndex         индекс колонки имени
     * @param dataTypeIndex     индекс колонки типа данных
     * @param notNullColumnIndex индекс колонки обязательности
     */
    public record TableData(String table,
                            String displayName,
                            List<List<String>> rows,
                            int nameIndex,
                            int dataTypeIndex,
                            int notNullColumnIndex) {
    }

    /**
     * Читает CSV-файл и определяет имя таблицы, строки данных и индексы колонок.
     */
    public TableData read(Path directory, String csvFile) throws IOException {
        String table = csvFile.split("\\.")[0];
        if (!StringUtils.hasText(table)) {
            System.err.println("Please enter a valid table name");
            System.exit(1);
        }
        // Отображаемое имя — первая часть имени файла до скобок, например «Пользователь».
        String displayName = table.replaceAll("\\(.*", "").trim();
        if (!StringUtils.hasText(displayName)) {
            displayName = table;
        }
        if (appOptions.isSplitCsvFilenameBySpace()) {
            String[] splitParts = table.split(" ");
            table = splitParts[splitParts.length - 1].replaceAll("[()]", "");
        }
        if (appOptions.isResultTableLowerCase()) {
            table = table.toLowerCase();
        }

        String text = Files.readString(directory.resolve(csvFile), StandardCharsets.UTF_8).replace("\uFEFF", "");
        List<List<String>> rows = csvUtils.parse(text);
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
        Application.exitOnFail(Arrays.asList(nameIndex, dataTypeIndex, notNullColumnIndex).contains(-1),
                String.format("не удалось определить колонки in file %s", csvFile));

        return new TableData(table, displayName, rows.subList(1, rows.size()), nameIndex, dataTypeIndex, notNullColumnIndex);
    }
}
