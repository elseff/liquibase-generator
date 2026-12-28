package ru.xeelg.liquibase.generator;

import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import ru.xeelg.liquibase.generator.model.Changeset;
import ru.xeelg.liquibase.generator.model.ChangesetType;
import ru.xeelg.liquibase.generator.model.ForeignKey;
import ru.xeelg.liquibase.generator.model.PreConditionElement;
import ru.xeelg.liquibase.generator.model.XmlColumn;
import ru.xeelg.liquibase.generator.utils.CsvUtils;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import static ru.xeelg.liquibase.generator.model.ChangesetType.ADD_FOREIGN_KEY;
import static ru.xeelg.liquibase.generator.model.CsvColumnType.FK;

/**
 * Строит changeset'ы по CSV-файлам.
 */
@Component
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class ChangesetBuilder {

    private static final Set<String> COLUMN_NAME_MAPPINGS = Set.of("параметр", "имяатрибутавбд", "атрибут");
    private static final Set<String> DATATYPE_MAPPINGS = Set.of("datatype", "типданных", "тип");
    private static final Set<String> NOT_NULL_MAPPINGS = Set.of("об.", "обязательность", "notnull", "об");

    /**
     * Ссылка на таблицу и колонку из CSV-типа вида {@code FK(table.column)}.
     */
    private static final Pattern FOREIGN_KEY_PATTERN =
            Pattern.compile("(?i)\\bFK\\s*\\(\\s*([\\w$]+)\\s*\\.\\s*([\\w$]+)\\s*\\)");

    AppOptions appOptions;
    ChangesetCounter counter;
    XmlColumnBuilder columnBuilder;
    CsvUtils csvUtils;
    ChangesetCollector changesetCollector;

    /**
     * Генерирует changeset для одного CSV-файла.
     */
    public Changeset buildCreateTable(Path directory, String csvFile, String taskName) throws IOException {
        String table = csvFile.split("\\.")[0];
        if (!StringUtils.hasText(table)) {
            System.err.println("Please enter a valid table name");
            System.exit(1);
        }
        boolean isSplitCsvFileNameBySpace = appOptions.isSplitCsvFilenameBySpace();
        if (isSplitCsvFileNameBySpace) {
            String[] splitParts = table.split(" ");
            table = splitParts[splitParts.length - 1].replaceAll("[()]", "");
        }
        boolean isResultTableLowerCase = appOptions.isResultTableLowerCase();
        if (isResultTableLowerCase) {
            table = table.toLowerCase();
        }
        String number = counter.next();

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

        List<XmlColumn> xmlColumns = new ArrayList<>();
        List<ForeignKeyColumn> foreignKeyColumns = new ArrayList<>();
        for (List<String> row : rows.subList(1, rows.size())) {
            if (row.size() < 3) throw new IllegalArgumentException("Мало полей в строке: " + row);
            String name = row.get(nameIndex);
            String dataType = row.get(dataTypeIndex);
            String notNull = row.get(notNullColumnIndex);
            XmlColumn column = columnBuilder.build(table, name, dataType, notNull);
            xmlColumns.add(column);
            if (FK.equals(column.getType())) {
                ForeignKey reference = parseForeignKey(dataType);
                if (reference == null) {
                    System.err.printf("Не удалось разобрать FK для %s.%s: %s%n", table, name, dataType);
                } else {
                    foreignKeyColumns.add(new ForeignKeyColumn(column, reference));
                }
            }
        }
        String resultColumnsStr = xmlColumns.stream()
                .map(XmlColumn::getXmlText)
                .collect(Collectors.joining());

        String preConditions = new XmlPreConditions(List.of(PreConditionElement.tableNotExists(table))).toXml();
        String actions = Templates.XML_CREATE_TABLE_ACTION_TEMPLATE
                .replace("{table}", table)
                .replace("{columns}", resultColumnsStr);
        String rollback = Templates.ROLLBACK_TEMPLATE.replace("{rollbackAction}",
                Templates.DROP_TABLE_ROLLBACK_ACTION_TEMPLATE
                        .replace("{table}", table)
                        .stripTrailing());
        String resultXml = Templates.XML_CHANGESET_TEMPLATE
                .replace("{table}", table)
                .replace("{taskName}", taskName)
                .replace("{number}", number)
                .replace("{preConditions}", preConditions.stripTrailing())
                .replace("{actions}", actions.stripTrailing())
                .replace("{rollback}", rollback.stripTrailing());

        String id = "%s.%s".formatted(taskName, number);

        Changeset createTable = new Changeset(ChangesetType.CREATE_TABLE, id, table, number, resultXml, null);
        changesetCollector.add(createTable);

        for (ForeignKeyColumn foreignKeyColumn : foreignKeyColumns) {
            changesetCollector.add(buildForeignKeyChangeset(table, foreignKeyColumn, taskName, id));
        }

        return createTable;
    }

    /**
     * Достаёт ссылку на таблицу и колонку из CSV-типа вида {@code FK(table.column)}.
     */
    private ForeignKey parseForeignKey(String csvDataType) {
        if (csvDataType == null) {
            return null;
        }
        Matcher matcher = FOREIGN_KEY_PATTERN.matcher(csvDataType);
        if (!matcher.find()) {
            return null;
        }
        return new ForeignKey(matcher.group(1), matcher.group(2));
    }

    /**
     * Строит changeset с {@code addForeignKeyConstraint} для одной FK-колонки.
     */
    private Changeset buildForeignKeyChangeset(String tableName,
                                               ForeignKeyColumn foreignKeyColumn,
                                               String taskName,
                                               String createTableId) throws IOException {
        String number = counter.next();
        String id = "%s.%s".formatted(taskName, number);
        String columnName = foreignKeyColumn.column().getName();
        String constraintName = "fk_%s_%s".formatted(tableName, columnName);
        String referencedTableName = foreignKeyColumn.reference().getReferencedTableName();
        String referencedColumnName = foreignKeyColumn.reference().getReferencedColumnName();
        String comment = "%s.%s -> %s.%s".formatted(tableName, columnName, referencedTableName, referencedColumnName);
        String preConditions = new XmlPreConditions(
                List.of(PreConditionElement.tableExists(tableName),
                        PreConditionElement.tableExists(referencedTableName)),
                XmlPreConditions.Logic.AND).toXml();
        String actions = Templates.ADD_FOREIGN_KEY_ACTION_TEMPLATE
                .replace("{constraintName}", constraintName)
                .replace("{tableName}", tableName)
                .replace("{columnName}", columnName)
                .replace("{referencedTableName}", referencedTableName)
                .replace("{referencedColumnName}", referencedColumnName);
        String rollback = Templates.ROLLBACK_TEMPLATE.replace("{rollbackAction}",
                Templates.DROP_FOREIGN_KEY_ROLLBACK_ACTION_TEMPLATE
                        .replace("{tableName}", tableName)
                        .replace("{constraintName}", constraintName)
                        .stripTrailing());
        String xml = Templates.XML_CHANGESET_TEMPLATE
                .replace("{table}", comment)
                .replace("{taskName}", taskName)
                .replace("{number}", number)
                .replace("{preConditions}", preConditions.stripTrailing())
                .replace("{actions}", actions.stripTrailing())
                .replace("{rollback}", rollback.stripTrailing());
        return new Changeset(ADD_FOREIGN_KEY, id, tableName, number, xml, Set.of(createTableId));
    }

    /**
     * FK-колонка вместе с разобранной ссылкой на родительскую таблицу.
     */
    private record ForeignKeyColumn(XmlColumn column, ForeignKey reference) {
    }
}