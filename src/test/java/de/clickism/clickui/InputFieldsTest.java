package de.clickism.clickui;

import de.clickism.clickui.elements.input.AbstractField;
import de.clickism.clickui.elements.input.Checkbox;
import de.clickism.clickui.elements.input.NumberField;
import de.clickism.clickui.event.EventState;
import de.clickism.clickui.event.events.MouseButtonEvent;
import de.clickism.clickui.event.events.MouseClickEvent;
import de.clickism.clickui.render.RenderContext;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class InputFieldsTest {

    @Test
    void numberFieldAllowsZeroAndNegativeByDefault() {
        var field = new NumberField();

        field.value("0");
        assertFalse(field.invalid());
        assertEquals(0.0, field.doubleValue());

        field.value("-42.5");
        assertFalse(field.invalid());
        assertEquals(-42.5, field.doubleValue());
    }

    @Test
    void numberFieldValidatorDetectsOutOfRangeAndDisallowedFormats() {
        var field = new NumberField()
            .minValue(0)
            .maxValue(10);

        field.value("5");
        assertFalse(field.invalid());

        field.value("25");
        assertTrue(field.invalid(), "Value above maxValue must be reported as invalid");
        assertEquals(10.0, field.doubleValue());

        field.value("-3");
        assertTrue(field.invalid(), "Value below minValue must be reported as invalid");
        assertEquals(0.0, field.doubleValue());

        var intOnly = new NumberField().allowDecimal(false).allowNegative(false);
        intOnly.value("1.5");
        assertTrue(intOnly.invalid());
        intOnly.value("-2");
        assertTrue(intOnly.invalid());
        intOnly.value("42");
        assertFalse(intOnly.invalid());
    }

    @Test
    void numberFieldHandlesNonFiniteDoubleAndCallback() {
        var field = new NumberField();
        field.focused(true);

        var received = new ArrayList<Double>();
        field.onNumberChanged(received::add);

        assertDoesNotThrow(() -> field.value(Double.NaN));
        assertEquals("", field.value());
        assertDoesNotThrow(() -> field.value(Double.POSITIVE_INFINITY));
        assertEquals("", field.value());

        field.events().fireEvent(new de.clickism.clickui.event.events.CharTypeEvent(field, '5', 0, new EventState()));
        assertEquals("5", field.value());
        assertEquals(List.of(5.0), received);
    }

    @Test
    void abstractFieldAllowsReplacingSelectionAtMaxLength() {
        var field = new TestField().maxLength(5);
        field.focused(true);
        field.insert("hello");
        assertEquals("hello", field.value());
        assertFalse(field.invalid());

        // Select all ("hello") and type "X" -> should replace with "X", not discard input!
        field.selectAll();
        field.insert("X");
        assertEquals("X", field.value());
        assertFalse(field.invalid());
    }

    @Test
    void abstractFieldSelectionAndCursorMovement() {
        var field = new TestField();
        field.focused(true);
        field.insert("abcdef");
        assertEquals(6, field.cursor());

        // Shift+Left 3 times selects "def" (cursor=3, highlight=6)
        field.move(-1, false, true);
        field.move(-1, false, true);
        field.move(-1, false, true);
        assertEquals(3, field.cursor());
        assertEquals(6, field.highlight());
        assertEquals("def", field.selected());

        // Shift+Right once shrinks selection to "ef" (cursor=4, highlight=6) instead of jumping to 6
        field.move(1, false, true);
        assertEquals(4, field.cursor());
        assertEquals(6, field.highlight());
        assertEquals("ef", field.selected());

        // Left without shift collapses selection to its start (4), without moving past it
        field.move(-1, false, false);
        assertEquals(4, field.cursor());
        assertEquals(4, field.highlight());
        assertEquals("", field.selected());

        // Select "ef" again (cursor=6, highlight=4) and press Right without shift -> stays at 6
        field.move(1, false, true);
        field.move(1, false, true);
        assertEquals("ef", field.selected());
        field.move(1, false, false);
        assertEquals(6, field.cursor());
        assertEquals(6, field.highlight());
    }

    @Test
    void abstractFieldNoOpDeletesDoNotFireListenersAndNullValueSafe() {
        var field = new TestField();
        field.focused(true);
        var changes = new AtomicInteger();
        field.onValueChanged(v -> changes.incrementAndGet());

        field.delete(-1); // Empty field backspace -> no change
        field.delete(1);  // Empty field delete -> no change
        assertEquals(0, changes.get());

        field.value(null);
        assertEquals("", field.value());

        field.insert("ab");
        assertEquals(1, changes.get());
        field.delete(1); // Cursor at end, forward delete -> no change
        assertEquals(1, changes.get());
        field.delete(-1); // Backspace deletes 'b' -> fires change
        assertEquals(2, changes.get());
        assertEquals("a", field.value());
    }

    @Test
    void checkboxIgnoresRightClick() {
        var checkbox = new Checkbox();
        var toggled = new AtomicInteger();
        checkbox.onCheckedChange(v -> toggled.incrementAndGet());

        // Right-click should NOT toggle
        var rightClick = new MouseClickEvent(checkbox, 0, 0, MouseButtonEvent.RIGHT_BUTTON, new EventState());
        checkbox.events().fireEvent(rightClick);
        assertFalse(checkbox.checked());
        assertEquals(0, toggled.get());
        assertFalse(rightClick.state().consumed());
    }

    private static class TestField extends AbstractField<TestField> {
        void insert(String s) {
            insertText(s);
        }

        void delete(int dir) {
            deleteText(dir);
        }

        void selectAll() {
            cursorPos = value().length();
            highlightPos = 0;
        }

        void move(int dir, boolean ctrl, boolean shift) {
            moveCursor(dir, ctrl, shift);
        }

        int cursor() {
            return cursorPos;
        }

        int highlight() {
            return highlightPos;
        }

        String selected() {
            return highlightedText();
        }

        @Override
        protected void renderText(RenderContext context, String text, int x, int y, boolean placeholder, String suggestion) {
        }

        @Override
        protected void renderCursor(RenderContext context, int x, int y, boolean inline) {
        }

        @Override
        protected void renderHighlight(RenderContext context, int x, int y, int width) {
        }
    }
}
