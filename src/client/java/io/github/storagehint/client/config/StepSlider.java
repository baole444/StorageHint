package io.github.storagehint.client.config;

import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

import java.util.function.IntFunction;

/**
 * A slider for a whole number between two limits, which moves in equal steps.
 */
final class StepSlider extends AbstractSliderButton {
    private final int min;
    private final int step;
    private final int steps;
    private final IntFunction<Component> label;

    /**
     * Creates a slider at its lower limit.
     * @param name the name of the setting in translation keys
     * @param min the lower limit
     * @param max the upper limit, a whole number of steps above the lower one
     * @param step the size of a step
     * @param label describes a number
     */
    StepSlider(String name, int min, int max, int step, IntFunction<Component> label) {
        super(0, 0, SettingsTab.FieldWidth, SettingsTab.WidgetHeight, CommonComponents.EMPTY, 0);
        this.min = min;
        this.step = step;
        this.steps = (max - min) / step;
        this.label = label;
        setTooltip(Tooltip.create(SettingsTab.text(name + ".tooltip")));
        updateMessage();
    }

    /**
     * Returns the chosen number.
     */
    int number() {
        return min + (int) Math.round(value * steps) * step;
    }

    /**
     * Moves the slider to the step nearest to a number.
     * @param number the number
     */
    void number(int number) {
        setValue((double) (number - min) / step / steps);
    }

    /**
     * The game would move the slider by less than a step.
     */
    @Override
    public boolean keyPressed(KeyEvent event) {
        if (!canChangeValue || !event.isLeft() && !event.isRight()) return super.keyPressed(event);
        number(number() + (event.isLeft() ? -step : step));
        return true;
    }

    @Override
    protected void setValue(double value) {
        super.setValue((double) Math.round(value * steps) / steps);
    }

    @Override
    protected void updateMessage() {
        setMessage(label.apply(number()));
    }

    @Override
    protected void applyValue() {}
}
