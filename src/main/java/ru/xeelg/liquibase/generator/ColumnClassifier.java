package ru.xeelg.liquibase.generator;

import org.springframework.stereotype.Component;
import ru.xeelg.liquibase.generator.model.CsvColumnType;

import java.util.Locale;

/**
 * Определение типа колонки (PK/FK/REGULAR) и признака nullable по данным из CSV.
 */
@Component
public class ColumnClassifier {

    /**
     * Определяет тип колонки по имени и типу из CSV.
     */
    public CsvColumnType defineColumnType(String csvColumnName, String csvDataType) {
        if (csvColumnName.equalsIgnoreCase("id") || csvColumnName.equalsIgnoreCase("global_id")) {
            return CsvColumnType.PK;
        }
        if (csvDataType != null && csvDataType.toLowerCase(Locale.ROOT).contains("fk")) {
            return CsvColumnType.FK;
        }
        return CsvColumnType.REGULAR;
    }

    /**
     * Определяет nullable по значению колонки обязательности из CSV.
     */
    public boolean defineNullable(String csvNotNull) {
        return csvNotNull.equalsIgnoreCase("false") || csvNotNull.equalsIgnoreCase("нет");
    }
}
