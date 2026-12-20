package de.clickism.clickui;

import com.mojang.blaze3d.platform.InputConstants;
import de.clickism.clickui.elements.input.AbstractField;
import de.clickism.clickui.event.Event;
import de.clickism.clickui.event.EventState;
import de.clickism.clickui.event.HitTester;
import de.clickism.clickui.event.events.*;
import de.clickism.clickui.util.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

//? if >= 26.1 {
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.CharacterEvent;
//?}

/**
 * A screen that handles hovered elements and all events,
 * and propagates them to the element tree.
 */
public abstract class UiEventHandler extends Screen {
    /**
     * Keep track of the hovered element
     */
    private @Nullable UiElement<?> hoveredElement = null;
    /**
     * Keep track of the focused element
     */
    private @Nullable UiElement<?> focusedElement = null;
    private final HitTester hitTester = new HitTester();

    private final UiElement<?> root;
    private final DragTracker dragTracker;

    private final Set<Integer> pressedKeys = new HashSet<>();

    /**
     * Constructs a new UiEventHandler with the specified title and root element.
     *
     * @param component the title of the screen
     * @param root      the root element of the UI hierarchy
     */
    protected UiEventHandler(Component component, UiElement<?> root) {
        super(component);
        this.root = root;
        this.dragTracker = new DragTracker(root);
    }

    @Override
    public void added() {
        super.added();
        syncFocusState();
        updateTextInputState();
    }

    @Override
    public void removed() {
        super.removed();
        pressedKeys.clear();
        dragTracker.clear();

        // Handle SDL input
        //? if >=26.3
        Minecraft.getInstance().onTextInputFocusChange(this, false);
    }

    /**
     * Returns the root element managed by this event handler.
     *
     * @return the root element
     */
    protected UiElement<?> rootElement() {
        return root;
    }

    /**
     * Updates the hovered element and its state.
     *
     * @param element the element that is currently hovered, or null if no element is hovered
     */
    private void hoveredElement(@Nullable UiElement<?> element) {
        // Update hovered state
        if (hoveredElement != null && hoveredElement != element) {
            hoveredElement.state().hovered(false);
        }
        hoveredElement = element;
        if (hoveredElement != null) {
            hoveredElement.state().hovered(true);
        }
    }

    /**
     * Returns the currently hovered element, or null if no element is hovered.
     *
     * @return the currently hovered element, or null if no element is hovered
     */
    protected @Nullable UiElement<?> hoveredElement() {
        return hoveredElement;
    }

    /**
     * Returns the currently focused element, or null if no element is focused.
     *
     * @return the currently focused element, or null if no element is focused
     */
    public @Nullable UiElement<?> focusedElement() {
        return focusedElement;
    }

    /**
     * Checks whether the given element is still attached to this handler's root tree.
     */
    private boolean isAttached(@Nullable UiElement<?> element) {
        return element != null && element.root() == this.root;
    }

    /**
     * Synchronizes {@link #focusedElement} with the current element tree.
     * <p>
     * Clears focus if the focused element was detached (e.g., by a component rebuild) or disabled,
     * and adopts an element that was programmatically marked {@code focused(true)} before attachment.
     */
    protected void syncFocusState() {
        if (focusedElement != null) {
            if (!isAttached(focusedElement) || focusedElement.disabled() || !focusedElement.focused()) {
                var old = focusedElement;
                old.state().focused(false);
                focusedElement = null;
                updateTextInputState();
            }
        }
        if (focusedElement == null) {
            UiElement<?>[] preFocused = {null};
            Util.preOrder(root, element -> {
                if (preFocused[0] == null && element.focused() && !element.disabled()) {
                    preFocused[0] = element;
                }
            });
            if (preFocused[0] != null) {
                focusedElement = preFocused[0];
                updateTextInputState();
            }
        } else {
            // Keep SDL text input area / active state in sync while focused
            updateTextInputArea();
        }
    }

