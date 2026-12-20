package de.clickism.clickui.elements;

import de.clickism.clickui.UiElement;
import de.clickism.clickui.Wrappable;
import de.clickism.clickui.layout.Size;
import de.clickism.clickui.render.RenderContext;
import de.clickism.clickui.render.ScaledTextRenderer;
import de.clickism.clickui.style.StyleProperty;
import de.clickism.clickui.util.Util;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import net.minecraft.util.Mth;

import java.util.List;

/**
 * A simple UI element used for displaying text.
 */
public class Text extends UiElement<Text> implements Wrappable {
    /**
     * The text to displaY.
     */
    private Component text;
    /**
     * The unwrapped lines of text, only split on line breaks.
     */
    private List<FormattedText> unwrappedLines;
    /**
     * The wrapped lines of text, split on line breaks and wrapping.
     */
    private List<FormattedText> lines;
    /**
     * The alignment of the text within.
     */
    private Align align = Align.LEFT;

    /**
     * Creates a new Text element with the specified text.
     *
     * @param text The text to display.
     */
    public Text(Component text) {
        this.content(text);
    }

    /**
     * Sets the text of the Text element.
     *
     * @param text The text to display.
     * @return The current Text element instance.
     */
    public Text content(Component text) {
        this.text = text;
        this.unwrappedLines = Util.font()
            .getSplitter()
            .splitLines(text, Integer.MAX_VALUE, Style.EMPTY);
        this.lines = this.unwrappedLines;
        this.invalidateLayout();
        return this;
    }

    /**
     * Sets the text of the Text element using a String.
     *
     * @param text The text to display.
     * @return The current Text element instance.
     */
    public Text content(String text) {
        return this.content(Component.literal(text));
    }

    /**
     * Sets the text alignment of the Text element.
     *
     * @param align The alignment to set for the text.
     * @return The current Text element instance.
     */
    public Text alignText(Align align) {
        this.align = align;
        this.invalidateLayout();
        return this;
    }

    /**
     * Sets the text alignment of the Text element to left.
     *
     * @return The current Text element instance.
     */
    public Text alignTextLeft() {
        return alignText(Align.LEFT);
    }

    /**
     * Sets the text alignment of the Text element to center.
     *
     * @return The current Text element instance.
     */
    public Text alignTextCenter() {
        return alignText(Align.CENTER);
    }

    /**
     * Sets the text alignment of the Text element to right.
     *
     * @return The current Text element instance.
     */
    public Text alignTextRight() {
        return alignText(Align.RIGHT);
    }

    @Override
    public Size intrinsicSize() {
        var fontScale = this.resolvedStyle().get(StyleProperty.FONT_SCALE);
        var width = unwrappedLines.stream()
                        .mapToDouble(line -> Util.font().width(line))
                        .max()
                        .orElse(0) * fontScale;
        var height = Util.font().lineHeight * fontScale * lines.size();
        // Ceil the size to ensure it fits within the bounds
        return new Size((int) Math.ceil(width), (int) Math.ceil(height));
    }

    @Override
    public Size defaultMinSize() {
        // Minecraft's split lines can keep breaking characters down to individual characters
        // So the min width can always go down to 0
        var minWidth = 0;

        // Calculate the minimum height based on the font's line height and the font scale
        var fontScale = this.resolvedStyle().get(StyleProperty.FONT_SCALE);
        var lineHeight = Util.font().lineHeight;
        var minHeight = (int) Math.ceil(lineHeight * fontScale);

        // Add padding to the minimum size
        minWidth += this.padding().horizontal();
        minHeight += this.padding().vertical();

        return new Size(minWidth, minHeight);
    }

    @Override
    public void wrap(int maxWidth) {
        var font = Util.font();
        var fontScale = this.resolvedStyle().get(StyleProperty.FONT_SCALE);
        if (fontScale <= 0f) {
            fontScale = 1.0f;
        }
        if (maxWidth <= 0) {
            this.lines = this.unwrappedLines;
        } else {
            var scaledMaxWidth = Math.max(1, Mth.floor((float) maxWidth / fontScale));
            this.lines = font
                .getSplitter()
                .splitLines(text, scaledMaxWidth, Style.EMPTY);
        }
        // Calculate new height
        var height = font.lineHeight * fontScale * lines.size();
        height += this.padding().vertical();
        // Update bounds with new height
        this.bounds(this.bounds().withHeight((int) Math.ceil(height)));
    }

    @Override
    public void render(RenderContext context) {
        // Align text within padding and bounds
        var x = this.bounds().x() + this.padding().left();
        float y = this.bounds().y() + this.padding().top();
        var renderer = new ScaledTextRenderer(context);
        var style = this.resolvedStyle();
        var fontScale = style.get(StyleProperty.FONT_SCALE);
        var color = style.get(StyleProperty.TEXT_COLOR);

        var charLines = Language.getInstance().getVisualOrder(lines);
        var lineHeight = renderer.measureHeight(fontScale);

        // Render each line
        for (var line : charLines) {
            // Align text based on the specified alignment
            var width = renderer.measureWidth(line, fontScale);
            var space = this.bounds().width() - this.padding().horizontal() - width;
            var lineX = x;
            switch (align) {
                case CENTER -> lineX = (int) (x + space / 2);
                case RIGHT -> lineX = (int) (x + space);
                case LEFT -> {
                    // No adjustment needed for left alignment
                }
            }
            // Render text
            renderer.render(line, lineX, Math.round(y), fontScale, color.color());
            y += lineHeight;
        }
    }

    /**
     * Text alignment enum.
     */
    public enum Align {
        LEFT,
        CENTER,
        RIGHT
    }
}
