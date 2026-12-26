package model;

import java.util.Set;

public class Changeset {
    private final ChangesetType type;
    private final String id;
    private final String baseTableName;
    private final String number;
    private final String xml;
    private final Set<String> dependsOn;

    public Changeset(ChangesetType type, String id, String baseTableName, String number, String xml, Set<String> dependsOn) {
        this.type = type;
        this.id = id;
        this.baseTableName = baseTableName;
        this.number = number;
        this.xml = xml;
        this.dependsOn = dependsOn;
    }

    public ChangesetType getType() {
        return type;
    }

    public String getId() {
        return id;
    }

    public String getNumber() {
        return number;
    }

    public String getXml() {
        return xml;
    }

    public Set<String> getDependsOn() {
        return dependsOn;
    }

    public String getBaseTableName() {
        return baseTableName;
    }
}
