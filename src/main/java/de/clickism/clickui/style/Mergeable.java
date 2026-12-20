package de.clickism.clickui.style;

/**
 * Represents a style property value that supports partial merging with an overriding value.
 *
 * @param <T> the self type of the mergeable value
 */
public interface Mergeable<T> {
    /**
     * Merges the given overriding value onto this base value, preserving parts of this value
     * that are unset in {@code override}.
     *
     * @param override the overriding value to merge on top of this value
     * @return the merged value
     */
    T merge(T override);
}
