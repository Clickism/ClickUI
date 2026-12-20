package de.clickism.clickui;

import de.clickism.clickui.style.*;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class StyleAndColorTest implements BaseComponents {

    @Test
    void uiColorDarkenLightenPreserveAlphaAndClamp() {
        var base = UiColor.rgba(100, 200, 50, 0.5f);

        var darkened = base.darken(0.5f);
        assertEquals(50, darkened.red());
        assertEquals(100, darkened.green());
        assertEquals(25, darkened.blue());
        assertEquals(base.alpha(), darkened.alpha(), 0.01f);

        var lightened = base.lighten(0.5f);
        assertEquals(178, lightened.red());
        assertEquals(228, lightened.green());
        assertEquals(153, lightened.blue());
        assertEquals(base.alpha(), lightened.alpha(), 0.01f);

        // Out-of-range channels are clamped instead of overflowing into neighboring channels
        var clampedHigh = UiColor.rgba(300, 400, 500, 2.5f);
        assertEquals(255, clampedHigh.red());
        assertEquals(255, clampedHigh.green());
        assertEquals(255, clampedHigh.blue());
        assertEquals(1.0f, clampedHigh.alpha(), 0.001f);

        var clampedLow = UiColor.rgba(-10, -20, -30, -1.0f);
        assertEquals(0, clampedLow.red());
        assertEquals(0, clampedLow.green());
        assertEquals(0, clampedLow.blue());
        assertEquals(0.0f, clampedLow.alpha(), 0.001f);
    }

    @Test
    void perSideBorderStylesMergeWithoutClobberingOtherSides() {
        var element = box().style(style()
            .borderColorTop(UiColor.RED)
            .whenHovered(style()
                .borderColorBottom(UiColor.BLUE)));

        // Unhovered: top is RED, others default to TRANSPARENT
        var unhoveredColors = element.resolvedStyle().get(StyleProperty.BORDER_COLOR);
        assertEquals(UiColor.RED, unhoveredColors.top());
        assertEquals(UiColor.TRANSPARENT, unhoveredColors.bottom());
        assertEquals(UiColor.TRANSPARENT, unhoveredColors.left());
        assertEquals(UiColor.TRANSPARENT, unhoveredColors.right());

        // Hovered: top stays RED while bottom becomes BLUE
        element.hovered(true);
        var hoveredColors = element.resolvedStyle().get(StyleProperty.BORDER_COLOR);
        assertEquals(UiColor.RED, hoveredColors.top());
        assertEquals(UiColor.BLUE, hoveredColors.bottom());
        assertEquals(UiColor.TRANSPARENT, hoveredColors.left());
        assertEquals(UiColor.TRANSPARENT, hoveredColors.right());
    }

    @Test
    void allSideBorderWithSingleSideOverridePreservesOtherThreeSides() {
        var element = box().style(style()
            .borderColor(UiColor.WHITE)
            .whenHovered(style()
                .borderColorTop(UiColor.RED)));

        element.hovered(true);
        var colors = element.resolvedStyle().get(StyleProperty.BORDER_COLOR);
        assertEquals(UiColor.RED, colors.top());
        assertEquals(UiColor.WHITE, colors.right());
        assertEquals(UiColor.WHITE, colors.bottom());
        assertEquals(UiColor.WHITE, colors.left());
    }

    @Test
    void styleResolveReusesBaseStyleDataWhenNoConditionMatches() {
        var element = box().style(style()
            .backgroundColor(UiColor.BLACK)
            .whenHovered(style().backgroundColor(UiColor.WHITE)));

        var first = element.resolvedStyle();
        var second = element.resolvedStyle();
        assertSame(first, second, "Unmatched conditional style should avoid allocating new StyleData");

        element.hovered(true);
        var hovered = element.resolvedStyle();
        assertNotSame(first, hovered);
        assertEquals(UiColor.WHITE, hovered.get(StyleProperty.BACKGROUND_COLOR));
    }

    @Test
    void cyclicConditionalStyleDoesNotStackOverflow() {
        var cyclic = style().backgroundColor(UiColor.RED);
        cyclic.when(ctx -> true, cyclic);

        var element = box().style(cyclic);
        var resolved = assertDoesNotThrow(element::resolvedStyle);
        assertEquals(UiColor.RED, resolved.get(StyleProperty.BACKGROUND_COLOR));
    }
}
