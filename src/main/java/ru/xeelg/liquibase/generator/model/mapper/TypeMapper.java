package ru.xeelg.liquibase.generator.model.mapper;

import ru.xeelg.liquibase.generator.model.XmlDataType;
import org.springframework.stereotype.Component;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Сопоставление типа из CSV с Liquibase-плейсхолдером.
 *
 * <p>Поддерживаются форматы:</p>
 * <ul>
 *   <li>{@code bigint} → {@code bigint.type}</li>
 *   <li>{@code varchar} → {@code varchar.2000.type} + FIXME о проверке длины</li>
 *   <li>{@code varchar (20)} → {@code varchar.20.type}</li>
 *   <li>{@code numeric (10, 2)} / {@code number (10, 2)} → {@code numeric.10.2.type}</li>
 *   <li>{@code bigint PK} → {@code bigint.type} + FIXME о проверке типа</li>
 *   <li>{@code bigint FK (table.id)} → {@code bigint.type} + FIXME о FK</li>
 * </ul>
 */
@Component
public class TypeMapper {

    /** Плейсхолдер для типа, который не удалось распознать. */
    private static final String UNKNOWN_PLACEHOLDER = "FIXME.type";

    /** Длина в скобках: {@code (20)}, {@code ( 20 )}. */
    private static final Pattern SIZE_PATTERN = Pattern.compile("\\(\\s*(\\d+)\\s*\\)");

    /** Точность и масштаб в скобках: {@code (10,2)}, {@code ( 10 , 2 )}. */
    private static final Pattern PRECISION_SCALE_PATTERN =
            Pattern.compile("\\(\\s*(\\d+)\\s*,\\s*(\\d+)\\s*\\)");

    /**
     * Маппит тип из CSV в плейсхолдер Liquibase.
     *
     * @param csvType тип из CSV, например {@code varchar (20)}
     * @return плейсхолдер и необязательный FIXME-комментарий
     */
    public XmlDataType map(String csvType) {
        String original = this.firstTypeLine(csvType.replace("\u00A0", ""));
        String upper = original.toUpperCase(Locale.ROOT);
        // Базовый тип — до первого пробела или скобки.
        String base = upper.split("[\\s(]", 2)[0];

        if (base.equals("STRING") || base.equals("VARCHAR")) {
            Matcher matcher = SIZE_PATTERN.matcher(upper);
            if (matcher.find()) {
                return new XmlDataType("varchar." + matcher.group(1) + ".type", null);
            }
            return new XmlDataType("varchar.2000.type", "проверить длину, в CSV: " + original);
        }

        if (base.equals("NUMBER") || base.equals("NUMERIC")) {
            Matcher matcher = PRECISION_SCALE_PATTERN.matcher(upper);
            if (matcher.find()) {
                return new XmlDataType(
                        "numeric." + matcher.group(1) + "." + matcher.group(2) + ".type", null);
            }
        }

        String placeholder = switch (base) {
            case "INT", "INTEGER" -> "integer.type";
            case "NUMBER", "BIGINT", "LONG" -> "bigint.type";
            case "FLAG", "BOOLEAN", "BOOL" -> "boolean.type";
            case "DATE", "DATA" -> "date.type";
            case "TEXT" -> "text.type";
            case "DATETIME", "TIMESTAMP" -> "timestamp.type";
            case "MESSAGETYPE", "OPERATIONTYPE", "ENTITYTYPE" -> "varchar.255.type";
            case "BIGSERIAL"-> "bigserial.type";
            case "INTERVAL"-> "interval.type";
            case "VARCHAR2"-> "varchar.255.type";
            default -> null;
        };

        if (placeholder == null) {
            return new XmlDataType(UNKNOWN_PLACEHOLDER, "неизвестный тип: " + csvType);
        }

        String comment = null;
        if (csvType.contains("FK")) {
            comment = "это FK, проверить тип, в CSV: " + original;
        } else if (csvType.contains("PK")) {
            comment = "проверить тип, в CSV: " + original;
        }
        return new XmlDataType(placeholder, comment);
    }

    /**
     * Берёт строку с самим типом. В многострочных ячейках пропускает строки,
     * описывающие PK/FK, и возвращает первую «чистую» строку.
     */
    private String firstTypeLine(String csvType) {
        if (csvType == null) {
            return "";
        }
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