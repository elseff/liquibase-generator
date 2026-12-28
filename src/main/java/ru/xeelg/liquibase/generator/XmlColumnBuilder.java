package ru.xeelg.liquibase.generator;

import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import ru.xeelg.liquibase.generator.model.CsvColumnType;
import ru.xeelg.liquibase.generator.model.XmlColumn;
import ru.xeelg.liquibase.generator.model.mapper.TypeMapper;
import ru.xeelg.liquibase.generator.model.XmlDataType;
import org.springframework.stereotype.Component;

/**
 * Строит XML одной колонки таблицы по данным из CSV.
 */
@Component
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class XmlColumnBuilder {

    TypeMapper typeMapper;

    /**
     * Генерирует XML-фрагмент одной колонки.
     *
     * @param tableName      имя таблицы
     * @param csvColumnName  имя колонки из CSV
     * @param csvDataType    тип из CSV
     * @param csvNotNull     значение обязательности из CSV
     * @return модель колонки с готовым XML
     */
    public XmlColumn build(String tableName, String csvColumnName, String csvDataType, String csvNotNull) {
        XmlDataType dataType = typeMapper.map(csvDataType);

        StringBuilder resultXmlBuilder = new StringBuilder();
        if (dataType.getComment() != null) {
            resultXmlBuilder.append(Templates.FIXME_COMMENT_XML_TEMPLATE.replace("{comment}", dataType.getComment()));
        }
        CsvColumnType columnType = this.defineColumnType(csvColumnName, csvDataType);
        boolean nullable = this.defineNullable(csvNotNull);
        if (CsvColumnType.PK.equals(columnType)) {
            resultXmlBuilder.append(Templates.PRIMARY_KEY_XML_COLUMN_TEMPLATE);
        } else {
            if (nullable) {
                resultXmlBuilder.append(Templates.NULLABLE_XML_COLUMN_TEMPLATE);
            } else {
                resultXmlBuilder.append(Templates.NOT_NULLABLE_XML_COLUMN_TEMPLATE);
            }
        }

        String resultXml = resultXmlBuilder.toString()
                .replace("{columnName}", csvColumnName)
                .replace("{columnType}", dataType.getPlaceholder())
                .replace("{tableName}", tableName);

        return new XmlColumn(tableName, csvColumnName, dataType, nullable, columnType, resultXml);
    }

    private boolean defineNullable(String csvNotNull) {
        return csvNotNull.equalsIgnoreCase("false") || csvNotNull.equalsIgnoreCase("нет");
    }

    private CsvColumnType defineColumnType(String csvColumnName, String csvDataType) {
        if (csvColumnName.equalsIgnoreCase("id") || csvColumnName.equalsIgnoreCase("global_id")) {
            return CsvColumnType.PK;
        }
        if (csvDataType != null && csvDataType.toLowerCase(java.util.Locale.ROOT).contains("fk")) {
            return CsvColumnType.FK;
        }
        return CsvColumnType.REGULAR;
    }
}