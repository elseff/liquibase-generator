package ru.xeelg.liquibase.generator.model;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.experimental.FieldDefaults;

/**
 * Результат маппинга типа из CSV в Java-тип.
 */
@Getter
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public final class JavaDataType {

    /** Java-тип, например {@code String} или {@code Long}. */
    String javaType;
    /** FIXME-комментарий или {@code null}. */
    String comment;
}
