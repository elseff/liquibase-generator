package ru.xeelg.liquibase.generator;

import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.stereotype.Component;
import ru.xeelg.liquibase.generator.model.Entity;
import ru.xeelg.liquibase.generator.model.Repository;

/**
 * Строит Java-класс JPA-репозитория по модели сущности.
 */
@Component
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class RepositoryBuilder {

    /**
     * Генерирует Java-класс репозитория для сущности.
     *
     * @param entity        модель сущности
     * @param packageName   пакет для генерируемого класса репозитория
     * @param entityPackage пакет сущности (для импорта)
     * @return модель сгенерированного репозитория
     */
    public Repository build(Entity entity, String packageName, String entityPackage) {
        String className = entity.getClassName();
        String code = Templates.REPOSITORY_CLASS_TEMPLATE
                .replace("{packageName}", packageName)
                .replace("{entityPackage}", entityPackage)
                .replace("{className}", className);
        return new Repository(className + "Repository", code);
    }
}