    /**
     * Checks whether the element (or any ancestor) or the tree globally accepts character input.
     */
    private boolean acceptsTextInput(@Nullable UiElement<?> element) {
        if (element != null && !element.disabled()) {
            UiElement<?> current = element;
            while (current != null) {
                if (current instanceof AbstractField<?> || current.events().hasListeners(CharTypeEvent.class)) {
                    return true;
                }
                current = current.parent();
            }
        }
        boolean[] hasGlobal = {false};
        Util.preOrder(root, el -> {
            if (!hasGlobal[0] && el.globalEvents().hasListeners(CharTypeEvent.class)) {
                hasGlobal[0] = true;
            }
        });
        return hasGlobal[0];
    }

    /**
     * Updates SDL text input state on Minecraft >= 26.3 based on whether text input is currently accepted.
     */
    private void updateTextInputState() {
        //? if >=26.3 {
        var active = acceptsTextInput(focusedElement);
        if (active) {
            updateTextInputArea();
        }
        Minecraft.getInstance().onTextInputFocusChange(this, active);
        //?}
    }

    /**
     * Updates the SDL IME text input area to the focused element's render bounds on Minecraft >= 26.3.
     */
    private void updateTextInputArea() {
        //? if >=26.3 {
        if (focusedElement != null && !focusedElement.bounds().isEmpty()) {
            var rect = focusedElement.renderBounds();
            Minecraft.getInstance().textInputManager().setTextInputArea(
                rect.x(),
                rect.y(),
                rect.x() + rect.width(),
                rect.y() + rect.height()
            );
        }
        //?}
    }

    /**
     * Updates the hovered state of the elements based on the current mouse position.
     *
     * @param mouseX the x-coordinate of the mouse
     * @param mouseY the y-coordinate of the mouse
     */
    protected void updateHoverState(int mouseX, int mouseY) {
        if (hoveredElement != null && !isAttached(hoveredElement)) {
            hoveredElement.state().hovered(false);
            hoveredElement = null;
        }
        var hit = hitTester.hitTest(root, mouseX, mouseY);
        var target = hit != null ? hit.target() : null;

        if (hoveredElement != target) {
            var previous = hoveredElement;
            // Mouse exit event
            if (previous != null) {
                previous.events().fireEvent(
                    new MouseExitEvent(previous, mouseX, mouseY, new EventState())
                );
            }
            // Update hovered state before firing enter event
            hoveredElement(target);
            // Mouse enter event
            if (target != null) {
                target.events().fireEvent(
                    new MouseEnterEvent(target, mouseX, mouseY, new EventState())
                );
            }
        }
    }

    /**
     * Updates the focused state of the elements based on the currently focused element.
     *
     * @param element the element that is currently focused, or null if no element is focused
     * @param x       the x-coordinate of the mouse
     * @param y       the y-coordinate of the mouse
     */
    protected void updateFocusState(@Nullable UiElement<?> element, int x, int y) {
        if (element != null && element.disabled()) {
            element = null;
        }
        if (focusedElement == element) {
            // Already focused on this element; ensure SDL text input is still active if needed
            updateTextInputState();
            return;
        }
        var previous = focusedElement;
        if (previous != null) {
            previous.state().focused(false);
        }
        focusedElement = element;
        if (previous != null) {
            // Send exit event with the element that lost focus
            previous.propagateEventUp(new FocusExitEvent(previous, x, y, new EventState()));
        }
        if (focusedElement != null) {
            focusedElement.state().focused(true);
            // Send enter event
            focusedElement.propagateEventUp(new FocusEnterEvent(focusedElement, x, y, new EventState()));
        }
        updateTextInputState();
    }

    //~ if < 26.1 'extractRenderState' -> 'render' {

    @Override
    public void extractRenderState(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY, float delta) {
        super.extractRenderState(guiGraphics, mouseX, mouseY, delta);
        // Update element states first
        syncFocusState();
        updateHoverState(mouseX, mouseY);
    }

    //~}

