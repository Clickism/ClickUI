package de.clickism.clickui.layout;

import de.clickism.clickui.UiElement;
import de.clickism.clickui.Wrappable;
import de.clickism.clickui.util.Util;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * The LayoutEngine class is responsible for laying out the elements in a UI hierarchy based on their sizing and
 * layout axis. It calculates the sizes and positions of each element and its children, taking into account padding,
 * child gaps, and sizing types (fixed, fit, or grow).
 */
// TODO: Fix alignment of wrapped elements is wrong in the first pass, because width not updated? i thnk?
public class LayoutEngine {
    /**
     * Lays out the given root element and its children based on their sizing and layout axis.
     *
     * @param root the root element to layout
     */
    public void layout(UiElement<?> root) {
        // Reset any layout-derived state (e.g. reserved scrollbar space)
        Util.preOrder(root, UiElement::resetLayoutState);
        // Set the root element's position to (0, 0)
        root.bounds(root.bounds().withPosition(0, 0));

        boolean needsRelayout;
        do {
            // Measure intrinsic widths
            measureIntrinsicWidths(root);
            // Grow widths of elements with GROW sizing
            growOrShrinkWidths(root);
            // Wrap elements that implement Wrappable
            wrapElements(root);
            // Measure intrinsic heights
            measureIntrinsicHeights(root);
            // Grow heights of elements with GROW sizing
            growOrShrinkHeights(root);

            needsRelayout = updateLayoutAfterMeasure(root);
        } while (needsRelayout);

        // Calculate positions
        calculatePositions(root, 0, 0);
    }

    private boolean updateLayoutAfterMeasure(UiElement<?> element) {
        boolean changed = element.updateLayoutAfterMeasure();
        for (var child : element.children()) {
            if (updateLayoutAfterMeasure(child)) {
                changed = true;
            }
        }
        return changed;
    }

    /**
     * Measures the intrinsic sizes of the given element and its children based on their sizing and layout axis.
     *
     * @param element the element to measure
     */
    private void measureIntrinsicWidths(UiElement<?> element) {
        measureIntrinsicSize(element, true, false);
    }

    /**
     * Measures the intrinsic sizes of the given element and its children based on their sizing and layout axis.
     *
     * @param element the element to measure
     */
    private void measureIntrinsicHeights(UiElement<?> element) {
        measureIntrinsicSize(element, false, true);
    }

    /**
     * Recursively measures the sizes of the given element
     * and its children based on their sizing and layout axis.
     *
     * @param element the element to measure
     */
    private void measureIntrinsicSize(UiElement<?> element, boolean measureWidth, boolean measureHeight) {
        // First measure the sizes of the children
        for (var child : element.children()) {
            measureIntrinsicSize(child, measureWidth, measureHeight);
        }

        // Fit the element size to its children and layout axis
        Size intrinsic = element.intrinsicSize();
        // Use intrinsic size of the element and add padding to it
        int width = intrinsic.width();
        int height = intrinsic.height();

        for (UiElement<?> child : element.layoutChildren()) {
            // Use calculated size of children
            var bounds = child.bounds();
            int childWidth = bounds.width();
            int childHeight = bounds.height();

            // Add child size to parent size based on layout axis
            if (element.axis().isHorizontal()) {
                width += childWidth;
                height = Math.max(height, childHeight);
            } else {
                width = Math.max(width, childWidth);
                height += childHeight;
            }
        }

        // Add padding to the calculated size
        var padding = element.effectivePadding();
        width += padding.horizontal();
        height += padding.vertical();

        // Add child gap
        if (element.axis().isHorizontal()) {
            width += element.totalChildGap();
        } else {
            height += element.totalChildGap();
        }

        // Clamp the calculated size to the element's min and max sizes
        // This also handles fixed sizes, as min and max sizes are equal for fixed sizing
        var min = element.effectiveMinSize();
        var max = element.effectiveMaxSize();
        width = clampSize(width, min.width(), max.width());
        height = clampSize(height, min.height(), max.height());

        // Set the measured size to the element
        if (measureWidth) {
            element.bounds(element.bounds().withWidth(width));
        }
        if (measureHeight) {
            element.bounds(element.bounds().withHeight(height));
        }

        // If not wrapChildren, don't check heights again
        if (!element.wrapChildren()) return;

        // Wrap elements and update cross size if needed
        if (element.axis().isHorizontal() && measureHeight) {
            var lines = wrapChildrenIfNeeded(element);
            var totalLineCross = totalLineCross(element, lines);
            var newHeight = intrinsic.height() + padding.vertical() + totalLineCross;
            height = clampSize(Math.max(height, newHeight), min.height(), max.height());
            element.bounds(element.bounds().withHeight(height));
        } else if (!element.axis().isHorizontal() && measureWidth) {
            var lines = wrapChildrenIfNeeded(element);
            var totalLineCross = totalLineCross(element, lines);
            var newWidth = intrinsic.width() + padding.horizontal() + totalLineCross;
            width = clampSize(Math.max(width, newWidth), min.width(), max.width());
            element.bounds(element.bounds().withWidth(width));
        }
    }

