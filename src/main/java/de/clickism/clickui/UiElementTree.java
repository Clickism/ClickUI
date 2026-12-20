package de.clickism.clickui;

import de.clickism.clickui.elements.Box;
import de.clickism.clickui.layout.LayoutEngine;
import de.clickism.clickui.render.RenderContext;
import de.clickism.clickui.render.TooltipRenderer;
import de.clickism.clickui.util.Util;

/**
 * Represents a tree of UI elements, with a root element and methods to prepare the tree for rendering.
 */
public class UiElementTree {
    private static final LayoutEngine LAYOUT_ENGINE = new LayoutEngine();

    private final UiElement<?> root;

    /**
     * Creates a new ElementTree with the specified root element.
     *
     * @param root the root element of the tree
     */
    public UiElementTree(UiElement<?> root) {
        this.root = root;
    }

    /**
     * Returns the root element of the element tree.
     *
     * @return the root element
     */
    public UiElement<?> root() {
        return root;
    }

    /**
     * Invalidates the layout of the element tree,
     * ensureing that it will be re-laid out during the next render pass.
     */
    public void invalidateLayout() {
        root.invalidateLayout();
    }

    /**
     * Prepares the element tree for rendering by performing a rebuild of components and laying out the elements.
     *
     * @param screenWidth  the width of the screen
     * @param screenHeight the height of the screen
     */
    public void prepareRender(int screenWidth, int screenHeight) {
        // First pass: rebuild components
        Util.preOrder(root, element -> {
            if (!(element instanceof UiComponent<?> component)) return;
            // Rebuild component if needed
            component.rebuildIfNeeded();
        });

        // Second pass: layout elements
        if (root.dirtyLayout()) {
            // Create a screen element wrapper
            var screen = new Box()
                .width(screenWidth)
                .height(screenHeight);
            screen.add(this.root);
            try {
                // Layout the tree
                LAYOUT_ENGINE.layout(screen);
            } finally {
                // Detach root so it remains the true root of the tree
                screen.remove(this.root);
            }
            // Clear dirty state
            root.clearDirtyLayout();
        }
    }

    /**
     * Renders the element tree using the provided render context.
     *
     * @param context the render context to use for rendering
     */
    public void render(RenderContext context) {
        // Render the tree
        // TODO: Add a way to modify render context
        root.renderTree(context);
    }

    /**
     * Renders the tooltip for the deepest hovered element in the tree that has a visible tooltip.
     *
     * @param context the render context to use for rendering tooltips
     */
    public void renderTooltips(RenderContext context) {
        var target = findTooltipTarget(root);
        if (target != null) {
            new TooltipRenderer(target.tooltip(), context).render();
        }
    }

    private UiElement<?> findTooltipTarget(UiElement<?> element) {
        var children = element.children();
        // Reverse list
        for (int i = children.size() - 1; i >= 0; i--) {
            var found = findTooltipTarget(children.get(i));
            if (found != null) {
                return found;
            }
        }
        return element.isTooltipVisible() ? element : null;
    }

    /**
     * Ticks all elements in the tree.
     */
    public void tick() {
        Util.preOrder(root, UiElement::tick);
    }
}