    /**
     * Fires a mouse event to the currently hovered element (if any) and then globally.
     *
     * @param event the mouse event to fire
     * @return true if the event was consumed or dispatched to a hovered element, false otherwise
     */
    private boolean fireMouseEvent(Event event) {
        var handled = false;
        if (hoveredElement != null && !hoveredElement.disabled()) {
            // Fire event to the hovered element
            hoveredElement.propagateEventUp(event);
            handled = true;
        }
        if (!event.state().consumed()) {
            root.propagateEventDownGlobal(event);
        }
        return handled || event.state().consumed();
    }

    /**
     * Fires a key event to the currently focused element (if any) and then globally.
     *
     * @param event the key event to fire
     * @return true if the event was consumed, false otherwise
     */
    private boolean fireKeyEvent(Event event) {
        syncFocusState();
        if (focusedElement != null && !focusedElement.disabled()) {
            // Fire event to the focused element
            focusedElement.propagateEventUp(event);
        }
        if (!event.state().consumed()) {
            root.propagateEventDownGlobal(event);
        }
        return event.state().consumed();
    }

    //~ if < 26.1 'MouseButtonEvent screenEvent' -> 'double mouseX, double mouseY, int button'
    //~ if >= 26.1 'unwrapEvent();' -> 'int mouseX = (int) screenEvent.x(); int mouseY = (int) screenEvent.y(); int button = screenEvent.button();' {

    @Override
    public boolean mouseClicked(
        MouseButtonEvent screenEvent
        //? if >= 26.1
        ,boolean doubleClick
    ) {
        int mouseX = (int) screenEvent.x(); int mouseY = (int) screenEvent.y(); int button = screenEvent.button();

        // Hit-test at exact click coordinates so fast clicks don't use stale hover state
        updateHoverState((int) mouseX, (int) mouseY);
        var focusTarget = (hoveredElement != null && !hoveredElement.disabled())
            ? hoveredElement
            : null;
        updateFocusState(focusTarget, (int) mouseX, (int) mouseY);

        var event = new MouseClickEvent(hoveredElement, (int) mouseX, (int) mouseY, button, new EventState());
        if (fireMouseEvent(event)) {
            if (hoveredElement == null || hoveredElement.disabled()) return true;
            // Start dragging
            dragTracker.start(hoveredElement, mouseX, mouseY, button);
            return true;
        }

        return false;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent screenEvent) {
        int mouseX = (int) screenEvent.x(); int mouseY = (int) screenEvent.y(); int button = screenEvent.button();

        updateHoverState((int) mouseX, (int) mouseY);
        var event = new MouseReleaseEvent(hoveredElement, (int) mouseX, (int) mouseY, button, new EventState());
        var fired = fireMouseEvent(event);

        // End dragging
        dragTracker.end(mouseX, mouseY, button);

        return fired;
    }

    @Override
    public boolean mouseScrolled(
        double mouseX, double mouseY,
        //? if >= 1.21.1
        double horizontalDelta,
        double delta
    ) {
        updateHoverState((int) mouseX, (int) mouseY);
        // Fire to all
        var event = new MouseScrollEvent(hoveredElement, (int) mouseX, (int) mouseY, delta, new EventState());
        return fireMouseEvent(event);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent screenEvent, double dragX, double dragY) {
        int mouseX = (int) screenEvent.x(); int mouseY = (int) screenEvent.y(); int button = screenEvent.button();

        return dragTracker.drag(mouseX, mouseY, dragX, dragY, button);
    }
    
    //~}

    //~ if < 26.1 'KeyEvent screenEvent' -> 'int code, int scanCode, int modifiers'
    //~ if >= 26.1 && <26.3 'unwrapEvent();' -> 'int code = screenEvent.key(); int scanCode = screenEvent.scancode(); int modifiers = screenEvent.modifiers();'
    //~ if >= 26.3 'unwrapEvent();' -> 'int code = screenEvent.key(); int scanCode = screenEvent.keycode(); int modifiers = screenEvent.modifiers();'
    //~ if < 26.1 '(screenEvent)' -> '(code, scanCode, modifiers)' {

