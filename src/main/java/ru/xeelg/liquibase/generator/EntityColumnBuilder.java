package ru.xeelg.liquibase.generator;

import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.stereotype.Component;
import ru.xeelg.liquibase.generator.model.CsvColumnType;
import ru.xeelg.liquibase.generator.model.EntityColumn;
import ru.xeelg.liquibase.generator.model.ForeignKey;
import ru.xeelg.liquibase.generator.model.JavaDataType;
import ru.xeelg.liquibase.generator.model.mapper.JavaTypeMapper;
import ru.xeelg.liquibase.generator.utils.ForeignKeyParser;

import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;

/**
 * Строит одно Java-поле JPA-сущности по данным из CSV.
 */
@Component
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class EntityColumnBuilder {

    private static final String IMPORT_ID = "jakarta.persistence.Id";
    private static final String IMPORT_COLUMN = "jakarta.persistence.Column";
    private static final String IMPORT_MANY_TO_ONE = "jakarta.persistence.ManyToOne";
    private static final String IMPORT_FETCH_TYPE = "jakarta.persistence.FetchType";
    private static final String IMPORT_JOIN_COLUMN = "jakarta.persistence.JoinColumn";
    private static final String IMPORT_GENERATED_VALUE = "jakarta.persistence.GeneratedValue";
    private static final String IMPORT_GENERATION_TYPE = "jakarta.persistence.GenerationType";
    private static final String IMPORT_LOCAL_DATE = "java.time.LocalDate";
    private static final String IMPORT_LOCAL_DATE_TIME = "java.time.LocalDateTime";

    JavaTypeMapper javaTypeMapper;
    ColumnClassifier columnClassifier;

    /**
     * Генерирует текст одного Java-поля с аннотациями.
     *
     * @param csvColumnName имя колонки из CSV
     * @param csvDataType   тип из CSV
     * @param csvNotNull    значение обязательности из CSV
     * @return модель поля с готовым текстом и импортами
     */
    public EntityColumn build(String csvColumnName, String csvDataType, String csvNotNull) {
        JavaDataType javaType = javaTypeMapper.map(csvDataType);
        CsvColumnType columnType = columnClassifier.defineColumnType(csvColumnName, csvDataType);
        boolean nullable = columnClassifier.defineNullable(csvNotNull);
        String fieldName = toFieldName(csvColumnName);
        Set<String> imports = new LinkedHashSet<>();

        StringBuilder fieldBuilder = new StringBuilder();
        if (javaType.getComment() != null) {
            fieldBuilder.append("    // FIXME ").append(javaType.getComment()).append('\n');
        }

        String fieldType = javaType.getJavaType();
        if (CsvColumnType.PK.equals(columnType)) {
            fieldBuilder.append("    @Id\n");
            fieldBuilder.append("    @GeneratedValue(strategy = GenerationType.IDENTITY)\n");
            fieldBuilder.append("    @Column(name = \"").append(csvColumnName).append("\", nullable = false)\n");
            imports.add(IMPORT_ID);
            imports.add(IMPORT_GENERATED_VALUE);
            imports.add(IMPORT_GENERATION_TYPE);
            imports.add(IMPORT_COLUMN);
        } else if (CsvColumnType.FK.equals(columnType)) {
            ForeignKey reference = ForeignKeyParser.parse(csvDataType);
            if (reference != null) {
                // Ссылка на связанную сущность: тип поля — имя связанного класса.
                fieldType = toClassName(reference.getReferencedTableName());
                fieldBuilder.append("    @ManyToOne(fetch = FetchType.LAZY)\n");
                fieldBuilder.append("    @JoinColumn(name = \"").append(csvColumnName).append("\"")
                        .append(nullable ? "" : ", nullable = false")
                        .append(")\n");
                imports.add(IMPORT_MANY_TO_ONE);
                imports.add(IMPORT_FETCH_TYPE);
                imports.add(IMPORT_JOIN_COLUMN);
            } else {
                fieldBuilder.append("    @Column(name = \"").append(csvColumnName).append("\"")
                        .append(nullable ? "" : ", nullable = false")
                        .append(")\n");
                imports.add(IMPORT_COLUMN);
            }
        } else {
            if (nullable) {
                fieldBuilder.append("    @Column(name = \"").append(csvColumnName).append("\")\n");
            } else {
                // Not null в CSV — используем примитив вместо типа-обёртки (кроме id).
                fieldType = toPrimitive(fieldType);
                fieldBuilder.append("    @Column(name = \"").append(csvColumnName).append("\", nullable = false)\n");
            }
            imports.add(IMPORT_COLUMN);
        }

        switch (fieldType) {
            case "LocalDate" -> imports.add(IMPORT_LOCAL_DATE);
            case "LocalDateTime" -> imports.add(IMPORT_LOCAL_DATE_TIME);
            default -> {
            }
        }

        fieldBuilder.append("    private ").append(fieldType).append(' ').append(fieldName).append(";\n");

        return new EntityColumn(fieldName, fieldType, nullable, columnType, fieldBuilder.toString(), imports);
    }

    /**
     * Тип-обёртка → примитив для not null полей (кроме id).
     */
    private static String toPrimitive(String javaType) {
        return switch (javaType) {
            case "Integer" -> "int";
            case "Long" -> "long";
            case "Boolean" -> "boolean";
            default -> javaType;
        };
    }

    /**
     * Имя колонки из CSV → имя Java-поля в camelCase.
     */
    static String toFieldName(String csvColumnName) {
        String[] parts = csvColumnName.trim().toLowerCase(Locale.ROOT).split("[^\\p{L}\\p{N}]+");
        StringBuilder result = new StringBuilder();
        for (String part : parts) {
            if (part.isEmpty()) {
                continue;
            }
            if (!result.isEmpty()) {
                result.append(Character.toUpperCase(part.charAt(0)));
            } else {
                result.append(part.charAt(0));
            }
            result.append(part.substring(1));
        }
        String fieldName = result.toString();
        if (fieldName.isEmpty()) {
            return "field";
        }
        if (Character.isDigit(fieldName.charAt(0))) {
            return "_" + fieldName;
        }
        return fieldName;
    }

    /**
     * Имя таблицы из CSV → имя Java-класса в PascalCase.
     */
    static String toClassName(String tableName) {
        String[] parts = tableName.trim().toLowerCase(Locale.ROOT).split("[^\\p{L}\\p{N}]+");
        StringBuilder result = new StringBuilder();
        for (String part : parts) {
            if (part.isEmpty()) {
                continue;
            }
            result.append(Character.toUpperCase(part.charAt(0))).append(part.substring(1));
        }
        String className = result.toString();
        if (className.isEmpty()) {
            return "Entity";
        }
        if (Character.isDigit(className.charAt(0))) {
            return "_" + className;
        }
        return className;
    }
}
