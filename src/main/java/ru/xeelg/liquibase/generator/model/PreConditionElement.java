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
    boolean negated;

    public static PreConditionElement tableExists(String tableName) {
        return new PreConditionElement(PreConditionType.TABLE_EXISTS, tableName, false);
    }

    public static PreConditionElement tableNotExists(String tableName) {
        return new PreConditionElement(PreConditionType.TABLE_EXISTS, tableName, true);
    }

    public String toXml() {
        String xml = type.render(tableName).trim();
        if (!negated) {
            return xml;
        }
        return "<not>\n   " + xml + "\n</not>";
    }
}
