import model.Changeset;
import model.ChangesetType;
import model.XmlColumn;
import utils.CsvUtils;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Строит changeset'ы по CSV-файлам.
 */
public class ChangesetBuilder {

    public static final Set<String> COLUMN_NAME_MAPPINGS = Set.of("параметр", "имяатрибутавбд", "атрибут");
    public static final Set<String> DATATYPE_MAPPINGS = Set.of("datatype", "типданных", "тип");
    public static final Set<String> NOT_NULL_MAPPINGS = Set.of("об.", "обязательность", "notnull", "об");

    private final ChangesetCounter counter;
    private final XmlColumnBuilder columnBuilder;
    private final CsvUtils csvUtils;

    /**
     * @param counter       счётчик номеров changeset'ов
     * @param columnBuilder построитель колонок
     * @param csvUtils      парсер CSV
     */
    public ChangesetBuilder(ChangesetCounter counter, XmlColumnBuilder columnBuilder, CsvUtils csvUtils) {
        this.counter = counter;
        this.columnBuilder = columnBuilder;
        this.csvUtils = csvUtils;
    }

    /**
     * Генерирует changeset для одного CSV-файла.
     */
    Changeset buildCreateTable(Path directory, String csvFile, String taskName) throws IOException {
        String table = csvFile.split("\\.")[0];
        if (table == null || table.isEmpty()) {
            System.err.println("Please enter a valid table name");
            System.exit(1);
        }
        boolean isSplitCsvFileNameBySpace = AppOptions.isSplitCsvFilenameBySpace();
        if (isSplitCsvFileNameBySpace) {
            String[] splitParts = table.split(" ");
            table = splitParts[splitParts.length - 1].replaceAll("[()]", "");
        }
        boolean isResultTableLowerCase = AppOptions.isResultTableLowerCase();
        if (isResultTableLowerCase) {
            table = table.toLowerCase();
        }
        String number = counter.next();

        String text = Files.readString(directory.resolve(csvFile), StandardCharsets.UTF_8).replace("\uFEFF", "");
        List<List<String>> rows = csvUtils.parse(text);
        if (rows == null || rows.isEmpty()) {
            throw new IllegalArgumentException("пустые rows");
        }
        List<String> header = rows.get(0);
        int nameIndex = -1;
        int dataTypeIndex = -1;
        int notNullColumnIndex = -1;
        for (int i = 0; i < header.size(); i++) {
            String columnName = header.get(i).toLowerCase().replace(" ", "");
            if (COLUMN_NAME_MAPPINGS.contains(columnName)) {
                nameIndex = i;
            } else if (DATATYPE_MAPPINGS.contains(columnName)) {
                dataTypeIndex = i;
            } else if (NOT_NULL_MAPPINGS.contains(columnName)) {
                notNullColumnIndex = i;
            }
        }
        Application.exitOnFail(Arrays.asList(nameIndex, dataTypeIndex, notNullColumnIndex).contains(-1),
                String.format("не удалось определить колонки in file %s", csvFile));

        List<XmlColumn> xmlColumns = new ArrayList<>();
        for (List<String> row : rows.subList(1, rows.size())) {
            if (row.size() < 3) throw new IllegalArgumentException("Мало полей в строке: " + row);
            String name = row.get(nameIndex);
            String dataType = row.get(dataTypeIndex);
            String notNull = row.get(notNullColumnIndex);
            xmlColumns.add(columnBuilder.build(table, name, dataType, notNull));
        }
        String resultColumnsStr = xmlColumns.stream()
                .map(XmlColumn::getXmlText)
                .collect(Collectors.joining());

        String resultXml = Templates.CREATE_TABLE_XML_TEMPLATE
                .replace("{taskName}", taskName)
                .replace("{number}", number)
                .replace("{columns}", resultColumnsStr)
                .replace("{table}", table);

        String id = "%s.%s".formatted(taskName, number);

        return new Changeset(ChangesetType.CREATE_TABLE, id, table, number, resultXml, null); // FIXME depends
    }

    private Changeset buildForeignkeyChangeset(String taskName, String number) {

        String id = "%s.%s".formatted(taskName, number);
        return new Changeset(ChangesetType.ADD_FOREIGN_KEY, id, null, null, null, null);
    }
}