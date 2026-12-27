# KODA.md — liquibase-generator

Инструкционный контекст для работы с этим репозиторием.

## Обзор проекта

`liquibase-generator` — консольная утилита на Java, которая генерирует Liquibase changeset'ы
(XML) по спецификациям таблиц, описанным в CSV-файлах.

Утилита обходит входную директорию с CSV, для каждого файла строит changeset `createTable`
с `rollback`/`dropTable` и выводит результат либо одним `changelog.xml`, либо набором
отдельных файлов — в зависимости от настройки `output_mode`.

Все параметры задаются **не аргументами командной строки, а YAML-конфигом**
`src/main/resources/application.yaml` (пути к каталогам, имя задачи, режим вывода и т.д.).

### Ключевые характеристики

- **Язык/версия:** Java 17
- **Сборка:** Maven (`pom.xml`)
- **Группа/артефакт:** `ru.xeelg:liquibase-generator:1.0-SNAPSHOT`
- **Зависимости:** отсутствуют (только JDK-стандартная библиотека)
- **Конфигурация:** собственный построчный парсер YAML (без SnakeYAML), класс `ru.xeelg.liquibase.generator.AppOptions`
- **Тесты:** каталога `src/test` нет вовсе, тестов нет

## Структура каталога

| Путь | Назначение |
|------|-----------|
| `pom.xml` | Конфигурация Maven (Java 17, UTF-8, без плагинов и зависимостей) |
| `src/main/java/ru.xeelg.liquibase.generator.Application.java` | Точка входа: обход CSV, разбор файла, сборка changeset, запись вывода |
| `src/main/java/ru.xeelg.liquibase.generator.AppOptions.java` | Чтение настроек из `application.yaml` (построчно, `ключ: значение`) |
| `src/main/java/ru.xeelg.liquibase.generator.Templates.java` | Текстовые блоки XML-шаблонов (changeset, колонки, FIXME) |
| `src/main/java/ru.xeelg.liquibase.generator.model.mapper.TypeMapper.java` | Расширяемый маппинг CSV-типов в плейсхолдеры Liquibase (правила на regex) |
| `src/main/java/ru.xeelg.liquibase.generator.model/Changeset.java` | Модель changeset'а (type, id, таблица, номер, xml, dependsOn) |
| `src/main/java/ru.xeelg.liquibase.generator.model/XmlColumn.java` | Модель колонки (имя, тип, nullable, CsvColumnType, готовый XML) |
| `src/main/java/ru.xeelg.liquibase.generator.model/CsvColumnType.java` | `PK`, `FK`, `REGULAR` |
| `src/main/java/ru.xeelg.liquibase.generator.model/ChangesetType.java` | `CREATE_TABLE`, `ADD_FOREIGN_KEY` (FK пока не генерируется) |
| `src/main/java/ru.xeelg.liquibase.generator.model/OutputMode.java` | `ONE_FILE`, `SEPARATE_FILES` |
| `src/main/resources/application.yaml` | Основная конфигурация запуска |
| `src/main/resources/changeset-counter.txt` | Счётчик номеров changeset'ов (в `.gitignore`) |
| `input/`, `output/` | Рабочие каталоги CSV и результатов (создаются вручную/при запуске, в `.gitignore`) |
| `.gitignore` | Исключает `target/`, файлы IDE, `/input`, `/output`, `changeset-counter.txt` |

Классы `ru.xeelg.liquibase.generator.Application`, `ru.xeelg.liquibase.generator.AppOptions`, `ru.xeelg.liquibase.generator.Templates`, `ru.xeelg.liquibase.generator.model.mapper.TypeMapper` лежат в **дефолтном пакете**
(без `package`), модели — в пакете `ru.xeelg.liquibase.generator.model`.

## Как это работает

### Конфигурация (`src/main/resources/application.yaml`)

Читается `ru.xeelg.liquibase.generator.AppOptions.readOption()`: ищется строка, начинающаяся с `ключ:`, значение — текст
после двоеточия, внешние кавычки снимаются. Отсутствующий ключ → `null` (для boolean → `false`).

