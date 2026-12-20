package de.clickism.clickui.elements;

import de.clickism.clickui.UiElement;
import de.clickism.clickui.layout.Axis;
import de.clickism.clickui.render.RenderContext;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;

/**
 * A simple grid layout that arranges its children in a specified number of columns.
 * <p>
 * The axis can be changed to switch between horizontal and vertical layouts.
 */
public class Grid extends UiElement<Grid> {
    private int columns;

    private final List<UiElement<?>> gridChildren = new ArrayList<>();

    /**
     * Creates a new grid layout with the specified number of columns.
     *
     * @param columns the number of columns in the grid (must be positive)
     */
    public Grid(int columns) {
        if (columns <= 0) {
            throw new IllegalArgumentException("Columns must be positive");
        }
        this.columns = columns;
        this.rebuildGrid();
        this.invalidateLayout();
    }

    /**
     * Rebuilds the grid layout based on the current number of columns and rows,
     * and children.
     */
    private void rebuildGrid() {
        super.clear();

        int rowCount = (gridChildren.size() + columns - 1) / columns;
        var rows = new ArrayList<UiElement<?>>(rowCount);

        var axis = this.axis();
        for (int i = 0; i < rowCount; i++) {
            rows.add(
                // Add row
                box()
                    .scrollable(false)
                    .childGap(this.childGap())
                    .axis(axis.isHorizontal()
                        ? Axis.VERTICAL
                        : Axis.HORIZONTAL)
            );
        }

        for (int i = 0; i < gridChildren.size(); i++) {
            int index = i / this.columns;
            rows.get(index).add(gridChildren.get(i));
        }

        for (var row : rows) {
            super.addLast(row);
        }
    }

    /**
     * Sets the number of columns in the grid layout.
     *
     * @param columns the number of columns to set (must be positive)
     * @return this grid instance for method chaining
     */
    public Grid columns(int columns) {
        if (columns <= 0) {
            throw new IllegalArgumentException("Columns must be positive");
        }
        this.columns = columns;
        this.rebuildGrid();
        this.invalidateLayout();
        return this;
    }

    @Override
    public Grid childGap(int childGap) {
        super.childGap(childGap);
        rebuildGrid();
        return this;
    }

    @Override
    public Grid axis(Axis axis) {
        super.axis(axis);
        rebuildGrid();
        return this;
    }

    @Override
    public Grid horizontal() {
        return axis(Axis.HORIZONTAL);
    }

    @Override
    public Grid vertical() {
        return axis(Axis.VERTICAL);
    }

    @Override
    public Grid children(@Nullable UiElement<?>... children) {
        if (children == null) return this;
        return children(Arrays.asList(children));
    }

    @Override
    public Grid children(Collection<UiElement<?>> children) {
        if (children == null) return this;
        var added = false;
        for (var child : children) {
            if (child != null) {
                gridChildren.add(child);
                added = true;
            }
        }
        if (added) {
            rebuildGrid();
        }
        return this;
    }

    @Override
    public Grid addFirst(@Nullable UiElement<?> child) {
        if (child == null) return this;
        gridChildren.add(0, child);
        rebuildGrid();
        return this;
    }

    @Override
    public Grid addLast(@Nullable UiElement<?> child) {
        if (child == null) return this;
        gridChildren.add(child);
        rebuildGrid();
        return this;
    }

    @Override
    public Grid remove(@Nullable UiElement<?> child) {
        if (child == null) return this;
        if (gridChildren.remove(child)) {
            rebuildGrid();
        }
        return this;
    }

    @Override
    public Grid clear() {
        gridChildren.clear();
        return super.clear();
    }

    @Override
    public void render(RenderContext context) {
        // No extra rendering
    }
}
