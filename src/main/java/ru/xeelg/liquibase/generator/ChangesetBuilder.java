package ru.xeelg.liquibase.generator;

import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.stereotype.Component;
import ru.xeelg.liquibase.generator.model.*;
import ru.xeelg.liquibase.generator.utils.ForeignKeyParser;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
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

    ChangesetCounter counter;
    XmlColumnBuilder columnBuilder;
    CsvTableParser csvTableParser;
    ChangesetCollector changesetCollector;

    /**
     * Генерирует changeset для одного CSV-файла.
     */
    public Changeset buildCreateTable(Path directory, String csvFile, String taskName) throws IOException {
        CsvTableParser.TableData tableData = csvTableParser.read(directory, csvFile);
        String table = tableData.table();
        String number = counter.next();

        List<XmlColumn> xmlColumns = new ArrayList<>();
        List<ForeignKeyColumn> foreignKeyColumns = new ArrayList<>();
        for (List<String> row : tableData.rows()) {
            if (row.size() < 3) throw new IllegalArgumentException("Мало полей в строке: " + row);
            String name = row.get(tableData.nameIndex());
            String dataType = row.get(tableData.dataTypeIndex());
            String notNull = row.get(tableData.notNullColumnIndex());
            XmlColumn column = columnBuilder.build(table, name, dataType, notNull);
            xmlColumns.add(column);
            if (FK.equals(column.getType())) {
                ForeignKey reference = ForeignKeyParser.parse(dataType);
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
                .replace("{tableName}", table)
                .replace("{columns}", resultColumnsStr);
        String rollback = Templates.ROLLBACK_TEMPLATE.replace("{rollbackAction}",
                Templates.DROP_TABLE_ROLLBACK_ACTION_TEMPLATE
                        .replace("{tableName}", table)
                        .stripTrailing());
        String resultXml = Templates.XML_CHANGESET_TEMPLATE
                .replace("{tableName}", table)
                .replace("{taskName}", taskName)
                .replace("{preConditions}", preConditions.stripTrailing())
                .replace("{actions}", actions.stripTrailing())
                .replace("{rollback}", rollback.stripTrailing());

        String id = "%s.%s".formatted(taskName, number);

        Changeset createTable = new Changeset(ChangesetType.CREATE_TABLE, id, table, number, resultXml);
        changesetCollector.add(createTable);

        for (ForeignKeyColumn foreignKeyColumn : foreignKeyColumns) {
            changesetCollector.add(buildForeignKeyChangeset(table, foreignKeyColumn, taskName, id));
        }

        return createTable;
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
                .replace("{tableName}", comment)
                .replace("{taskName}", taskName)
                .replace("{preConditions}", preConditions.stripTrailing())
                .replace("{actions}", actions.stripTrailing())
                .replace("{rollback}", rollback.stripTrailing());
        return new Changeset(ADD_FOREIGN_KEY, id, tableName, number, xml);
    }

    /**
     * FK-колонка вместе с разобранной ссылкой на родительскую таблицу.
     */
    private record ForeignKeyColumn(XmlColumn column, ForeignKey reference) {
    }
}