| Ключ | Значение по умолчанию | Назначение |
|------|----------------------|------------|
| `input_directory` | — (обязателен) | Каталог с CSV-файлами |
| `output_directory` | — (обязателен) | Каталог для XML |
| `output_mode` | `ONE_FILE` | `ONE_FILE` — один `changelog.xml`; `SEPARATE_FILES` — файл на таблицу |
| `task_name` | — (обязателен) | Префикс id changeset'а, напр. `GROUPRECEPTI-2` |
| `clean_output_directory` | `false` | Удалять содержимое выходного каталога перед запуском |
| `generate_multiplle_files` | `false` | `true` — обрабатывать все CSV; `false` — интерактивный выбор одного |
| `result_table_lower_case` | `false` | Приводить имя таблицы к нижнему регистру |
| `split_csv_filename_by_space` | `false` | Имя таблицы = последняя часть имени файла по пробелу, скобки `()` убираются |
| `reset_changeset_counter` | `false` | Сбрасывать счётчик в `1` перед запуском |

Внимание: ключ `generate_multiplle_files` содержит опечатку (`multiplle`) — так он записан
и в коде, и в конфиге; при переименовании менять оба места.

Обязательные настройки проверяются через `exitOnFail(...)` → `System.exit(1)`.

### Формат входного CSV

- Разделитель полей — точка с запятой (`;`), значения в двойных кавычках, `""` — литеральная кавычка.
- Поддерживается BOM (`\uFEFF`), который удаляется при чтении.
- Первая строка — заголовок; колонки ищутся по нормализованному имени (lowercase, без пробелов):

| Назначение | Допустимые заголовки |
|------------|----------------------|
| Имя колонки | `параметр`, `имяатрибутавбд`, `атрибут` |
| Тип | `datatype`, `типданных`, `тип` |
| Обязательность | `об.`, `обязательность`, `notnull`, `об` |

- Если хотя бы одна из трёх колонок не найдена — `System.exit(1)` (`не удалось определить колонки in file ...`).
- Строка с менее чем 3 полями → `IllegalArgumentException("Мало полей в строке: ...")`.
- Пустые строки пропускаются; незакрытая кавычка → `IllegalArgumentException`.
- Колонка с описанием может присутствовать, но игнорируется.
- Значение `NOT NULL`: `false` или `нет` → колонка nullable, всё остальное → `nullable="false"`.

### Имя таблицы

Берётся из имени файла до первой точки (`file.csv` → `file`), затем при необходимости
обрабатывается `split_csv_filename_by_space` и `result_table_lower_case`.
В режиме `SEPARATE_FILES` имя файла результата — `{ChangesetType}_{table}.xml`.

### Маппинг типов CSV → Liquibase (`ru.xeelg.liquibase.generator.model.mapper.TypeMapper`)

Тип нормализуется в UPPER (пробелы **не** удаляются, несмотря на текст Javadoc), правила
применяются по порядку до первого совпадения. Правила с `{size}` должны стоять выше точных.

| CSV-тип | Плейсхолдер | FIXME-комментарий |
|---------|-------------|-------------------|
| `STRING(N)`, `VARCHAR(N)` | `${varchar.N.type}` | нет |
| `STRING`, `VARCHAR` | `${varchar.2000.type}` | проверить длину |
| `INT`, `INTEGER` | `${integer.type}` | нет |
| `NUMBER`, `BIGINT`, `LONG` | `${bigint.type}` | проверить BIGINT |
| `FLAG`, `BOOLEAN`, `BOOL`, `FLAG(BOOLEAN)` | `${boolean.type}` | нет |
| `DATE`, `DATA` | `${date.type}` | нет |
| `TEXT` | `${text.type}` | нет |
| `DATETIME`, `TIMESTAMP` | `${timestamp.type}` | нет |
| Прочее | `${FIXME.type}` | неизвестный тип |

Если в ячейке типа несколько строк, берётся первая строка, не содержащая `pk`/`fk`.
FIXME выводится XML-комментарием перед колонкой.

Расширение маппинга — новая строка в `ru.xeelg.liquibase.generator.model.mapper.TypeMapper.DEFAULT_RULES`:

```java
import ru.xeelg.liquibase.generator.model.mapper.TypeMapper;

private static final List<Rule> DEFAULT_RULES = List.of(
        // ... существующие правила ...
        TypeMapper.rule("decimal.type", null, "DECIMAL", "NUMERIC"),
        TypeMapper.ruleWithSize("char.{size}.type", null, "CHAR"),
        TypeMapper.rule("clob.type", "проверить CLOB, в CSV: {csvType}", "TEXT")
);
```

