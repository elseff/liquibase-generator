package ru.xeelg.liquibase.generator.model.mapper;

import org.springframework.stereotype.Component;
import ru.xeelg.liquibase.generator.model.JavaDataType;

import java.util.Locale;

/**
 * Сопоставление типа из CSV с Java-типом поля JPA-сущности.
 *
 * <p>Поддерживаются форматы:</p>
 * <ul>
 *   <li>{@code varchar (20)} / {@code string} / {@code text} → {@code String}</li>
 *   <li>{@code int} / {@code integer} → {@code Integer}</li>
 *   <li>{@code number} / {@code bigint} / {@code long} / {@code bigserial} → {@code Long}</li>
 *   <li>{@code flag} / {@code boolean} → {@code Boolean}</li>
 *   <li>{@code date} → {@code LocalDate}</li>
 *   <li>{@code datetime} / {@code timestamp} → {@code LocalDateTime}</li>
 *   <li>неизвестный тип → {@code Object} + FIXME-комментарий</li>
 * </ul>
 */
@Component
public class JavaTypeMapper {

    /**
     * Маппит тип из CSV в Java-тип.
     *
     * @param csvType тип из CSV, например {@code varchar (20)}
     * @return Java-тип и необязательный FIXME-комментарий
     */
    public JavaDataType map(String csvType) {
        String original = this.firstTypeLine(csvType == null ? "" : csvType.replace("\u00A0", ""));
        String upper = original.toUpperCase(Locale.ROOT);
        // Базовый тип — до первого пробела или скобки.
        String base = upper.split("[\\s(]", 2)[0];

        return switch (base) {
            case "STRING", "VARCHAR", "TEXT", "VARCHAR2", "MESSAGETYPE", "OPERATIONTYPE", "ENTITYTYPE" ->
                    new JavaDataType("String", null);
            case "INT", "INTEGER" -> new JavaDataType("Integer", null);
            case "NUMBER", "NUMERIC", "BIGINT", "LONG", "BIGSERIAL" -> new JavaDataType("Long", null);
            case "FLAG", "BOOLEAN", "BOOL" -> new JavaDataType("Boolean", null);
            case "DATE", "DATA" -> new JavaDataType("LocalDate", null);
            case "DATETIME", "TIMESTAMP" -> new JavaDataType("LocalDateTime", null);
            default -> new JavaDataType("Object", "неизвестный тип: " + csvType);
        };
    }

    /**
     * Берёт строку с самим типом. В многострочных ячейках пропускает строки,
     * описывающие PK/FK, и возвращает первую «чистую» строку.
     */
    private String firstTypeLine(String csvType) {
        String[] lines = csvType.split("\\R");
        if (lines.length == 1) {
            return lines[0].trim();
        }
        for (String line : lines) {
            String trimmed = line.trim();
            if (trimmed.isEmpty()) {
                continue;
            }
            String lower = trimmed.toLowerCase(Locale.ROOT);
            if (lower.contains("pk") || lower.contains("fk")) {
                continue;
            }
            return trimmed;
        }
        return lines[0].trim();
    }
}
