package ru.xeelg.liquibase.generator;

import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import ru.xeelg.liquibase.generator.model.Changeset;
import ru.xeelg.liquibase.generator.model.Entity;
import ru.xeelg.liquibase.generator.model.OutputMode;
import ru.xeelg.liquibase.generator.model.Repository;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import ru.xeelg.liquibase.generator.utils.FileUtils;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.List;
import java.util.Scanner;

/**
 * Точка входа: генерация Liquibase changeset'ов по CSV-спецификациям.
 */
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class Application {

    AppOptions appOptions;
    FileUtils fileUtils;
    ChangesetCounter counter;
    ChangesetBuilder changesetBuilder;
    ChangesetCollector changesetCollector;
    EntityBuilder entityBuilder;
    RepositoryBuilder repositoryBuilder;

    public static void main(String[] args) throws IOException {
        try (var context = new AnnotationConfigApplicationContext(ApplicationConfig.class)) {
            context.getBean(Application.class).run();
        }
    }

    /**
     * Основной сценарий: подготовка, чтение CSV, сборка changeset'ов, запись результата.
     */
    public void run() throws IOException {
        Settings settings = readSettings();
        prepareOutputDirectory(settings);
        if (appOptions.isResetChangesetCounter()) {
            counter.reset();
        }

        List<String> csvFiles = fileUtils.findCsvFiles(settings.inputDirectory());
        if (csvFiles.isEmpty()) {
            System.out.println("there is no files to process");
            return;
        }

        List<String> selectedFiles = selectFiles(csvFiles);
        List<Changeset> changesets = buildChangesets(settings, selectedFiles);
        writeChangesets(changesets, settings);
        if (appOptions.isGenerateEntities()) {
            writeEntities(settings, selectedFiles);
        }
    }

    /**
     * Читает и валидирует настройки запуска.
     */
    private Settings readSettings() throws IOException {
        String inputDirectoryOption = appOptions.readOption("input_directory");
        exitOnFail(inputDirectoryOption == null || inputDirectoryOption.isEmpty(), "please enter valid input directory");
        String outputDirectoryOption = appOptions.readOption("output_directory");
        exitOnFail(outputDirectoryOption == null || outputDirectoryOption.isEmpty(), "please enter valid output directory");

        OutputMode outputMode = appOptions.getOutputMode();
        exitOnFail(outputMode == null, "please enter valid output mode");

        String taskName = appOptions.getTaskName();
        exitOnFail(taskName == null || taskName.isEmpty(), "please enter valid task name");

        return new Settings(
                Path.of(inputDirectoryOption),
                Path.of(outputDirectoryOption),
                outputMode,
                taskName);
    }

    private void prepareOutputDirectory(Settings settings) throws IOException {
        if (appOptions.isCleanOutputDirectory()) {
            fileUtils.cleanDirectory(settings.outputDirectory());
            fileUtils.cleanDirectory(Path.of(appOptions.getEntityOutputDirectory()));
        }
        Files.createDirectories(settings.outputDirectory());
    }

    /**
     * Либо все CSV-файлы, либо один, выбранный пользователем интерактивно.
     */
    private List<String> selectFiles(List<String> csvFiles) throws IOException {
        if (appOptions.isGenerateMultipleFiles()) {
            return csvFiles;
        }
        String csvFile = selectCsvFile(csvFiles);
        exitOnFail(csvFile == null || csvFile.isEmpty(), "please enter valid csv file name");
        return List.of(csvFile);
    }

    private List<Changeset> buildChangesets(Settings settings, List<String> csvFiles) throws IOException {
        changesetCollector.clear();
        for (String csvFile : csvFiles) {
            changesetBuilder.buildCreateTable(settings.inputDirectory(), csvFile, settings.taskName());
        }
        return changesetCollector.all();
    }

    private void writeChangesets(List<Changeset> changesets, Settings settings) throws IOException {
        if (settings.outputMode() == OutputMode.ONE_FILE) {
            writeChangelog(changesets, settings.outputDirectory());
        } else {
            writeSeparateFiles(changesets, settings.outputDirectory());
        }
    }

    private void writeChangelog(List<Changeset> changesets, Path outputDirectory) throws IOException {
        StringBuilder body = new StringBuilder();
        for (Changeset cs : changesets) {
            body.append(cs.getXml()).append('\n');
        }
        String xml = Templates.CHANGELOG_XML_TEMPLATE.replace("{changesets}", body.toString());
        Path out = outputDirectory.resolve("changelog.xml");
        Files.writeString(out, xml, StandardOpenOption.CREATE_NEW); // не перезаписывает файл
        System.out.println("Создан " + out);
    }

    private void writeSeparateFiles(List<Changeset> changesets, Path outputDirectory) throws IOException {
        for (Changeset cs : changesets) {
            Path out = outputDirectory.resolve("%s_%s.xml".formatted(cs.getType().name(), cs.getBaseTableName()));
            Files.writeString(out, cs.getXml(), StandardOpenOption.CREATE_NEW); // не перезаписывает файл
            System.out.println("Создан " + out);
        }
    }

    /**
     * Генерирует и записывает Java-классы сущностей по выбранным CSV-файлам.
     */
    private void writeEntities(Settings settings, List<String> csvFiles) throws IOException {
        String entityPackage = appOptions.getEntityPackage();
        exitOnFail(entityPackage == null || entityPackage.isEmpty(), "please enter valid entity package");
        String entityOutputDirectoryOption = appOptions.getEntityOutputDirectory();
        exitOnFail(entityOutputDirectoryOption == null || entityOutputDirectoryOption.isEmpty(),
                "please enter valid entity output directory");

        Path entityOutputDirectory = Path.of(entityOutputDirectoryOption);
        Files.createDirectories(entityOutputDirectory);
        String repositoryPackage = entityPackage + ".repository";
        Path repositoryOutputDirectory = entityOutputDirectory.resolve("repository");
        Files.createDirectories(repositoryOutputDirectory);
        for (String csvFile : csvFiles) {
            Entity entity = entityBuilder.build(settings.inputDirectory(), csvFile, entityPackage);
            Path out = entityOutputDirectory.resolve(entity.getClassName() + ".java");
            Files.writeString(out, entity.getCode(), StandardOpenOption.CREATE_NEW); // не перезаписывает файл
            System.out.println("Создан " + out);

            Repository repository = repositoryBuilder.build(entity, repositoryPackage, entityPackage);
            Path repositoryOut = repositoryOutputDirectory.resolve(repository.getClassName() + ".java");
            Files.writeString(repositoryOut, repository.getCode(), StandardOpenOption.CREATE_NEW); // не перезаписывает файл
            System.out.println("Создан " + repositoryOut);
        }
    }

    /**
     * Если файлов несколько, выводит их списком и предлагает выбрать по номеру.
     */
    String selectCsvFile(List<String> csvFiles) {
        if (csvFiles.size() == 1) {
            return csvFiles.get(0);
        }

        System.out.println("Найдено несколько CSV файлов:");
        for (int i = 0; i < csvFiles.size(); i++) {
            System.out.printf("%d. %s%n", i + 1, csvFiles.get(i));
        }

        Scanner scanner = new Scanner(System.in);
        while (true) {
            System.out.print("Введите номер файла: ");
            if (!scanner.hasNext()) {
                return null;
            }
            String input = scanner.next();
            try {
                int choice = Integer.parseInt(input);
                if (choice >= 1 && choice <= csvFiles.size()) {
                    return csvFiles.get(choice - 1);
                }
            } catch (NumberFormatException ignored) {
            }
            System.out.println("Некорректный номер, попробуйте снова");
        }
    }

    static void exitOnFail(boolean condition, String message) {
        if (condition) {
            System.err.println(message);
            System.exit(1);
        }
    }

    /**
     * Валидированные настройки запуска.
     */
    record Settings(Path inputDirectory,
                    Path outputDirectory,
                    OutputMode outputMode,
                    String taskName) {
    }
}