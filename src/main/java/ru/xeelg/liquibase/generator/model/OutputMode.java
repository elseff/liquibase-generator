package ru.xeelg.liquibase.generator.model;

/**
 * Режим вывода changesets.
 *
 * <ul>
 *   <li>{@link #SEPARATE_FILES} — каждый changeset записывается в отдельный файл.</li>
 *   <li>{@link #ONE_FILE} — все changesets объединяются в один changelog-файл.</li>
 * </ul>
 */
public enum OutputMode {
    SEPARATE_FILES,
    ONE_FILE
}