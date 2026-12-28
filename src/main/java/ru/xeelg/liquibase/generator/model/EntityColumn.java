package ru.xeelg.liquibase.generator.model;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.experimental.FieldDefaults;

import java.util.Set;

/**
 * Одно поле Java-сущности (JPA-класса), построенное по строке CSV.
 */
@Getter
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class EntityColumn {
    /** Имя Java-поля (camelCase). */
    String fieldName;
    /** Java-тип поля. */
    String javaType;
    /** Признак nullable. */
    boolean nullable;
    /** Тип колонки по CSV (PK/FK/REGULAR). */
    CsvColumnType type;
    /** Готовый текст поля с аннотациями. */
    String fieldText;
    /** Импорты, необходимые для данного поля. */
    Set<String> imports;
}
