package ru.xeelg.liquibase.generator.model;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.experimental.FieldDefaults;

/**
 * Результат маппинга типа из CSV в плейсхолдер Liquibase.
 */
@Getter
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public final class XmlDataType {

    /** Плейсхолдер типа, подставляется в {@code ${...}}. */
    String placeholder;
    /** FIXME-комментарий или {@code null}. */
    String comment;
}