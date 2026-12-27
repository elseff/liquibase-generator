package ru.xeelg.liquibase.generator.model;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.experimental.FieldDefaults;

import java.util.Set;

@Getter
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class Changeset {
    ChangesetType type;
    String id;
    String baseTableName;
    String number;
    String xml;
    Set<String> dependsOn;
}
