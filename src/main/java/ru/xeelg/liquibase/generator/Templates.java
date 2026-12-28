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
            <!-- {tableName} -->
                <changeSet id="{taskName}.{number}" author="ktelabs">
                    <validCheckSum>1:any</validCheckSum>
            
                {preConditions}
            
                {actions}
            
                {rollback}
                </changeSet>
            """;

    public static final String PRE_CONDITIONS_XML_TEMPLATE = """
            <preConditions onFail="MARK_RAN">
            {preConditionElements}
            </preConditions>
            """;

    public static final String XML_CREATE_TABLE_ACTION_TEMPLATE = """
            <createTable tableName="{tableName}">
            {columns}
            </createTable>
            """;

    public static final String ADD_FOREIGN_KEY_ACTION_TEMPLATE = """
            <addForeignKeyConstraint constraintName="{constraintName}"
                                     baseTableName="{tableName}"
                                     baseColumnNames="{columnName}"
                                     referencedTableName="{referencedTableName}"
                                     referencedColumnNames="{referencedColumnName}"/>
            """;

    public static final String ROLLBACK_TEMPLATE = """
            <rollback>
            {rollbackAction}
            </rollback>
            """;

    public static final String DROP_TABLE_ROLLBACK_ACTION_TEMPLATE = """
            <dropTable tableName="{tableName}"/>
            """;

    public static final String DROP_FOREIGN_KEY_ROLLBACK_ACTION_TEMPLATE = """
            <dropForeignKeyConstraint baseTableName="{tableName}" constraintName="{constraintName}"/>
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

    public static final String ENTITY_CLASS_TEMPLATE = """
            package {packageName};
            
            {imports}
            
            /**
             * {displayName}
             */
            @Entity
            @Table(name = "{tableName}")
            public class {className} {
            
            {columns}
            
                public {className} () {}
            
            {accessors}
            
            }
            """;

    public static final String ENTITY_ACCESSORS_TEMPLATE = """
                public {type} {getterPrefix}{propertyName}() {
                    return {fieldName};
                }
            
                public void set{propertyName}({type} {fieldName}) {
                    this.{fieldName} = {fieldName};
                }
            """;

    public static final String REPOSITORY_CLASS_TEMPLATE = """
            package {packageName};
            
            import {entityPackage}.{className};
            import jakarta.persistence.EntityManager;
            import org.springframework.beans.factory.annotation.Autowired;
            import org.springframework.stereotype.Component;
            import org.springframework.transaction.annotation.Transactional;
            import java.util.Collections;
            import java.util.List;
            
            @Component
            @Transactional
            public class {className}Repository extends Repository<{className}> {
            
                @Autowired
                private EntityManager entityManager;
            
                protected {className}Repository(Dao dao) {
                    super(dao);
                }
            
                public void saveOrUpdate({className} entity) {
                    if (entity == null) {
                        return;
                    }
                    if (entity.getId() == null) {
                        defaultDao.save(entity);
                    } else {
                        defaultDao.merge(entity);
                    }
                }
            
                @Transactional(readOnly = true)
                public {className} findById(Long id) {
                    return defaultDao.getByKey({className}.class, id);
                }
            }
            """;

    public static final String PRIMARY_KEY_XML_COLUMN_TEMPLATE = """
                        <column name="{columnName}" type="${{columnType}}">
                            <constraints nullable="false" primaryKey="true" primaryKeyName="pk_{tableName}"/>
                        </column>
            """;

}