    /**
     * Measures the sizes of the given element and its children based on their sizing and layout axis.
     *
     * @param element the element to measure
     */
    private void growOrShrinkWidths(UiElement<?> element) {
        growOrShrinkSize(element, true, false);
    }

    /**
     * Measures the sizes of the given element and its children based on their sizing and layout axis.
     *
     * @param element the element to measure
     */
    private void growOrShrinkHeights(UiElement<?> element) {
        growOrShrinkSize(element, false, true);
    }

    /**
     * Grows the sizes of the given element and its children based on their sizing and layout axis.
     *
     * @param element the element to grow
     */
    private void growOrShrinkSize(UiElement<?> element, boolean measureWidth, boolean measureHeight) {
        Util.preOrder(element, parent -> {
            if (parent.axis().isHorizontal()) {
                if (measureWidth) {
                    growOrShrinkMainChildren(parent);
                }
                if (measureHeight) {
                    growOrShrinkCrossChildren(parent);
                }
            } else {
                if (measureHeight) {
                    growOrShrinkMainChildren(parent);
                }
                if (measureWidth) {
                    growOrShrinkCrossChildren(parent);
                }
            }
        });
    }

    /**
     * Distributes the remaining main space to the children of the given element
     * that have a GROW sizing in the axis direction.
     *
     * @param parent the parent element whose children will receive the remaining main space
     */
    private void growOrShrinkMainChildren(UiElement<?> parent) {
        var axis = parent.axis();

        // Calculate remaining axis space
        int remainingMain = parent.bounds().mainSize(axis);
        remainingMain -= parent.effectivePadding().mainPadding(axis);
        remainingMain -= parent.totalChildGap();
        remainingMain -= totalChildrenMainSize(parent);

        if (remainingMain > 0) {
            growMainChildren(parent, remainingMain);
        } else if (remainingMain < 0) {
            shrinkMainChildren(parent, remainingMain);
        }
    }

    /**
     * Grows the sizes of the children of the given element based on their sizing and layout axis.
     *
     * @param parent         the parent element whose children will be grown
     * @param remainingSpace the remaining main space to distribute to the children
     */
    private void growMainChildren(UiElement<?> parent, int remainingSpace) {
        var axis = parent.axis();
        var horizontal = axis.isHorizontal();
        // Distribute remaining axis space to children
        var growChildren = getGrowableChildren(parent);
        // Grow elements
        while (remainingSpace > 0 && !growChildren.isEmpty()) {
            var extremes = ListExtremes.ofElements(growChildren, axis);
            var smallest = extremes.smallest();
            var secondSmallest = extremes.secondSmallest();

            int axisToAdd;
            if (secondSmallest == null) {
                // All children same size, distribute remaining space evenly
                axisToAdd = Math.max(1, remainingSpace / growChildren.size());
            } else {
                // Grow smallest one's size to match second smallest
                axisToAdd = secondSmallest - smallest;
                int equalShare = remainingSpace / growChildren.size();
                equalShare = Math.max(1, equalShare); // At least add 1
                axisToAdd = Math.min(axisToAdd, equalShare);
            }
            // Don't add more than remaining space
            axisToAdd = Math.min(remainingSpace, axisToAdd);

            var atMaxSize = new ArrayList<UiElement<?>>();
            var progressed = false;

            for (var child : growChildren) {
                int main = child.bounds().mainSize(axis);
                if (main != smallest) continue;
                // Grow smallest boxes by width to add
                var max = child.effectiveMaxSize();
                if (horizontal) {
                    int width = child.bounds().width() + axisToAdd;
                    if (width >= max.width()) {
                        width = max.width();
                        // Can't grow this child anymore
                        atMaxSize.add(child);
                    }
                    child.bounds(child.bounds().withWidth(width));
                } else {
                    int height = child.bounds().height() + axisToAdd;
                    if (height >= max.height()) {
                        height = max.height();
                        // Can't grow this child anymore
                        atMaxSize.add(child);
                    }
                    child.bounds(child.bounds().withHeight(height));
                }
                int added = child.bounds().mainSize(axis) - main;
                if (added > 0) {
                    progressed = true;
                }
                remainingSpace -= added;
                if (remainingSpace <= 0) {
                    break;
                }
            }

            // Remove children that can't be grown anymore
            growChildren.removeAll(atMaxSize);
            if (!progressed && atMaxSize.isEmpty()) {
                break;
            }
        }
    }

