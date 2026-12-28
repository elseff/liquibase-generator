package ru.xeelg.liquibase.generator;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.experimental.FieldDefaults;
import ru.xeelg.liquibase.generator.model.PreConditionElement;

import java.util.List;
import java.util.stream.Collectors;

/**
 * Пред-условия выполнения changeset'а.
 * <p>
 * Элементы объединяются логической связкой (сейчас {@code <and>},
 * при необходимости расширяется через {@link Logic}, например {@code <or>}).
 */
public class XmlPreConditions {

    /**
     * Логическая связка для объединения элементов пред-условий.
     */
    @Getter
    @FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
    public enum Logic {
        AND("and"),
        OR("or");

        String tag;

        Logic(String tag) {
            this.tag = tag;
        }
    }

    private static final String INDENT = "   ";

    private final List<PreConditionElement> elements;
    private final Logic logic;

    public XmlPreConditions(List<PreConditionElement> elements) {
        this(elements, Logic.AND);
    }

    public XmlPreConditions(List<PreConditionElement> elements, Logic logic) {
        this.elements = List.copyOf(elements);
        this.logic = logic;
    }

    /**
     * Рендерит блок {@code <preConditions>} с элементами.
     * Если элементов больше одного, они оборачиваются в логическую связку.
     */
    public String toXml() {
        if (elements.isEmpty()) {
            return "";
        }
        String body;
        if (elements.size() == 1) {
            body = elements.get(0).toXml();
        } else {
            String tag = logic.getTag();
            body = "<%s>\n%s\n</%s>".formatted(
                    tag,
                    indent(elements.stream()
                            .map(PreConditionElement::toXml)
                            .collect(Collectors.joining("\n")), INDENT),
                    tag);
        }
        return Templates.PRE_CONDITIONS_XML_TEMPLATE.replace("{preConditionElements}", indent(body, INDENT));
    }

    private static String indent(String text, String indent) {
        return text.lines()
                .map(line -> indent + line)
                .collect(Collectors.joining("\n"));
    }
}
