package de.clickism.clickui.elements;

import de.clickism.clickui.UiColor;
import de.clickism.clickui.util.Util;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

/**
 * A simple UI element that represents a header with a title and level.
 */
public class Header extends Text {
    private final Component text;

    private @Nullable Boolean bold;
    private @Nullable Boolean underline;
    private @Nullable ChatFormatting color;

    /**
     * Creates a new Header element with the specified title and level.
     *
     * @param text  The title of the header.
     * @param level The level of the header (1-6), which determines the font size and padding.
     */
    public Header(Component text, int level) {
        super(text);
        this.text = text;
        float fontScale;
        switch (level) {
            // TODO: Refactor padding to be more visible
            case 1 -> {
                fontScale = 2.0f;
                bold(true);
                padding(em(0.67f), 0);
            }
            case 2 -> {
                fontScale = 1.5f;
                bold(true);
                padding(em(0.83f), 0);
            }
            case 3 -> {
                fontScale = 1.17f;
                bold(true);
                padding(em(1f), 0);
            }
            case 4 -> {
                fontScale = 1.0f;
                bold(true);
                padding(em(1.33f), 0);
            }
            case 5 -> {
                fontScale = 1.0f;
                underline(true);
                this.style(style().textColor(UiColor.GRAY));
                padding(em(1.33f), 0);
            }
            case 6 -> {
                fontScale = 0.83f;
                underline(true);
                this.style(style().textColor(UiColor.GRAY));
                padding(em(1.67f), 0);
            }
            default -> {
                throw new IllegalArgumentException("Header level must be between 1 and 6");
            }
        }
        this.style(style().fontScale(fontScale));
    }

    private int em(float multiplier) {
        return (int) (Util.font().lineHeight * multiplier);
    }

    public Header bold(boolean bold) {
        this.bold = bold;
        updateStyledText();
        return this;
    }

    public Header underline(boolean underline) {
        this.underline = underline;
        updateStyledText();
        return this;
    }

    public Header color(@Nullable ChatFormatting color) {
        this.color = color;
        updateStyledText();
        return this;
    }

    private void updateStyledText() {
        var styled = text.copy().withStyle(s -> {
            if (bold != null) {
                s = s.withBold(bold);
            }
            if (underline != null) {
                s = s.withUnderlined(underline);
            }
            if (color != null) {
                s = s.withColor(color);
            }
            return s;
        });
        super.content(styled);
    }
}
