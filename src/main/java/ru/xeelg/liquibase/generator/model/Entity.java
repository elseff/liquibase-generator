package ru.xeelg.liquibase.generator.model;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.experimental.FieldDefaults;

/**
 * Сгенерированный Java-класс JPA-сущности по CSV-спецификации таблицы.
 */
@Getter
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class Entity {
    /** Имя класса (PascalCase). */
    String className;
    /** Имя таблицы. */
    String tableName;
    /** Полный текст .java-файла. */
    String code;
}
