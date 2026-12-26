import model.*;
import model.mapper.TypeMapper;
import utils.CsvUtils;
import utils.FileUtils;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.*;

public class Application {

    private static final Path COUNTER_FILE = Path.of("src/main/resources/changeset-counter.txt");
    private static FileUtils FILE_UTILS = new FileUtils();

    public static void main(String[] args) throws IOException {

        String inputDirectoryOption = AppOptions.readOption("input_directory");
        exitOnFail(inputDirectoryOption == null || inputDirectoryOption.isEmpty(), "please enter valid input directory");
        String outputDirectoryOption = AppOptions.readOption("output_directory");
        exitOnFail(outputDirectoryOption == null || outputDirectoryOption.isEmpty(), "please enter valid output directory");
        Path inputDirectory = Path.of(inputDirectoryOption);
        Path outputDirectory = Path.of(outputDirectoryOption);

        if (AppOptions.isCleanOutputDirectory()) {
            FILE_UTILS.cleanDirectory(outputDirectory);
        }
        ChangesetCounter counter = new ChangesetCounter(COUNTER_FILE);
        if (AppOptions.isResetChangesetCounter()) {
            counter.reset();
        }
        OutputMode outputMode = AppOptions.getOutputMode();
        exitOnFail(outputMode == null, "please enter valid output mode");
        String taskName = AppOptions.getTaskName();
        exitOnFail(taskName == null || taskName.isEmpty(), "please enter valid task name");

        List<String> csvFiles = FILE_UTILS.findCsvFiles(inputDirectory);
        if (csvFiles.isEmpty()) {
            System.out.println("there is no files to process");
            return;
        }

        List<String> selectedFiles;
        if (AppOptions.isGenerateMultipleFiles()) {
            selectedFiles = csvFiles;
        } else {
            String csvFile = selectCsvFile(csvFiles);
            if (csvFile == null || csvFile.isEmpty()) {
                System.out.println("please enter valid csv file name");
                System.exit(1);
            }
            selectedFiles = List.of(csvFile);
        }

        ChangesetBuilder changesetBuilder = new ChangesetBuilder(counter, new XmlColumnBuilder(new TypeMapper()), new CsvUtils());
        List<Changeset> changesets = new ArrayList<>();
        for (String csvFile : selectedFiles) {
            changesets.add(changesetBuilder.buildCreateTable(inputDirectory, csvFile, taskName));
        }

        Files.createDirectories(outputDirectory);
        if (outputMode == OutputMode.ONE_FILE) {
            StringBuilder body = new StringBuilder();
            for (Changeset cs : changesets) {
                body.append(cs.getXml()).append('\n');
            }
            String xml = Templates.CHANGELOG_XML_TEMPLATE.replace("{changesets}", body.toString());
            Path out = outputDirectory.resolve("changelog.xml");
            Files.writeString(out, xml, StandardOpenOption.CREATE_NEW); // не перезаписывает файл
            System.out.println("Создан " + out);
        } else {
            for (Changeset cs : changesets) {
                Path out = outputDirectory.resolve("%s_%s.xml".formatted(cs.getType().name(), cs.getBaseTableName()));
                Files.writeString(out, cs.getXml(), StandardOpenOption.CREATE_NEW); // не перезаписывает файл
                System.out.println("Создан " + out);
            }
        }
    }

    /**
     * Если файлов несколько, выводит их списком и предлагает выбрать по номеру.
     */
    static String selectCsvFile(List<String> csvFiles) {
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
}