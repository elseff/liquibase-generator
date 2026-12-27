package ru.xeelg.liquibase.generator.model;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.experimental.FieldDefaults;

@Getter
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class XmlColumn {
    String tableName;
    String name;
    XmlDataType datatype;
    boolean nullable;
    CsvColumnType type;
    String xmlText;
}
