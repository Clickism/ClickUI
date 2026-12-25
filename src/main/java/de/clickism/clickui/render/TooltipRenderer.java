package de.clickism.clickui.render;

import de.clickism.clickui.UiElement;
import de.clickism.clickui.UiElementTree;
import de.clickism.clickui.UiScreenHandler;
import net.minecraft.client.gui.screens.inventory.tooltip.TooltipRenderUtil;

/**
 * Renders a tooltip element at the mouse position, ensuring it is displayed above other UI elements.
 */
public class TooltipRenderer {
    private final UiElementTree tooltip;
    private final RenderContext context;

    /**
     * Creates a new TooltipRenderer for the specified tooltip element and render context.
     * The tooltip should either be already layed out, or be marked as dirty/invalidated.
     *
     * @param tooltip The tooltip element to render.
     * @param context The render context.
     */
    public TooltipRenderer(UiElement<?> tooltip, RenderContext context) {
        this.tooltip = new UiElementTree(tooltip);
        this.context = context;
    }

    /**
     * Renders the tooltip at the current mouse position.
     */
    public void render() {
        var screen = context.screen() != null
            ? context.screen()
            : UiScreenHandler.current();
        if (screen == null) return;

        // Prepare the tooltip for rendering
        tooltip.prepareRender(screen.width, screen.height);

        // Render at the mouse position
        var offset = TooltipRenderUtil.MOUSE_OFFSET;
        // Calculate the position of the tooltip
        double tooltipX = context.mouseX() + offset;
        double tooltipY = context.mouseY() + offset;

        // Adjust position if tooltip goes off-screen and clamp to >= 0
        var bounds = tooltip.root().bounds();
        if (tooltipX + bounds.width() + offset > screen.width) {
            tooltipX = Math.max(0, screen.width - bounds.width() - offset);
        }
        if (tooltipY + bounds.height() + offset > screen.height) {
            tooltipY = Math.max(0, screen.height - bounds.height() - offset);
        }

        // Render the tooltip at the calculated position in a new stratum so it appears above all UI elements
        var graphics = context.graphics();
        graphics.push();
        try {
            graphics.nextStratum();
            graphics.translate((float) tooltipX, (float) tooltipY);

            // Render background with padding
            graphics.tooltipBackground(bounds, null);
            // Render tooltip content
            tooltip.render(context);
        } finally {
            graphics.pop();
        }
    }
}
