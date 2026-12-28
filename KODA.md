# KODA.md — liquibase-generator

Консольная Java-утилита: генерирует Liquibase changeset'ы (XML) по CSV-спецификациям таблиц.
Обходит `input_directory`, для каждого CSV строит `createTable` с `rollback`/`dropTable`
и пишет один `changelog.xml` или отдельные файлы (`output_mode`). Параметры — не CLI,
а YAML-конфиг `src/main/resources/application.yaml`.

## Характеристики
- Java 17, Maven (`ru.xeelg:liquibase-generator:1.0-SNAPSHOT`), зависимостей нет.
- Конфиг: `ru.xeelg.liquibase.generator.AppOptions` (построчный парсер `ключ: значение`).
- Тестов нет (`src/test` отсутствует).

## Структура
- `Application.java` — вход: обход CSV, разбор, сборка changeset, запись.
- `AppOptions.java` — чтение `application.yaml`.
- `Templates.java` — XML-шаблоны (changeset, колонки, FIXME).
- `model.mapper/TypeMapper.java` — маппинг CSV-типов в плейсхолдеры (regex-правила).
- `model/` — `Changeset`, `XmlColumn`, `CsvColumnType` (`PK`,`FK`,`REGULAR`), `ChangesetType` (`CREATE_TABLE`,`ADD_FOREIGN_KEY`), `OutputMode` (`ONE_FILE`,`SEPARATE_FILES`).
- `Application`, `AppOptions`, `Templates`, `TypeMapper` — дефолтный пакет; модели — `ru.xeelg.liquibase.generator.model`.

## Конфигурация (`application.yaml`)
`readOption()`: строка `ключ: значение`, внешние кавычки снимаются; нет ключа → `null` (boolean → `false`). Обязательные → `exitOnFail(...)` → `System.exit(1)`.

| Ключ | По умолчанию | Назначение |
|------|--------------|------------|
| `input_directory` | — (обяз.) | Каталог с CSV |
| `output_directory` | — (обяз.) | Каталог для XML |
| `output_mode` | `ONE_FILE` | `ONE_FILE` / `SEPARATE_FILES` |
| `task_name` | — (обяз.) | Префикс id changeset'а |
| `clean_output_directory` | `false` | Чистить выходной каталог |
| `generate_multiplle_files` | `false` | `true` — все CSV; `false` — выбор в консоли |
| `result_table_lower_case` | `false` | Имя таблицы в нижнем регистре |
| `split_csv_filename_by_space` | `false` | Имя таблицы = последняя часть по пробелу, `()` убираются |
| `reset_changeset_counter` | `false` | Сброс счётчика в `1` |

Опечатка `generate_multiplle_files` — менять в коде и конфиге вместе.

## Входной CSV
- Разделитель `;`, значения в `"..."`, `""` — литеральная кавычка, BOM `\uFEFF` удаляется.
- Первая строка — заголовок (нормализация: lowercase, без пробелов): имя — `параметр`/`имяатрибутавбд`/`атрибут`; тип — `datatype`/`типданных`/`тип`; обязательность — `об.`/`обязательность`/`notnull`/`об`.
- Нет колонки → `System.exit(1)` (`не удалось определить колонки in file ...`).
- < 3 полей → `IllegalArgumentException("Мало полей в строке: ...")`; пустые строки пропускаются; незакрытая кавычка → `IllegalArgumentException`.
- `NOT NULL`: `false`/`нет` → nullable, иначе `nullable="false"`.

## Имя таблицы
Из имени файла до первой точки (`file.csv` → `file`), затем `split_csv_filename_by_space` и `result_table_lower_case`. В `SEPARATE_FILES` файл — `{ChangesetType}_{table}.xml`.

## Маппинг типов (`TypeMapper`)
Тип → UPPER (пробелы не удаляются), правила по порядку до первого совпадения; `{size}` выше точных. Несколько строк в ячейке — первая без `pk`/`fk`. FIXME — XML-комментарием.

| CSV-тип | Плейсхолдер | FIXME |
|---------|-------------|-------|
| `STRING(N)`,`VARCHAR(N)` | `${varchar.N.type}` | — |
| `STRING`,`VARCHAR` | `${varchar.2000.type}` | проверить длину |
| `INT`,`INTEGER` | `${integer.type}` | — |
| `NUMBER`,`BIGINT`,`LONG` | `${bigint.type}` | проверить BIGINT |
| `FLAG`,`BOOLEAN`,`BOOL`,`FLAG(BOOLEAN)` | `${boolean.type}` | — |
| `DATE`,`DATA` | `${date.type}` | — |
| `TEXT` | `${text.type}` | — |
| `DATETIME`,`TIMESTAMP` | `${timestamp.type}` | — |
| прочее | `${FIXME.type}` | неизвестный тип |

Расширение — строка в `TypeMapper.DEFAULT_RULES`: `TypeMapper.rule("decimal.type", null, "DECIMAL", "NUMERIC")`, `TypeMapper.ruleWithSize("char.{size}.type", null, "CHAR")`. Конструктор `TypeMapper(List<Rule>)` — свой набор правил.

## Типы колонок (`defineColumnType`)
- `id`/`global_id` (без учёта регистра) → `PK` (`nullable="false" primaryKey="true" primaryKeyName="pk_{table}"`).
- Тип содержит `fk` → `FK` (отдельной обработки нет).
- Иначе → `REGULAR`.

## Генерируемый XML
- `Templates.CREATE_TABLE_XML_TEMPLATE`: `changeSet id="{task_name}.{number}" author="ktelabs"`, `<validCheckSum>1:any</validCheckSum>`, `preConditions onFail="MARK_RAN"` с `<not><tableExists/></not>`, `createTable` + `rollback`/`dropTable`.
- Номер из `src/main/resources/changeset-counter.txt` (`%02d`), инкрементируется на каждое обращение.
- Запись `StandardOpenOption.CREATE_NEW`: существующий файл не перезаписывается (`FileAlreadyExistsException`) → нужен `clean_output_directory: true`.

## Сборка и запуск
```bash
mvn compile
java -cp target/classes ru.xeelg.liquibase.generator.Application
```
Из корня проекта (пути относительны рабочего каталога). В IDE — Run `Application`. При `generate_multiplle_files: false` и нескольких CSV выводится список и ждётся номер.

## Тестирование
Тестов нет. TODO: `parse()`, `TypeMapper.map()`, `defineColumnType()`/`defineNullable()`, `escape()`.

## Правила разработки
- Java 17: текстовые блоки для XML, `record` (`TypeMapper.Rule`/`XmlDataType`), `.formatted(...)`, `var`.
- Javadoc у публичных классов/методов (`AppOptions`, `TypeMapper`, `OutputMode`, часть `Application`); в моделях нет.
- Сообщения смешанные: ошибки настроек — английский, результат/ошибки данных — русский.
- Ошибки конфигурации/ввода → `System.exit(1)`; ошибки данных → `IllegalArgumentException`.
- `escape()` экранирует `&`, `<`, `"` (не `>`). README нет. Git-мутации — только по запросу.

## Особенности и заготовки
- `Application.buildForeignkeyChangeset(...)` — неиспользуемая заготовка; `Changeset.dependsOn` всегда `null`.
- `Templates.XML_CHANGESET_TEMPLATE` дублирует `CREATE_TABLE_XML_TEMPLATE` и не используется.
- `AppOptions` перечитывает конфиг на каждый ключ (без кэширования).
- Liquibase `dbchangelog-3.8.xsd`; типы — `${...}` из `liquibase.properties`.
- `changeset-counter.txt`, `input/`, `output/` не версионируются.