    /**
     * Returns a mutable list of the children of the given parent element
     * that can grow in the axis direction based on their sizing.
     *
     * @param parent the parent element whose children will be checked
     */
    private List<UiElement<?>> getGrowableChildren(UiElement<?> parent) {
        Function<UiElement<?>, Sizing> mapper = parent.axis().isHorizontal()
            ? UiElement::width
            : UiElement::height;
        return parent.children()
            .stream()
            .filter(child -> mapper.apply(child).isGrow()
                             && child.positioning().affectsLayout())
            .collect(Collectors.toCollection(ArrayList::new));
    }

    /**
     * Shrinks the sizes of the given element and its children based on their sizing and layout axis.
     *
     * @param parent         the parent element whose children will be shrunk
     * @param remainingSpace the remaining main space to shrink
     */
    private void shrinkMainChildren(UiElement<?> parent, int remainingSpace) {
        var axis = parent.axis();
        if (!parent.shrinkChildrenIfOverflowing(axis)) {
            // Don't shrink children if the parent doesn't allow it
            return;
        }

        if (parent.wrapChildren()) {
            // Don't shrink if we wrap children
            return;
        }

        var shrinkChildren = getShrinkableChildren(parent);
        // Shrink elements
        while (remainingSpace < 0 && !shrinkChildren.isEmpty()) {
            var extremes = ListExtremes.ofElements(shrinkChildren, axis);
            var largest = extremes.largest();
            var secondLargest = extremes.secondLargest();

            int axisToRemove;
            if (secondLargest == null) {
                // All children same size, distribute remaining space evenly
                axisToRemove = Math.max(1, -remainingSpace / shrinkChildren.size());
            } else {
                // Shrink largest one's size to match second largest
                axisToRemove = largest - secondLargest;
                int equalShare = -remainingSpace / shrinkChildren.size();
                equalShare = Math.max(1, equalShare); // At least remove 1
                axisToRemove = Math.min(axisToRemove, equalShare);
            }
            // Don't remove more than remaining space
            axisToRemove = Math.min(-remainingSpace, axisToRemove);

            var atMinSize = new ArrayList<UiElement<?>>();
            var progressed = false;
            for (var child : shrinkChildren) {
                int oldMain = child.bounds().mainSize(axis);
                if (oldMain != largest) continue;
                // Shrink largest boxes by width to remove
                if (axis.isHorizontal()) {
                    int width = child.bounds().width() - axisToRemove;
                    if (width <= child.effectiveMinSize().width()) {
                        width = child.effectiveMinSize().width();
                        // Can't shrink this child anymore
                        atMinSize.add(child);
                    }
                    child.bounds(child.bounds().withWidth(width));
                } else {
                    int height = child.bounds().height() - axisToRemove;
                    if (height <= child.effectiveMinSize().height()) {
                        height = child.effectiveMinSize().height();
                        // Can't shrink this child anymore
                        atMinSize.add(child);
                    }
                    child.bounds(child.bounds().withHeight(height));
                }
                int removed = oldMain - child.bounds().mainSize(axis);
                if (removed > 0) {
                    progressed = true;
                }
                remainingSpace += removed;
                if (remainingSpace >= 0) {
                    break;
                }
            }

            // Remove children that can't be shrunk anymore
            shrinkChildren.removeAll(atMinSize);
            if (!progressed && atMinSize.isEmpty()) {
                break;
            }
        }
    }

