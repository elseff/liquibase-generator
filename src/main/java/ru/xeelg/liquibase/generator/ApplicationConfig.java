package ru.xeelg.liquibase.generator;

import lombok.AccessLevel;
import lombok.experimental.FieldDefaults;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import ru.xeelg.liquibase.generator.utils.FileUtils;

import java.nio.file.Path;

/**
 * Конфигурация Spring-контейнера приложения.
 *
 * <p>Бины описаны явно (а не через component scan), так как классы лежат
 * в дефолтном пакете, где сканированиеclasspath'а ненадёжно.</p>
 */
@Configuration
@ComponentScan(basePackages = "ru.xeelg.liquibase.generator")
@FieldDefaults(level = AccessLevel.PRIVATE)
public class ApplicationConfig {

    @Bean
    public ChangesetCounter changesetCounter() {
        return new ChangesetCounter(Path.of("src/main/resources/changeset-counter.txt"));
    }

    @Bean
    public Application application(AppOptions appOptions,
                                   FileUtils fileUtils,
                                   ChangesetCounter counter,
                                   ChangesetBuilder changesetBuilder,
                                   ChangesetCollector changesetCollector,
                                   EntityBuilder entityBuilder,
                                   RepositoryBuilder repositoryBuilder) {
        return new Application(appOptions, fileUtils, counter, changesetBuilder, changesetCollector,
                entityBuilder, repositoryBuilder);
    }
}