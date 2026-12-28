package ru.xeelg.liquibase.generator.model;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.experimental.FieldDefaults;

/**
 * Сгенерированный Java-класс JPA-репозитория для сущности.
 */
@Getter
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class Repository {
    /** Имя класса репозитория (PascalCase). */
    String className;
    /** Полный текст .java-файла. */
    String code;
}