    /**
     * Returns a mutable list of the children of the given parent element
     * that can shrink in the axis direction based on their sizing.
     *
     * @param parent the parent element whose children will be checked
     */
    private List<UiElement<?>> getShrinkableChildren(UiElement<?> parent) {
        var axis = parent.axis();
        return parent.children()
            .stream()
            .filter(child -> child.effectiveMinSize().mainSize(axis) < child.bounds().mainSize(axis)
                             && child.positioning().affectsLayout())
            .collect(Collectors.toCollection(ArrayList::new));
    }

    /**
     * Distributes the remaining cross space to the children of the given element
     * that have a GROW sizing in the cross axis.
     *
     * @param parent the parent element whose children will receive the remaining cross space
     */
    private void growOrShrinkCrossChildren(UiElement<?> parent) {
        var axis = parent.axis();
        var allowShrinkCross = parent.shrinkChildrenIfOverflowing(axis.opposite());

        // Calculate remaining cross space
        var totalCross = Math.max(0, parent.bounds().crossSize(axis) - parent.effectivePadding().crossPadding(axis));

        // Grow or shrink all children
        for (var child : parent.layoutChildren()) {
            var max = child.effectiveMaxSize();
            var min = child.effectiveMinSize();

            int cross = child.bounds().crossSize(axis);

            boolean canGrow = child.crossSizing(axis).isGrow();
            boolean canShrink = allowShrinkCross && child.effectiveMinSize().crossSize(axis) < child.bounds().crossSize(axis);

            if (cross < totalCross && !canGrow) {
                // Can't grow this child, skip it
                continue;
            }

            if (cross > totalCross && !canShrink) {
                // Can't shrink this child, skip it
                continue;
            }

            // Set to the total cross size, clamped to the child's min and max sizes
            if (axis.isHorizontal()) {
                int height = clampSize(totalCross, min.height(), max.height());
                child.bounds(child.bounds().withHeight(height));
            } else {
                int width = clampSize(totalCross, min.width(), max.width());
                child.bounds(child.bounds().withWidth(width));
            }
        }
    }

    /**
     * Calculates the positions of the given element and its children based on their layout axis and padding.
     *
     * @param element the element to calculate positions for
     * @param x       the x position to start laying out the element
     * @param y       the y position to start laying out the element
     */
    private void calculatePositions(UiElement<?> element, int x, int y) {
        if (element.positioning().type() == Positioning.Type.ABSOLUTE) {
            // Absolute positioning, use the specified position
            x = element.positioning().x();
            y = element.positioning().y();
        }
        if (element.positioning().type() == Positioning.Type.RELATIVE) {
            // Relative positioning, offset from the parent's position
            var parent = element.parent();
            if (parent != null) {
                x = parent.bounds().x() + element.positioning().x();
                y = parent.bounds().y() + element.positioning().y();
            }
        }
        // Set the position of the element
        element.bounds(element.bounds().withPosition(x, y));

        // Put children into lines
        var lines = wrapChildrenIfNeeded(element);

        // Calculate position of children based on layout axis and padding
        var horizontal = element.axis().isHorizontal();
        var padding = element.effectivePadding();
        // Set up starting positions
        int currentMain = horizontal
            ? x + padding.left()
            : y + padding.top();
        int currentCross = horizontal
            ? y + padding.top()
            : x + padding.left();

        // Total cross size of all lines, including gaps between lines
        int lineGaps = Math.max(0, lines.size() - 1) * element.childGap();
        int totalLineCrossSize = lines.stream()
            .mapToInt(line -> line.crossSize)
            .sum();
        totalLineCrossSize += lineGaps; // Add gaps between lines

        // Position all lines one by one
        for (var line : lines) {
            // Align main axis
            int childMain = currentMain + mainOffsetToAlign(element, line);

            int gap = element.childGap();

            for (var child : line.children) {
                // Align cross axis
                int childCross = currentCross + crossOffsetToAlign(element, child, totalLineCrossSize, line.crossSize);

                // Position the child
                if (horizontal) {
                    calculatePositions(child, childMain, childCross);
                    // Only increment the current position if the child affects layout
                    if (child.positioning().affectsLayout()) {
                        childMain += child.bounds().width() + gap;
                    }
                } else {
                    calculatePositions(child, childCross, childMain);
                    // Only increment the current position if the child affects layout
                    if (child.positioning().affectsLayout()) {
                        childMain += child.bounds().height() + gap;
                    }
                }
            }

            // Move to next line
            currentCross += line.crossSize + gap; // Use same gap vertically
        }
    }

