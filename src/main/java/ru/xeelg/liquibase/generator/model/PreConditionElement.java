package ru.xeelg.liquibase.generator.model;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.experimental.FieldDefaults;

/**
 * Элемент пред-условий changeset'а (например, {@code <tableExists/>}).
 */
@Getter
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class PreConditionElement {
    PreConditionType type;
    String tableName;

    public static PreConditionElement tableExists(String tableName) {
        return new PreConditionElement(PreConditionType.TABLE_EXISTS, tableName);
    }

    public String toXml() {
        return type.render(tableName);
    }
}
