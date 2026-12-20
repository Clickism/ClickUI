package de.clickism.clickui.elements;

import com.mojang.blaze3d.systems.RenderSystem;
import de.clickism.clickui.UiColor;
import de.clickism.clickui.UiElement;
import de.clickism.clickui.layout.Padding;
import de.clickism.clickui.layout.Rect;
import de.clickism.clickui.layout.Size;
import de.clickism.clickui.render.RenderContext;
import de.clickism.clickui.render.ScaledTextRenderer;
import de.clickism.clickui.render.UiGraphics;
import de.clickism.clickui.style.Border;
import de.clickism.clickui.style.StyleData;
import de.clickism.clickui.style.StyleProperty;
import de.clickism.clickui.util.Util;
import de.clickism.clickui.util.versioning.VersionUtil;
import net.minecraft.network.chat.Component;

//? if >= 26.1
import net.minecraft.client.renderer.RenderPipelines;

/**
 * A simple UI element that can be clicked and displays a label.
 */
public class Button extends UiElement<Button> {
    private static final int DEFAULT_HEIGHT = 20;
    private static final Padding DEFAULT_PADDING = Padding.create(4, 8);

    /**
     * The label to display on the button.
     */
    private Component label;

    /**
     * Whether to render the button's background. If false, the default background won't be rendered
     */
    private boolean defaultBackground = true;
    private float displayOffsetX = 0;

    /**
     * Creates a new Button element with the specified label.
     *
     * @param label the label to display on the button
     */
    public Button(Component label) {
        this.label = label;
        // Adjust default padding
        // TODO: Fix default pading? why these values
        this.padding(DEFAULT_PADDING);
        this.style(style()
            .whenHovered(style()
                .borderColor(UiColor.WHITE)
                .borderPosition(Border.Position.CENTER))
            .whenDisabled(style()
                .textColor(UiColor.rgb(0xAAAAAA))));
        // Play down sound on left click
        this.onClick(event -> {
            if (event.isLeftClick()) {
                Util.playDownSound();
            }
        });
    }

    /**
     * Creates a new Button element with the specified label as a String.
     *
     * @param label the label to display on the button
     */
    public Button(String label) {
        this(Component.literal(label));
    }

    /**
     * Returns the label of the button.
     *
     * @return the label of the button
     */
    public Component label() {
        return this.label;
    }

    /**
     * Sets the label of the button.
     *
     * @param label the label to set
     * @return this button instance for chaining
     */
    public Button label(Component label) {
        this.label = label;
        this.invalidateLayout();
        return this;
    }

    /**
     * Sets the label of the button from a String.
     *
     * @param label the label to set
     * @return this button instance for chaining
     */
    public Button label(String label) {
        return label(Component.literal(label));
    }

    /**
     * Sets the button's overlay color.
     *
     * @param color the color to set as the overlay, with 0.4f alpha for semi-transparency
     * @return this button instance for chaining
     */
    public Button buttonColor(UiColor color) {
        this.style(style()
            .overlayColor(color.alpha(0.4f)));
        return this;
    }

    /**
     * Sets whether to render the button's default background.
     *
     * @param defaultBackground true to render the default background, false otherwise
     * @return this button instance for chaining
     */
    public Button defaultBackground(boolean defaultBackground) {
        this.defaultBackground = defaultBackground;
        return this;
    }

    @Override
    public Size intrinsicSize() {
        var fontScale = resolvedStyle().get(StyleProperty.FONT_SCALE);
        var defaultInnerHeight = DEFAULT_HEIGHT - DEFAULT_PADDING.vertical();
        var scaledHeight = (int) Math.ceil(Util.font().lineHeight * fontScale);
        var height = Math.max(defaultInnerHeight, scaledHeight);
        var width = (int) Math.ceil(Util.font().width(label) * fontScale);
        return new Size(width, height);
    }

    @Override
    public void renderElement(RenderContext context) {
        super.renderElement(context);
        // Render text on top of outline
        renderText(context);
    }

    @Override
    public void render(RenderContext context) {
        // Render default background
        if (defaultBackground) {
            renderBackground(context);
        }
    }

    private void renderText(RenderContext context) {
        var style = resolvedStyle();
        var fontScale = style.get(StyleProperty.FONT_SCALE);
        var renderer = new ScaledTextRenderer(context);
        var bounds = this.bounds();
        var scissorPadding = 2;
        var textWidth = renderer.measureWidth(label, fontScale);
        var shownWidth = Math.max(0, bounds.width() - scissorPadding * 2);

        scrollTextIfNeeded(textWidth, shownWidth);

        var graphics = context.graphics();
        var scissorBounds = graphics.scissorBounds(this);
        var scissorRect = new Rect(
            scissorBounds.x() + scissorPadding,
            scissorBounds.y(),
            Math.max(0, scissorBounds.width() - scissorPadding * 2),
            scissorBounds.height()
        );

        graphics.withScissor(scissorRect, () -> graphics.withAlpha(style.get(StyleProperty.ALPHA), () -> {
            graphics.translate(-displayOffsetX, 0);
            // Center the label vertically and horizontally
            var textHeight = renderer.measureHeight(fontScale);
            var textX = textWidth > shownWidth
                ? bounds.x() + scissorPadding
                : (int) (bounds.x() + (bounds.width() - textWidth) / 2);
            var textY = (int) (bounds.y() + (bounds.height() - textHeight) / 2) + 1;

            // Respect text color from style
            var color = style.get(StyleProperty.TEXT_COLOR).color();
            var overlay = style.get(StyleProperty.OVERLAY_COLOR);

            if (overlay != null && overlay.alpha() > 0f) {
                // Render default text
                renderer.render(label, textX, textY, fontScale, color, true);
                // Render shadow with lower alpha to match shadow color to outline color
                var shadowColor = overlay.alpha(0.4f).color();
                renderer.render(label, textX + 1, textY + 1, fontScale, shadowColor, false);
                // Render text again to ensure it's on top of the shadow
                renderer.render(label, textX, textY, fontScale, color, false);
            } else {
                // Render default text
                renderer.render(label, textX, textY, fontScale, color, true);
            }
        }));
    }

    private void scrollTextIfNeeded(float textWidth, int shownWidth) {
        if (textWidth <= shownWidth) {
            displayOffsetX = 0;
            return;
        }

        var scrollWidth = textWidth - shownWidth;

        var time = System.currentTimeMillis() / 1000.0;
        var period = Math.max(scrollWidth * 0.25, 3.0);

        var progress = Math.sin(
            (Math.PI / 2.0) *
            Math.cos((Math.PI * 2.0) * time / period)
        ) / 2.0 + 0.5;

        displayOffsetX = (float) (scrollWidth * progress);
    }

    private void renderBackground(RenderContext context) {
        var graphics = context.graphics();
        var bounds = this.bounds();
        if (bounds.width() < 2 || bounds.height() < 2) {
            return; // Avoid division by zero or rendering issues if bounds are empty
        }
        // Override render to enable blending for semi-transparent textures
        //? if < 26.1 {
        /*RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        *///?}
        // Render button texture
        var sprite = VersionUtil.buttonSprite(disabled());
        try {
            graphics.renderSpriteSliced(sprite, bounds.x(), bounds.y(), bounds.width(), bounds.height());
        } catch (Exception ignored) {
        }
        // Revert blending
        //? if < 26.1
        //RenderSystem.disableBlend();
    }
}