    /**
     * Calculates the offset needed to align the children of an element
     * inside the given line based on its main alignment.
     *
     * @param parent the parent element
     * @param line   the line to calculate offset for
     * @return the offset
     */
    private int mainOffsetToAlign(UiElement<?> parent, Line line) {
        int lineSize = line.mainSize;
        int available = parent.axis().isHorizontal()
            ? parent.bounds().width() - parent.effectivePadding().horizontal()
            : parent.bounds().height() - parent.effectivePadding().vertical();

        int remaining = available - lineSize;
        if (parent.clipsChildren() && remaining < 0) {
            // Avoid pushing overflowing scrollable content above/left of scroll origin 0
            remaining = 0;
        }

        return (int) (remaining * parent.mainAlign().factor());
    }

    /**
     * Calculates the offset needed to align a child element within its parent element
     * based on the parent's cross alignment and the available cross-axis space.
     *
     * @param parent             the parent element
     * @param child              the child element to align
     * @param totalLineCrossSize the total cross size of all lines in the parent element
     * @return the offset needed to align the child element within the parent element
     */
    private int crossOffsetToAlign(UiElement<?> parent, UiElement<?> child, int totalLineCrossSize, int lineCrossSize) {
        int childSize = parent.axis().isHorizontal()
            ? child.bounds().height()
            : child.bounds().width();

        int available = parent.axis().isHorizontal()
            ? parent.bounds().height() - parent.effectivePadding().vertical()
            : parent.bounds().width() - parent.effectivePadding().horizontal();

        var crossRemaining = available - totalLineCrossSize;
        if (parent.clipsChildren() && crossRemaining < 0) {
            crossRemaining = 0;
        }

        // Calculate aligned line start
        var lineStart = crossRemaining * parent.crossAlign().factor();

        // Align the child within the line based on the parent's cross alignment
        var childOffset = (lineCrossSize - childSize) * parent.crossAlign().factor();

        return (int) (lineStart + childOffset);
    }

    /**
     * A record to hold the smallest, second smallest, largest, and second-largest values in a list of integers.
     *
     * @param smallest       the smallest value in the list
     * @param secondSmallest the second-smallest value in the list, or null if there is no second smallest value
     * @param largest        the largest value in the list
     * @param secondLargest  the second-largest value in the list, or null if there is no second largest value
     */
    private record ListExtremes(
        Integer smallest,
        @Nullable Integer secondSmallest,
        Integer largest,
        @Nullable Integer secondLargest
    ) {
        /**
         * Calculates the list extremes of the given list of elements based on their sizes
         * in the specified layout axis.
         *
         * @param elements the list of elements
         * @param axis     the layout axis to consider for size comparison
         * @return list extremes
         * @throws IllegalArgumentException if the list of elements is empty
         */
        static ListExtremes ofElements(List<UiElement<?>> elements, Axis axis) {
            var sizes = elements.stream()
                .mapToInt(element -> element.bounds().mainSize(axis))
                .boxed()
                .toList();
            return of(sizes);
        }

        /**
         * Calculates the list extremes of the given list of integers.
         *
         * @param list the list of integers
         * @return list extremes
         * @throws IllegalArgumentException if the list is empty
         */
        static ListExtremes of(List<Integer> list) {
            if (list.isEmpty()) {
                throw new IllegalArgumentException("List must not be empty");
            }
            int smallest = Integer.MAX_VALUE;
            Integer secondSmallest = null;
            int largest = Integer.MIN_VALUE;
            Integer secondLargest = null;

            for (int value : list) {
                if (value < smallest) {
                    secondSmallest = smallest == Integer.MAX_VALUE
                        ? null
                        : smallest;
                    smallest = value;
                } else if (value > smallest && (secondSmallest == null || value < secondSmallest)) {
                    secondSmallest = value;
                }

                if (value > largest) {
                    secondLargest = largest == Integer.MIN_VALUE
                        ? null
                        : largest;
                    largest = value;
                } else if (value < largest && (secondLargest == null || value > secondLargest)) {
                    secondLargest = value;
                }
            }

            return new ListExtremes(smallest, secondSmallest, largest, secondLargest);
        }
    }

