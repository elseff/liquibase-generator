public final class Templates {

    public static final String CREATE_TABLE_XML_TEMPLATE = """
            <?xml version="1.0" encoding="UTF-8"?>
            <databaseChangeLog
                    xmlns="http://www.liquibase.org/xml/ns/dbchangelog"
                    xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
                    xsi:schemaLocation="http://www.liquibase.org/xml/ns/dbchangelog http://www.liquibase.org/xml/ns/dbchangelog/dbchangelog-3.8.xsd">
            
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
            </databaseChangeLog>
            """;
}
