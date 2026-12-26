package model.mapper;

import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Сопоставление типа из CSV с Liquibase-плейсхолдером.
 *
 * <p>Маппинг описан списком правил {@link #DEFAULT_RULES}: каждое правило связывает
 * регулярное выражение по нормализованному CSV-типу (UPPER, без пробелов) с плейсхолдером
 * и, при необходимости, FIXME-комментарием. Несколько имён из CSV могут указывать на один
 * тип — их просто перечисляют в правиле.</p>
 *
 * <p>Примеры:</p>
 * <ul>
 *   <li>{@code INT}, {@code INTEGER} → {@code integer.type}</li>
 *   <li>{@code STRING (10)} → {@code varchar.10.type} (длина берётся из CSV)</li>
 *   <li>{@code STRING} → {@code varchar.2000.type} + FIXME о проверке длины</li>
 *   <li>{@code NUMBER (19)} → {@code bigint.type} + FIXME о проверке BIGINT</li>
 * </ul>
 *
 * <p>Расширение — одна строка в {@link #DEFAULT_RULES} (или свой список правил в конструкторе):</p>
 * <pre>
 *   rule("decimal.type", null, "DECIMAL", "NUMERIC"),
 *   rule("char.{size}.type", null, "CHAR"),
 *   rule("clob.type", "проверить CLOB, в CSV: {csvType}", "TEXT"),
 * </pre>
 */
public final class TypeMapper {

    /** Плейсхолдер для типа, не описанного ни одним правилом. */
    private static final String UNKNOWN_PLACEHOLDER = "FIXME.type";

    /**
     * Правила маппинга по умолчанию. Порядок не важен: применяется первое совпадение,
     * поэтому правила с параметром ({@code STRING (40)}) стоит держать выше точных.
     */
    private static final List<Rule> DEFAULT_RULES = List.of(
            ruleWithSize("varchar.{size}.type", null, "STRING", "VARCHAR"),
            rule("varchar.2000.type", "проверить длину, в CSV: {csvType}", "STRING", "VARCHAR"),
            ruleWithSize("integer.type", null, "INT", "INTEGER"),
            rule("integer.type", null, "INT", "INTEGER"),
            ruleWithSize("bigint.type", "проверить BIGINT, в CSV: {csvType}", "NUMBER", "BIGINT"),
            rule("bigint.type", "проверить BIGINT, в CSV: {csvType}", "NUMBER", "BIGINT", "LONG"),
            rule("boolean.type", null, "FLAG", "BOOLEAN", "BOOL", "FLAG(BOOLEAN)"),
            rule("date.type", null, "DATE", "DATA"),
            rule("text.type", null, "TEXT"),
            rule("timestamp.type", null, "DATETIME", "TIMESTAMP")
    );

    private final List<Rule> rules;

    /** Маппер с правилами по умолчанию. */
    public TypeMapper() {
        this(DEFAULT_RULES);
    }

    /**
     * Маппер со своим набором правил.
     *
     * @param rules правила маппинга, применяются по порядку до первого совпадения
     */
    public TypeMapper(List<Rule> rules) {
        this.rules = List.copyOf(rules);
    }

    /**
     * Маппит тип из CSV в плейсхолдер Liquibase.
     *
     * @param csvType тип из CSV, например {@code STRING (40)}
     * @return плейсхолдер и необязательный FIXME-комментарий
     */
    public XmlDataType map(String csvType) {
        String normalized = normalize(csvType);
        if (normalized.toLowerCase().contains("\n")){
            String[] splitParts = normalized.split("\n");
            int columnNameIndex = -1;
            for (int i = 0; i < splitParts.length; i++) {
                String splitPart = splitParts[i].toLowerCase();
                if (splitPart.contains("pk") || splitPart.contains("fk")) {
                    continue;
                }
                columnNameIndex = i;
                break;
            }
            normalized = splitParts[columnNameIndex];
        }
        for (Rule rule : rules) {
            Matcher matcher = rule.pattern().matcher(normalized);
            if (matcher.matches()) {
                return rule.apply(csvType == null ? "" : csvType.trim(), matcher);
            }
        }
        return new XmlDataType(UNKNOWN_PLACEHOLDER, "неизвестный тип: " + csvType.split("\n")[0]);
    }

    /**
     * Правило для точного совпадения с типами из CSV.
     *
     * @param placeholder плейсхолдер, например {@code integer.type}
     * @param comment     шаблон FIXME-комментария или {@code null}, если комментарий не нужен
     * @param csvTypes    имена типа из CSV, все указывают на один плейсхолдер
     */
    public static Rule rule(String placeholder, String comment, String... csvTypes) {
        return new Rule(Pattern.compile("^(?:" + alternatives(csvTypes) + ")$"), placeholder, comment);
    }

    /**
     * Правило для типа с параметром: {@code {size}} в плейсхолдере берётся из CSV.
     *
     * @param placeholder плейсхолдер с {@code {size}}, например {@code varchar.{size}.type}
     * @param comment     шаблон FIXME-комментария или {@code null}
     * @param csvTypes    имена типа из CSV, к которым добавляется длина, например {@code STRING (40)}
     */
    public static Rule ruleWithSize(String placeholder, String comment, String... csvTypes) {
        return new Rule(Pattern.compile("^(?:" + alternatives(csvTypes) + ")\\((\\d+)\\)$"), placeholder, comment);
    }

    private static String alternatives(String... csvTypes) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < csvTypes.length; i++) {
            if (i > 0) sb.append('|');
            sb.append(Pattern.quote(normalize(csvTypes[i])));
        }
        return sb.toString();
    }

    /** Приводит тип к сравнимому виду: UPPER, без пробелов. */
    private static String normalize(String csvType) {
        return csvType == null ? "" : csvType.toUpperCase(Locale.ROOT);
    }

    /**
     * Результат маппинга.
     *
     * @param placeholder плейсхолдер типа, подставляется в {@code ${...}}
     * @param comment     FIXME-комментарий или {@code null}
     */
    public record XmlDataType(String placeholder, String comment) {
    }

    /**
     * Правило маппинга одного CSV-типа.
     *
     * @param pattern     регулярное выражение по нормализованному CSV-типу
     * @param placeholder плейсхолдер; {@code {size}} заменяется на первую группу совпадения
     * @param comment     шаблон FIXME-комментария; {@code {csvType}} — исходный тип; {@code null} — без комментария
     */
    public record Rule(Pattern pattern, String placeholder, String comment) {

        XmlDataType apply(String originalType, Matcher matcher) {
            String size = matcher.groupCount() > 0 && matcher.group(1) != null ? matcher.group(1) : "";
            String placeholder = this.placeholder.replace("{size}", size);
            String comment = this.comment == null ? null : this.comment.replace("{csvType}", originalType.replace("\n"," "));
            return new XmlDataType(placeholder, comment);
        }
    }
}