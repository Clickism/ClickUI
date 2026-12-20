package de.clickism.clickui.elements.input;

import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.function.Consumer;

/**
 * A UI element that allows users to input numbers.
 * It supports optional decimal and negative number input.
 */
public class NumberField extends Field<NumberField> {

    private boolean allowDecimal = true;
    private boolean allowNegative = true;

    private double maxValue = Double.MAX_VALUE;
    private double minValue = -Double.MAX_VALUE;

    private Consumer<Double> onNumberChanged = value -> {};

    /**
     * Creates a new NumberField instance.
     */
    public NumberField() {
        super();
        // Filter only numbers
        this.filterInput(string -> {
            var allowed = "0-9";
            if (allowNegative) {
                allowed += "-";
            }
            if (allowDecimal) {
                allowed += ".,";
            }
            return string.replaceAll("[^" + allowed + "]", "");
        });
        // Set validator to check if the input is a valid number
        this.validator(this::isValid);
        this.onValueChanged(value -> {
            var parsed = parseValue();
            if (parsed != null) {
                onNumberChanged.accept(parsed);
            }
        });
    }

    /**
     * Sets a callback to be invoked when the number in the field changes.
     *
     * @param onNumberChanged the callback to be invoked when the number changes
     * @return the current instance of NumberField
     */
    public NumberField onNumberChanged(Consumer<Double> onNumberChanged) {
        this.onNumberChanged = onNumberChanged;
        return this;
    }

    /**
     * Sets the value of the NumberField to the specified double value.
     *
     * @param value the double value to set
     * @return the current instance of NumberField
     */
    public NumberField value(double value) {
        this.value(formatValue(value));
        return this;
    }

    /**
     * Formats the given double value to a string representation without trailing zeros.
     *
     * @param value the double value to format
     * @return the formatted string representation of the value
     */
    private String formatValue(double value) {
        if (Double.isNaN(value) || Double.isInfinite(value)) {
            return "";
        }
        return BigDecimal.valueOf(value)
            .stripTrailingZeros()
            .toPlainString();
    }

    /**
     * Checks if the given string is a valid number according to the current settings.
     *
     * @param string the string to validate
     * @return true if the string is a valid number, false otherwise
     */
    private boolean isValid(String string) {
        if (string.isEmpty()) {
            return true;
        }
        if (!allowDecimal && (string.indexOf('.') >= 0 || string.indexOf(',') >= 0)) {
            return false;
        }
        var raw = parseRawValue(string);
        if (raw == null) {
            return false;
        }
        if (!allowNegative && raw < 0) {
            return false;
        }
        // Check if between bounds (using unclamped raw value)
        return raw >= minValue && raw <= maxValue;
    }

    /**
     * Sets whether decimal numbers are allowed in the input.
     *
     * @param allowDecimal whether to allow decimal numbers
     * @return the current instance
     */
    public NumberField allowDecimal(boolean allowDecimal) {
        this.allowDecimal = allowDecimal;
        return this;
    }

    /**
     * Sets whether negative numbers are allowed in the input.
     *
     * @param allowNegative whether to allow negative numbers
     * @return the current instance
     */
    public NumberField allowNegative(boolean allowNegative) {
        this.allowNegative = allowNegative;
        return this;
    }

    /**
     * Sets the minimum value allowed for the input.
     *
     * @param minValue the minimum value
     * @return the current instance
     */
    public NumberField minValue(double minValue) {
        this.minValue = minValue;
        return this;
    }

    /**
     * Sets the maximum value allowed for the input.
     *
     * @param maxValue the maximum value
     * @return the current instance
     */
    public NumberField maxValue(double maxValue) {
        this.maxValue = maxValue;
        return this;
    }

    /**
     * Parses the given string as an unclamped Double.
     *
     * @param string the string to parse
     * @return parsed value or null if invalid
     */
    private @Nullable Double parseRawValue(String string) {
        try {
            var fixed = string.replace(',', '.');
            var parsed = Double.parseDouble(fixed);
            if (Double.isNaN(parsed) || Double.isInfinite(parsed)) {
                return null;
            }
            return parsed;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /**
     * Parses the current value of the input field as a Double, clamped to [minValue, maxValue].
     *
     * @return parsed value or null if invalid
     */
    private @Nullable Double parseValue() {
        var parsed = parseRawValue(this.value());
        if (parsed == null) {
            return null;
        }
        return Mth.clamp(parsed, minValue, maxValue);
    }

    /**
     * Gets the current value of the input field as a double.
     *
     * @return the current value as a double, or 0.0 if the value is invalid
     */
    public double doubleValue() {
        var value = parseValue();
        if (value == null) {
            return 0.0;
        }
        return value;
    }

    /**
     * Gets the current value of the input field as an Optional Double.
     *
     * @return an optional containing the current value as a Double
     */
    public Optional<Double> optionalDoubleValue() {
        return Optional.ofNullable(parseValue());
    }

    /**
     * Gets the current value of the input field as an int.
     *
     * @return the current value as an int, or 0 if the value is invalid
     */
    public int intValue() {
        return (int) this.doubleValue();
    }

    /**
     * Gets the current value of the input field as an Optional Integer.
     *
     * @return an optional containing the current value as an Integer
     */
    public Optional<Integer> optionalIntValue() {
        return optionalDoubleValue().map(Double::intValue);
    }

    /**
     * Gets the current value of the input field as a float.
     *
     * @return the current value as a float, or 0.0f if the value is invalid
     */
    public float floatValue() {
        return (float) this.doubleValue();
    }

    /**
     * Gets the current value of the input field as an Optional Float.
     *
     * @return an optional containing the current value as a Float
     */
    public Optional<Float> optionalFloatValue() {
        return optionalDoubleValue().map(Double::floatValue);
    }
}
