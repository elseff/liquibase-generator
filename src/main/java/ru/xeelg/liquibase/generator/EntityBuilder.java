package ru.xeelg.liquibase.generator;

import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.stereotype.Component;
import ru.xeelg.liquibase.generator.model.Entity;
import ru.xeelg.liquibase.generator.model.EntityColumn;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

/**
 * Строит Java-класс JPA-сущности по CSV-файлу.
 */
@Component
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class EntityBuilder {

    private static final String IMPORT_ENTITY = "jakarta.persistence.Entity";
    private static final String IMPORT_TABLE = "jakarta.persistence.Table";

    CsvTableParser csvTableParser;
    EntityColumnBuilder columnBuilder;

    /**
     * Генерирует Java-класс для одного CSV-файла.
     *
     * @param directory   каталог с CSV-файлами
     * @param csvFile     имя CSV-файла
     * @param packageName пакет для генерируемого класса
     * @return модель сгенерированной сущности
     */
    public Entity build(Path directory, String csvFile, String packageName) throws IOException {
        CsvTableParser.TableData tableData = csvTableParser.read(directory, csvFile);
        String table = tableData.table();
        String displayName = tableData.displayName();
        String className = EntityColumnBuilder.toClassName(table);

        Set<String> imports = new TreeSet<>();
        imports.add(IMPORT_ENTITY);
        imports.add(IMPORT_TABLE);

        List<EntityColumn> columns = new ArrayList<>();
        for (List<String> row : tableData.rows()) {
            if (row.size() < 3) throw new IllegalArgumentException("Мало полей в строке: " + row);
            EntityColumn column = columnBuilder.build(
                    row.get(tableData.nameIndex()),
                    row.get(tableData.dataTypeIndex()),
                    row.get(tableData.notNullColumnIndex()));
            columns.add(column);
            imports.addAll(column.getImports());
        }

        String importsStr = imports.stream()
                .map(importName -> "import " + importName + ";")
                .collect(Collectors.joining("\n"));
        String columnsStr = columns.stream()
                .map(EntityColumn::getFieldText)
                .collect(Collectors.joining("\n"));
        String accessorsStr = columns.stream()
                .map(EntityBuilder::buildAccessors)
                .collect(Collectors.joining("\n\n"));

        String code = Templates.ENTITY_CLASS_TEMPLATE
                .replace("{packageName}", packageName)
                .replace("{imports}", importsStr)
                .replace("{tableName}", table)
                .replace("{displayName}", displayName)
                .replace("{className}", className)
                .replace("{columns}", columnsStr.stripTrailing())
                .replace("{accessors}", accessorsStr.stripTrailing());

        return new Entity(className, table, code);
    }

    /**
     * Строит getter и setter для поля сущности.
     * Для примитивного boolean getter начинается с is, иначе с get.
     */
    private static String buildAccessors(EntityColumn column) {
        String fieldName = column.getFieldName();
        String javaType = column.getJavaType();
        String propertyName = Character.toUpperCase(fieldName.charAt(0)) + fieldName.substring(1);
        String getterPrefix = "boolean".equals(javaType) ? "is" : "get";
        return Templates.ENTITY_ACCESSORS_TEMPLATE
                .replace("{type}", javaType)
                .replace("{getterPrefix}", getterPrefix)
                .replace("{propertyName}", propertyName)
                .replace("{fieldName}", fieldName)
                .stripTrailing();
    }
}