    /**
     * Calculates the total main size of the children of the given parent element
     *
     * @param parent the parent element
     * @return the total main size of the children
     */
    private static int totalChildrenMainSize(UiElement<?> parent) {
        var axis = parent.axis();
        return parent.layoutChildren().stream()
            .mapToInt(child -> child.bounds().mainSize(axis))
            .sum();
    }

    /**
     * A class representing a line of elements in a layout, used for wrapping children.
     */
    private static class Line {
        private final List<UiElement<?>> children = new ArrayList<>();
        private int layoutChildCount = 0;
        private int mainSize = 0;
        private int crossSize = 0;
    }

    /**
     * Wraps the children of the given parent element into lines if needed.
     * <p>
     * If the parent element does not have <code>wrapChildren</code> set to true,
     * returns a single line containing all children.
     *
     * @param parent the parent element
     * @return the list of lines
     */
    private static List<Line> wrapChildrenIfNeeded(UiElement<?> parent) {
        var axis = parent.axis();
        // Maximum main size for a line
        int maxMainSize = parent.bounds().mainSize(axis) - parent.effectivePadding().mainPadding(axis);

        List<Line> lines = new ArrayList<>();
        Line line = new Line();

        // Iterate over children and put them into a line
        var children = parent.children();
        for (var child : children) {
            if (!child.positioning().affectsLayout()) {
                // Just add so it gets layed out, but don't change size or layoutChildCount
                line.children.add(child);
                continue;
            }

            int mainSize = child.bounds().mainSize(axis);
            int crossSize = child.bounds().crossSize(axis);

            // First layout child on a line has no gap before it
            var gap = line.layoutChildCount == 0
                ? 0
                : parent.childGap();

            var newLineSize = line.mainSize + gap + mainSize;
            // Check if we need to wrap to a new line
            var lineFull = newLineSize > maxMainSize && line.layoutChildCount > 0;
            if (lineFull && parent.wrapChildren()) {
                // Finalize current line
                lines.add(line);
                // Start a new line with no leading gap
                line = new Line();
                gap = 0;
            }

            // Add the child to the current line
            line.children.add(child);
            line.layoutChildCount++;
            line.mainSize += gap + mainSize;
            line.crossSize = Math.max(line.crossSize, crossSize);
        }

        // Add the last line if it has children
        if (!line.children.isEmpty()) {
            lines.add(line);
        }

        return lines;
    }

    private static int clampSize(int value, int min, int max) {
        if (min > max) {
            return min;
        }
        return Mth.clamp(value, min, max);
    }

    private int totalLineCross(UiElement<?> element, List<Line> lines) {
        int lineGaps = Math.max(0, lines.size() - 1) * element.childGap();
        int totalLineCrossSize = lines.stream()
            .mapToInt(line -> line.crossSize)
            .sum();
        totalLineCrossSize += lineGaps; // Add gaps between lines
        return totalLineCrossSize;
    }

    /**
     * Wraps the text of the given element if it implements the Wrappable interface.
     * <p>
     * This method is called recursively for all child elements.
     *
     * @param element the element to wrap
     */
    private void wrapElements(UiElement<?> element) {
        if (element instanceof Wrappable wrappable) {
            int maxWidth = element.bounds().width()
                           - element.effectivePadding().horizontal();
            if (maxWidth > 0) {
                wrappable.wrap(maxWidth);
            }
        }

        // Recursively wrap children
        for (var child : element.children()) {
            wrapElements(child);
        }
    }
}
