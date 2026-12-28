package ru.xeelg.liquibase.generator;

public final class Templates {

    public static final String CHANGELOG_XML_TEMPLATE = """
            <?xml version="1.0" encoding="UTF-8"?>
            <databaseChangeLog
                    xmlns="http://www.liquibase.org/xml/ns/dbchangelog"
                    xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
                    xsi:schemaLocation="http://www.liquibase.org/xml/ns/dbchangelog http://www.liquibase.org/xml/ns/dbchangelog/dbchangelog-3.8.xsd">
            
            {changesets}</databaseChangeLog>
            """;

    public static final String XML_CHANGESET_TEMPLATE = """
            <!-- {table} -->
                <changeSet id="{taskName}.{number}" author="ktelabs">
                    <validCheckSum>1:any</validCheckSum>
    
                    {preConditions}
            
                    {actions}
                    
                    {rollback}
                </changeSet>
            """;

    public static final String PRE_CONDITIONS_XML_TEMPLATE  = """
            <preConditions onFail="MARK_RAN">
               {preConditionElements}
            </preConditions>
            """;


    public static final String CREATE_TABLE_XML_TEMPLATE = """
                <!-- {table} -->
                <changeSet id="{taskName}.{number}" author="ktelabs">
                    <validCheckSum>1:any</validCheckSum>
    
                    <preConditions onFail="MARK_RAN">
                        <not>
                            <tableExists tableName="{table}"/>
                        </not>
                    </preConditions>
            
                    <createTable tableName="{table}">
            {columns}        </createTable>

                    <rollback>
                        <dropTable tableName="{table}"/>
                    </rollback>
                </changeSet>
            """;

    public static final String FIXME_COMMENT_XML_TEMPLATE = """
                        <!--    FIXME {comment}     -->
            """;

    public static final String NULLABLE_XML_COLUMN_TEMPLATE = """
                        <column name="{columnName}" type="${{columnType}}"/>
            """;

    public static final String NOT_NULLABLE_XML_COLUMN_TEMPLATE = """
                        <column name="{columnName}" type="${{columnType}}">
                            <constraints nullable="false"/>
                        </column>
            """;

    public static final String PRIMARY_KEY_XML_COLUMN_TEMPLATE = """
                        <column name="{columnName}" type="${{columnType}}">
                            <constraints nullable="false" primaryKey="true" primaryKeyName="pk_{table}"/>
                        </column>
            """;

    public static final String ADD_FOREIGN_KEY_XML_TEMPLATE = """
                <!-- {tableName}.{columnName} -> {referencedTableName}.{referencedColumnName} -->
                <changeSet id="{taskName}.{number}" author="ktelabs">
                    <validCheckSum>1:any</validCheckSum>

                    <preConditions onFail="MARK_RAN">
                        <not>
                            <foreignKeyConstraintExists foreignKeyName="{constraintName}"/>
                        </not>
                    </preConditions>

                    <addForeignKeyConstraint constraintName="{constraintName}"
                                             baseTableName="{tableName}"
                                             baseColumnNames="{columnName}"
                                             referencedTableName="{referencedTableName}"
                                             referencedColumnNames="{referencedColumnName}"/>

                    <rollback>
                        <dropForeignKeyConstraint baseTableName="{tableName}" constraintName="{constraintName}"/>
                    </rollback>
                </changeSet>
            """;
}
