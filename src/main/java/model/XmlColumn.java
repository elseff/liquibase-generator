package model;

import model.mapper.TypeMapper;

public class XmlColumn {
    private final String tableName;
    private final String name;
    private final TypeMapper.XmlDataType datatype;
    private final boolean nullable;
    private final CsvColumnType type;
    private final String xmlText;

    public XmlColumn(String tableName, String name, TypeMapper.XmlDataType datatype, boolean nullable, CsvColumnType type, String xmlText) {
        this.tableName = tableName;
        this.name = name;
        this.datatype = datatype;
        this.nullable = nullable;
        this.type = type;
        this.xmlText = xmlText;
    }

    public String getName() {
        return name;
    }

    public TypeMapper.XmlDataType getDatatype() {
        return datatype;
    }

    public boolean isNullable() {
        return nullable;
    }

    public CsvColumnType getType() {
        return type;
    }

    public String getXmlText() {
        return xmlText;
    }
}
