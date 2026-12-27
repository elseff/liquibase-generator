package ru.xeelg.liquibase.generator.model;

/**
 * Тип элемента пред-условий changeset'а.
 * <p>
 * Для добавления нового элемента достаточно добавить значение enum'а
 * с XML-шаблоном, где {tableName} — имя таблицы.
 */
public enum PreConditionType {
    TABLE_EXISTS("""
            <tableExists tableName="{tableName}"/>
            """);

    private final String template;

    PreConditionType(String template) {
        this.template = template;
    }

    /**
     * Рендерит XML элемента пред-условия.
     */
    public String render(String tableName) {
        return template.replace("{tableName}", tableName == null ? "" : tableName);
    }
}