    @Override
    public boolean keyPressed(KeyEvent screenEvent) {
        int code = screenEvent.key(); int scanCode = screenEvent.keycode(); int modifiers = screenEvent.modifiers();

        syncFocusState();
        boolean consumed;
        if (!pressedKeys.add(code)) {
            // Key is already pressed, ignore repeat and call held event
            var event = new KeyHeldEvent(focusedElement, code, scanCode, modifiers, new EventState());
            consumed = fireKeyEvent(event);
        } else {
            var event = new KeyPressEvent(focusedElement, code, scanCode, modifiers, new EventState());
            consumed = fireKeyEvent(event);
        }
        if (consumed) return true;

        return super.keyPressed(screenEvent);
    }

    @Override
    public boolean keyReleased(KeyEvent screenEvent) {
        int code = screenEvent.key(); int scanCode = screenEvent.keycode(); int modifiers = screenEvent.modifiers();

        syncFocusState();
        pressedKeys.remove(code);
        var event = new KeyReleaseEvent(focusedElement, code, scanCode, modifiers, new EventState());
        if (fireKeyEvent(event)) return true;

        return super.keyReleased(screenEvent);
    }

    //~}

    //~ if < 26.1 'CharacterEvent screenEvent' -> 'char character, int modifiers'
    //~ if >= 26.1 'unwrapEvent();' -> 'char character = (char) screenEvent.codepoint(); int modifiers = 0;'
    //~ if < 26.1 '(screenEvent)' -> '(character, modifiers)' {

    @Override
    public boolean charTyped(CharacterEvent screenEvent) {
        char character = (char) screenEvent.codepoint(); int modifiers = 0;

        syncFocusState();
        var event = new CharTypeEvent(focusedElement, character, modifiers, new EventState());
        if (fireKeyEvent(event)) return true;

        return super.charTyped(screenEvent);
    }

    //~}

    private void unwrapEvent() {
        // Nothing, used as placeholder for versioning
    }

    /**
     * Tracks an active mouse drag gesture and propagates drag lifecycle events.
     * <p>
     * Captures the ancestor propagation chain on drag start so in-progress drags survive
     * component rebuilds that detach and replace non-memoized elements mid-drag.
     */
    static final class DragTracker {
        private final UiElement<?> root;
        private @Nullable UiElement<?> draggedElement = null;
        private final List<UiElement<?>> propagationChain = new ArrayList<>();
        private double startX = 0;
        private double startY = 0;

        DragTracker(UiElement<?> root) {
            this.root = root;
        }

        void start(UiElement<?> element, double mouseX, double mouseY, int button) {
            draggedElement = element;
            propagationChain.clear();
            for (UiElement<?> current = element; current != null; current = current.parent()) {
                propagationChain.add(current);
            }
            startX = mouseX;
            startY = mouseY;
            var dragEvent = new DragStartEvent(element, mouseX, mouseY, button, new EventState());
            propagate(element, List.copyOf(propagationChain), dragEvent);
        }

        boolean drag(double mouseX, double mouseY, double dragX, double dragY, int button) {
            if (draggedElement == null || draggedElement.disabled()) return false;
            var event = new DragEvent(
                draggedElement,
                startX,
                startY,
                mouseX,
                mouseY,
                dragX,
                dragY,
                button,
                new EventState()
            );
            propagate(draggedElement, List.copyOf(propagationChain), event);
            return true;
        }

        void end(double mouseX, double mouseY, int button) {
            if (draggedElement == null) return;
            var dragged = draggedElement;
            var chain = List.copyOf(propagationChain);
            clear();
            var dragEndEvent = new DragEndEvent(dragged, startX, startY, mouseX, mouseY, button, new EventState());
            propagate(dragged, chain, dragEndEvent);
        }

        void clear() {
            draggedElement = null;
            propagationChain.clear();
        }

        private void propagate(UiElement<?> target, List<UiElement<?>> chain, Event event) {
            if (target.root() == this.root) {
                target.propagateEventUp(event);
            } else {
                for (var element : chain) {
                    if (element.disabled()) continue;
                    element.events().fireEvent(event);
                    if (event.state().consumed()) break;
                }
            }
            if (!event.state().consumed()) {
                root.propagateEventDownGlobal(event);
            }
        }
    }
}
