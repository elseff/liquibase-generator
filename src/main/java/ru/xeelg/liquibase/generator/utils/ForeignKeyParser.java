package ru.xeelg.liquibase.generator.utils;

import ru.xeelg.liquibase.generator.model.ForeignKey;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Разбор ссылки на таблицу и колонку из CSV-типа вида {@code FK(table.column)}.
 */
public final class ForeignKeyParser {

    /** Ссылка на таблицу и колонку из CSV-типа вида {@code FK(table.column)}. */
    private static final Pattern FOREIGN_KEY_PATTERN =
            Pattern.compile("(?i)\\bFK\\s*\\(\\s*([\\w$]+)\\s*\\.\\s*([\\w$]+)\\s*\\)");

    private ForeignKeyParser() {
    }

    /**
     * Достаёт ссылку на таблицу и колонку из CSV-типа вида {@code FK(table.column)}.
     *
     * @param csvDataType тип из CSV
     * @return ссылка или {@code null}, если формат не распознан
     */
    public static ForeignKey parse(String csvDataType) {
        if (csvDataType == null) {
            return null;
        }
        Matcher matcher = FOREIGN_KEY_PATTERN.matcher(csvDataType);
        if (!matcher.find()) {
            return null;
        }
        return new ForeignKey(matcher.group(1), matcher.group(2));
    }
}
