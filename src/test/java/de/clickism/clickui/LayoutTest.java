package de.clickism.clickui;

import de.clickism.clickui.elements.Grid;
import de.clickism.clickui.elements.Image;
import de.clickism.clickui.layout.*;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class LayoutTest implements BaseComponents {

    private final LayoutEngine engine = new LayoutEngine();

    @Test
    void growPreservesMinMaxRegardlessOfCallOrder() {
        var boxA = box().maxWidth(200).minWidth(50).growWidth();
        var boxB = box().growWidth().maxWidth(200).minWidth(50);

        assertEquals(Sizing.Type.GROW, boxA.width().type());
        assertEquals(50, boxA.width().min());
        assertEquals(200, boxA.width().max());
        assertEquals(boxB.width(), boxA.width());

        var root = box().width(400).height(100).horizontal().children(boxA);
        engine.layout(root);
        assertEquals(200, boxA.bounds().width());
    }

    @Test
    void wrappedHorizontalContainerDoesNotCorruptWidthOrAddPhantomGap() {
        var c1 = box().width(60).height(40);
        var c2 = box().width(60).height(40);
        var c3 = box().width(60).height(40);

        // Available inner width is 150 -> c1 (60) + gap (10) + c2 (60) = 130 fits on line 1;
        // c3 (60) wraps to line 2 with NO leading gap (so line 2 mainSize is 60, not 70).
        var container = box()
            .horizontal()
            .width(150)
            .wrapChildren(true)
            .childGap(10)
            .mainAlign(Align.END)
            .children(c1, c2, c3);

        engine.layout(container);

        // Width must stay 150
        assertEquals(150, container.bounds().width());
        // Two lines of height 40 + 10 gap = 90
        assertEquals(90, container.bounds().height());
        // Line 1 right-aligned in 150: remaining = 150 - 130 = 20 -> c1 at x=20, c2 at x=90
        assertEquals(20, c1.bounds().x());
        assertEquals(90, c2.bounds().x());
        // Line 2 right-aligned in 150: remaining = 150 - 60 = 90 -> c3 at x=90
        assertEquals(90, c3.bounds().x());
        assertEquals(50, c3.bounds().y());
    }

    @Test
    void wrappedContainerRespectsMaxHeight() {
        var container = box()
            .horizontal()
            .width(100)
            .maxHeight(50)
            .wrapChildren(true)
            .childGap(10)
            .children(
                box().size(60),
                box().size(60)
            );

        engine.layout(container);
        assertEquals(50, container.bounds().height());
    }

    @Test
    void leadingAbsoluteChildDoesNotInjectPhantomGap() {
        var abs = box().absolute(5, 5).size(10);
        var first = box().size(30);
        var second = box().size(30);

        var container = box()
            .horizontal()
            .width(100)
            .childGap(10)
            .mainAlign(Align.START)
            .children(abs, first, second);

        engine.layout(container);

        assertEquals(5, abs.bounds().x());
        assertEquals(0, first.bounds().x());
        assertEquals(40, second.bounds().x());
    }

    @Test
    void horizontalScrollableBoxDoesNotShrinkChildrenVertically() {
        var tallChild = box().width(50).height(300);
        var scrollBox = box()
            .horizontal()
            .scrollable(true)
            .width(200)
            .height(100)
            .children(tallChild);

        engine.layout(scrollBox);
        assertEquals(300, tallChild.bounds().height());
    }

    @Test
    void centeredScrollableBoxDoesNotPushOverflowingContentAboveOrigin() {
        var tallChild = box().width(50).height(300);
        var scrollBox = box()
            .vertical()
            .scrollable(true)
            .alignCenter()
            .width(200)
            .height(100)
            .children(tallChild);

        engine.layout(scrollBox);
        assertTrue(tallChild.bounds().y() >= scrollBox.bounds().y(),
            "Overflowing child y=" + tallChild.bounds().y() + " should not be above container y=" + scrollBox.bounds().y());
    }

    @Test
    void overflowingScrollableBoxPushesGrowWidthContentAsideForScrollbar() {
        var child = box().growWidth().height(300);
        var scrollBox = box()
            .vertical()
            .scrollable(true)
            .padding(8)
            .width(200)
            .height(100)
            .children(child);

        engine.layout(scrollBox);

        // User-facing padding is unchanged
        assertEquals(Padding.create(8), scrollBox.padding());
        // Available width: 200 - 8 (left) - 8 (right) - 6 (scrollbar) = 178
        assertEquals(178, child.bounds().width());
        assertEquals(8, child.bounds().x());
        // Child right edge (186) + right padding (8) = 194 == scrollbar start (200 - 6)
        assertEquals(194, child.bounds().x() + child.bounds().width() + scrollBox.padding().right());
    }

    @Test
    void nonOverflowingScrollableBoxDoesNotReserveScrollbarSpace() {
        var child = box().growWidth().height(50);
        var scrollBox = box()
            .vertical()
            .scrollable(true)
            .padding(8)
            .width(200)
            .height(100)
            .children(child);

        engine.layout(scrollBox);

        // Full inner width: 200 - 16 = 184
        assertEquals(184, child.bounds().width());
    }

    @Test
    void overflowingScrollableBoxShiftsAlignedChildrenLeftOfScrollbar() {
        var endChild = box().width(50).height(300);
        var endScrollBox = box()
            .vertical()
            .scrollable(true)
            .crossAlign(Align.END)
            .width(200)
            .height(100)
            .children(endChild);

        engine.layout(endScrollBox);

        // Right edge of end-aligned child should sit flush against scrollbar (200 - 6 = 194)
        assertEquals(144, endChild.bounds().x());
        assertEquals(194, endChild.bounds().x() + endChild.bounds().width());

        var centeredChild = box().width(50).height(300);
        var centeredScrollBox = box()
            .vertical()
            .scrollable(true)
            .crossAlign(Align.CENTER)
            .width(200)
            .height(100)
            .children(centeredChild);

        engine.layout(centeredScrollBox);

        // Centered in 194px: (194 - 50) / 2 = 72
        assertEquals(72, centeredChild.bounds().x());
    }

    @Test
    void overflowingFitWidthScrollableBoxExpandsForScrollbar() {
        var child = box().width(50).height(300);
        var scrollBox = box()
            .vertical()
            .scrollable(true)
            .height(100)
            .children(child);

        engine.layout(scrollBox);

        // Container expands from 50 to 56 so the 6px scrollbar doesn't cover the child
        assertEquals(56, scrollBox.bounds().width());
        assertEquals(50, child.bounds().width());
        assertEquals(0, child.bounds().x());
    }

    @Test
    void overflowingHorizontalScrollableBoxPushesContentAsideForScrollbar() {
        var child = box().growWidth().height(300);
        var scrollBox = box()
            .horizontal()
            .scrollable(true)
            .width(200)
            .height(100)
            .children(child);

        engine.layout(scrollBox);

        assertEquals(194, child.bounds().width());
    }

    @Test
    void scrollableBoxReclaimsScrollbarSpaceWhenNoLongerOverflowing() {
        var child = box().growWidth().height(300);
        var scrollBox = box()
            .vertical()
            .scrollable(true)
            .width(200)
            .height(100)
            .children(child);

        engine.layout(scrollBox);
        assertEquals(194, child.bounds().width());

        // Shrink child so it no longer overflows, then re-layout
        child.height(50);
        engine.layout(scrollBox);
        assertEquals(200, child.bounds().width());
    }

    @Test
    void nestedScrollableBoxesEachReserveScrollbarSpace() {
        var innerChild = box().growWidth().height(300);
        var innerScroll = box()
            .vertical()
            .scrollable(true)
            .growWidth()
            .height(150)
            .children(innerChild);
        var outerScroll = box()
            .vertical()
            .scrollable(true)
            .width(200)
            .height(100)
            .children(innerScroll);

        engine.layout(outerScroll);

        // Outer reserves 6px -> inner gets 194px; inner reserves 6px -> innerChild gets 188px
        assertEquals(194, innerScroll.bounds().width());
        assertEquals(188, innerChild.bounds().width());
    }

    @Test
    void uiElementTreePrepareRenderDetachesTemporaryScreenWrapper() {
        var root = box().grow();
        var tree = new UiElementTree(root);

        tree.prepareRender(800, 600);

        assertNull(root.parent(), "Root should be detached from temporary screen wrapper after layout");
        assertSame(root, root.root());
        assertFalse(root.dirtyLayout());
        assertEquals(800, root.bounds().width());
        assertEquals(600, root.bounds().height());
    }

    @Test
    void gridValidationClearAndRebuild() {
        assertThrows(IllegalArgumentException.class, () -> new Grid(0));
        assertThrows(IllegalArgumentException.class, () -> new Grid(-2));

        var g = grid(2);
        assertThrows(IllegalArgumentException.class, () -> g.columns(0));

        var a = box().size(10);
        var b = box().size(10);
        var c = box().size(10);
        g.children(a, b, c).childGap(6);

        assertEquals(2, g.children().size()); // 2 rows
        assertEquals(6, g.children().get(0).childGap());

        // addFirst prepends before existing elements
        var first = box().size(10);
        g.addFirst(first);
        assertSame(first, g.children().get(0).children().get(0));

        // clear() must also clear internal gridChildren so old children don't come back
        g.clear();
        assertTrue(g.children().isEmpty());
        var fresh = box().size(10);
        g.add(fresh);
        assertEquals(1, g.children().size());
        assertEquals(1, g.children().get(0).children().size());
        assertSame(fresh, g.children().get(0).children().get(0));
    }

    @Test
    void imageKeepAspectRatioWorksOnFirstLayoutPass() {
        //? if >= 1.21.1 {
        var texture = Identifier.withDefaultNamespace("textures/block/stone.png");
        //?} else
        //var texture = Identifier.tryParse("textures/block/stone.png");
        var img = new Image(texture, 64, 32)
            .keepAspectRatio(true);

        var root = box().width(200).height(200).children(img);
        engine.layout(root);

        assertEquals(64, img.bounds().width());
        assertEquals(32, img.bounds().height());

        // Zero-dimension image should not divide by zero
        var emptyImg = new Image(texture, 0, 0)
            .keepAspectRatio(true);
        assertEquals(Size.ZERO, emptyImg.intrinsicSize());
    }

    @Test
    void imageKeepAspectRatioFitsInsideSmallerFixedContainerWithoutOverflow() {
        //? if >= 1.21.1 {
        var texture = Identifier.withDefaultNamespace("textures/block/stone.png");
        //?} else
        //var texture = Identifier.tryParse("textures/block/stone.png");

        // Wide image (192x64, 3:1) inside a 45x45 box with padding(2) -> inner 41x41
        var wide = new Image(texture, 192, 64)
            .grow()
            .maxWidth(45)
            .maxHeight(45)
            .keepAspectRatio(true);
        var wideBox = box().size(45).padding(2).children(wide);
        engine.layout(wideBox);
        assertEquals(41, wide.bounds().width());
        assertEquals(41, wide.bounds().height());
        var wideDraw = wide.imageBounds();
        assertEquals(41, wideDraw.width());
        assertEquals(14, wideDraw.height());
        assertTrue(wideDraw.x() >= 2 && wideDraw.x() + wideDraw.width() <= 43);
        assertTrue(wideDraw.y() >= 2 && wideDraw.y() + wideDraw.height() <= 43);

        // Tall image (64x192, 1:3) inside a 45x45 box with padding(2) -> inner 41x41
        var tall = new Image(texture, 64, 192)
            .grow()
            .maxWidth(45)
            .maxHeight(45)
            .keepAspectRatio(true);
        var tallBox = box().size(45).padding(2).children(tall);
        engine.layout(tallBox);
        assertEquals(41, tall.bounds().width());
        assertEquals(41, tall.bounds().height());
        var tallDraw = tall.imageBounds();
        assertEquals(14, tallDraw.width());
        assertEquals(41, tallDraw.height());
        assertTrue(tallDraw.x() >= 2 && tallDraw.x() + tallDraw.width() <= 43);
        assertTrue(tallDraw.y() >= 2 && tallDraw.y() + tallDraw.height() <= 43);

        // Square image (128x128) inside a 45x45 box with padding(2) -> inner 41x41
        var square = new Image(texture, 128, 128)
            .grow()
            .maxWidth(45)
            .maxHeight(45)
            .keepAspectRatio(true);
        var squareBox = box().size(45).padding(2).children(square);
        engine.layout(squareBox);
        assertEquals(41, square.bounds().width());
        assertEquals(41, square.bounds().height());
        assertEquals(new Rect(2, 2, 41, 41), square.imageBounds());
    }

    @Test
    void imageKeepAspectRatioFitsInGrowWidthPanelAndRelayoutsCleanly() {
        //? if >= 1.21.1 {
        var texture = Identifier.withDefaultNamespace("textures/block/stone.png");
        //?} else
        //var texture = Identifier.tryParse("textures/block/stone.png");

        // Simulates darkBoxOutlined().maxWidth(120).padding(4) -> inner 112 -> ImageWithPicker.growWidth().padding(2) -> inner 108
        var wide = new Image(texture, 256, 64)
            .grow()
            .maxWidth(112)
            .maxHeight(112)
            .keepAspectRatio(true);
        var picker = box().growWidth().padding(2).children(wide);
        var panel = box().maxWidth(120).padding(4).growWidth().children(picker);
        var root = box().width(400).height(300).children(panel);

        engine.layout(root);
        assertEquals(120, panel.bounds().width());
        assertEquals(112, picker.bounds().width());
        assertEquals(108, wide.bounds().width());
        assertEquals(27, wide.bounds().height());
        assertEquals(31, picker.bounds().height());

        // Re-layout inside a narrower root (80px -> panel 80 -> picker 72 -> wide 68)
        root.width(80);
        engine.layout(root);
        assertEquals(80, panel.bounds().width());
        assertEquals(72, picker.bounds().width());
        assertEquals(68, wide.bounds().width());
        assertEquals(17, wide.bounds().height());
    }

    @Test
    void imageRespectsExplicitMaxWidthEvenWithoutKeepAspectRatio() {
        //? if >= 1.21.1 {
        var texture = Identifier.withDefaultNamespace("textures/block/stone.png");
        //?} else
        //var texture = Identifier.tryParse("textures/block/stone.png");

        var img = new Image(texture, 128, 64).maxWidth(40);
        var root = box().width(200).height(200).children(img);
        engine.layout(root);

        assertEquals(40, img.bounds().width());
        assertEquals(64, img.bounds().height());
    }

    @Test
    void rectIsEmptyHandlesZeroAndNegativeDimensions() {
        assertTrue(Rect.ZERO.isEmpty());
        assertTrue(new Rect(0, 0, -5, 10).isEmpty());
        assertTrue(new Rect(0, 0, 10, -5).isEmpty());
        assertTrue(new Rect(0, 0, -5, -5).isEmpty());
        assertFalse(new Rect(0, 0, 1, 1).isEmpty());
    }
}