Конструктор `ru.xeelg.liquibase.generator.model.mapper.TypeMapper(List<Rule>)` позволяет передать свой набор правил.

### Типы колонок (`defineColumnType`)

- Имя колонки `id` или `global_id` (без учёта регистра) → `PK` → `<constraints nullable="false"
  primaryKey="true" primaryKeyName="pk_{table}"/>`.
- Тип содержит `fk` → `FK` (сейчас отдельной обработки нет, колонка рендерится как обычная).
- Иначе → `REGULAR`.

### Генерируемый XML

- Шаблон: `ru.xeelg.liquibase.generator.Templates.CREATE_TABLE_XML_TEMPLATE`.
- `changeSet id="{task_name}.{number}" author="ktelabs"` + `<validCheckSum>1:any</validCheckSum>`.
- `preConditions onFail="MARK_RAN"` с `<not><tableExists .../></not>`.
- `createTable` с колонками из CSV, `rollback` с `dropTable`.
- Номер changeset'а — из `src/main/resources/changeset-counter.txt`, форматируется `%02d`,
  файл инкрементируется на каждое обращение.
- Запись — `StandardOpenOption.CREATE_NEW`: существующий файл **не перезаписывается**,
  будет `FileAlreadyExistsException`. Поэтому `clean_output_directory: true` практически
  обязателен при повторных запусках.

## Сборка и запуск

### Сборка

```bash
mvn compile
```

### Запуск

Аргументы командной строки не используются — всё настраивается в
`src/main/resources/application.yaml`. Пути к `input_directory` / `output_directory`
резолвятся относительно рабочего каталога, поэтому запускать нужно из корня проекта.

```bash
mvn compile
java -cp target/classes ru.xeelg.liquibase.generator.Application
```

Запуск в IDE: `ru.xeelg.liquibase.generator.Application` → Run (рабочая директория — корень проекта).
Если `generate_multiplle_files: false` и найдено несколько CSV, утилита выводит список
и ждёт номер файла в консоли.

### Тестирование

Тестов нет, каталога `src/test` нет. TODO: добавить модульные тесты для `parse()`,
`ru.xeelg.liquibase.generator.model.mapper.TypeMapper.map()`, `defineColumnType()`/`defineNullable()` и `escape()`.

## Правила разработки

- **Стиль кода:** Java 17 — текстовые блоки (`"""`) для XML-шаблонов, `record` для
  `ru.xeelg.liquibase.generator.model.mapper.TypeMapper.Rule`/`XmlDataType`, `.formatted(...)`, `var` в локальных переменных.
- **Javadoc:** есть у публичных классов и методов (`ru.xeelg.liquibase.generator.AppOptions`, `ru.xeelg.liquibase.generator.model.mapper.TypeMapper`,
  `OutputMode`, часть методов `ru.xeelg.liquibase.generator.Application`); в моделях отсутствует.
- **Язык сообщений:** смешанный — сообщения об ошибках настроек на английском
  (`please enter valid input directory`), сообщения о результате и ошибки данных на русском
  (`Создан ...`, `Директория очищена:`, `не удалось определить колонки in file`).
- **Обработка ошибок:** некорректная конфигурация/ввод → `System.exit(1)` через `exitOnFail`;
  ошибки данных → `IllegalArgumentException`.
- **Безопасность:** имена таблиц и колонок экранируются через `escape()` (`&`, `<`, `"`;
  `>` не экранируется).
- **README отсутствует.**
- **Git:** не выполнять git-мутации без явного запроса.

## Известные особенности и заготовки

- `ru.xeelg.liquibase.generator.Application.buildForeignkeyChangeset(...)` — приватный метод-заготовка, нигде не вызывается;
  `Changeset.dependsOn` всегда `null` (в коде помечено `// FIXME depends`).
- `ru.xeelg.liquibase.generator.Templates.XML_CHANGESET_TEMPLATE` дублирует `CREATE_TABLE_XML_TEMPLATE` и не используется.
- `ru.xeelg.liquibase.generator.AppOptions` перечитывает файл конфига на каждый ключ (нет кэширования) — для текущего
  размера файла это не проблема.
- Версия Liquibase в шаблоне — `dbchangelog-3.8.xsd`.
- Типы выносятся в плейсхолдеры `${...}` — предполагается `liquibase.properties`
  с определениями типов в целевом проекте.
- `src/main/resources/changeset-counter.txt` и каталоги `input/`, `output/` — не версионируются.
