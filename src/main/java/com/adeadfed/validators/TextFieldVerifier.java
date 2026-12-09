package com.adeadfed.validators;
import java.util.function.Consumer;
import java.util.function.Predicate;

import javax.swing.*;
import java.awt.Color;


public class TextFieldVerifier extends InputVerifier {
    private Predicate<String> validator;
    private final Color defaultBackground = new Color(153, 255, 153);
    private final Color invalidBackground = new Color(255, 102, 102);

    public TextFieldVerifier(Predicate<String> validator) {
        this.validator = validator;
    }

    // Called by Swing on the EDT when the focus leaves the field. The validator may be
    // slow (it can spawn a process), so it only schedules the check and lets the focus go.
    @Override
    public boolean verify(JComponent input) {
        verifyAsync((JTextField) input, null);
        return true;
    }

    // Runs the validator on a background thread, then, back on the EDT, updates the
    // background colour of the field and passes the result to onResult (may be null).
    // The result is dropped if the text was changed while the validator was running.
    public void verifyAsync(JTextField input, Consumer<Boolean> onResult) {
        final String text = input.getText();

        new SwingWorker<Boolean, Void>() {
            @Override
            protected Boolean doInBackground() {
                return validator.test(text);
            }

            @Override
            protected void done() {
                if (!text.equals(input.getText())) {
                    return;
                }
                boolean result;
                try {
                    result = get();
                } catch (Exception e) {
                    result = false;
                }
                input.setBackground(result ? defaultBackground : invalidBackground);
                if (onResult != null) {
                    onResult.accept(result);
                }
            }
        }.execute();
    }
}
