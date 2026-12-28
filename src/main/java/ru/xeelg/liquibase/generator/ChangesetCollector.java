package ru.xeelg.liquibase.generator;

import lombok.AccessLevel;
import lombok.experimental.FieldDefaults;
import org.springframework.stereotype.Component;
import ru.xeelg.liquibase.generator.model.Changeset;

import java.util.ArrayList;
import java.util.List;

/**
 * Хранилище всех сгенерированных changeset'ов.
 * <p>
 * Внутри разделяет changeset'ы по типу, чтобы при сборке итогового
 * changelog'а сначала шли все {@code createTable}, а затем все {@code addForeignKeyConstraint}.
 */
@Component
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class ChangesetCollector {

    List<Changeset> createTableChangesets = new ArrayList<>();
    List<Changeset> foreignKeyChangesets = new ArrayList<>();

    /**
     * Добавляет changeset в соответствующую часть коллекции.
     */
    public void add(Changeset changeset) {
        switch (changeset.getType()) {
            case CREATE_TABLE -> createTableChangesets.add(changeset);
            case ADD_FOREIGN_KEY -> foreignKeyChangesets.add(changeset);
            default -> throw new IllegalArgumentException("Неизвестный тип changeset'а: " + changeset.getType());
        }
    }

    /**
     * Все changeset'ы в порядке генерации: сначала {@code createTable}, затем {@code addForeignKeyConstraint}.
     */
    public List<Changeset> all() {
        List<Changeset> result = new ArrayList<>(createTableChangesets.size() + foreignKeyChangesets.size());
        result.addAll(createTableChangesets);
        result.addAll(foreignKeyChangesets);

        for (int i = 0; i < result.size(); i++) {
            Changeset changeset = result.get(i);
            changeset.setNumber(String.format("%02d", i + 1));
            changeset.setXml(changeset.getXml().replace("{number}", changeset.getNumber()));
        }
        return List.copyOf(result);
    }

    /**
     * Очищает коллекцию.
     */
    public void clear() {
        createTableChangesets.clear();
        foreignKeyChangesets.clear();
    }
}
