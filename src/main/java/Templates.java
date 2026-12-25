public final class Templates {

    public static final String CHANGELOG_XML_TEMPLATE = """
            <?xml version="1.0" encoding="UTF-8"?>
            <databaseChangeLog
                    xmlns="http://www.liquibase.org/xml/ns/dbchangelog"
                    xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
                    xsi:schemaLocation="http://www.liquibase.org/xml/ns/dbchangelog http://www.liquibase.org/xml/ns/dbchangelog/dbchangelog-3.8.xsd">
            
            {changesets}</databaseChangeLog>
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
            {columns}                    </createTable>
            
                <rollback>
                    <dropTable tableName="{table}"/>
                </rollback>
            </changeSet>
            """;

    public static final String FIXME_COMMENT_XML_TEMPLATE = """
            <!--    FIXME {comment}     -->
            """;

    public static final String pad4 = " ".repeat(4);
    public static final String pad8 = " ".repeat(8);
    public static final String pad12 = " ".repeat(12);
}
