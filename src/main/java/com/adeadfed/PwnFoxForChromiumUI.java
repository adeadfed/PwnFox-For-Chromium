package com.adeadfed;

import com.adeadfed.preferences.Preference;
import com.adeadfed.profile_button.ButtonInlineEditor;
import com.adeadfed.common.OsType;
import com.adeadfed.common.ProfileColors;
import com.adeadfed.browser.Browser;
import com.adeadfed.validators.FsValidator;

import com.adeadfed.validators.TextFieldVerifier;
import com.intellij.uiDesigner.core.GridConstraints;
import com.intellij.uiDesigner.core.GridLayoutManager;
import com.intellij.uiDesigner.core.Spacer;

import javax.swing.*;
import javax.swing.plaf.FontUIResource;
import javax.swing.text.StyleContext;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.util.Locale;
import java.util.function.Consumer;

public class PwnFoxForChromiumUI {
    private JPanel ui;
    private PwnFoxForChromium pwnChromiumExtension;
    private JTextField pwnChromeExePath;
    private JTextField pwnChromeProfilesPath;
    private JButton chooseExeButton;
    private JButton chooseProfilesDirButton;
    private JPanel settingsPanel;
    private JPanel buttonsPanel;
    private JButton blueButton;
    private JButton cyanButton;
    private JButton greenButton;
    private JButton yellowButton;
    private JButton redButton;
    private JButton orangeButton;
    private JButton pinkButton;
    private JButton magentaButton;
    private JLabel helpLabel;
    private JButton resetProfileNamesButton;
    private JButton locateBurpBrowserButton;

    public JPanel getUI() {
        return ui;
    }

    private void setPwnChromiumExtension(PwnFoxForChromium extension) {
        this.pwnChromiumExtension = extension;
    }

    // parent for the dialogs, keeps them on the same screen and above the Burp window
    private Frame suiteFrame() {
        return pwnChromiumExtension.montoyaApi.userInterface().swingUtils().suiteFrame();
    }

    private void verifyAsync(JTextField uiPath, Consumer<Boolean> onResult) {
        ((TextFieldVerifier) uiPath.getInputVerifier()).verifyAsync(uiPath, onResult);
    }

    private void setupRenameHelpLabel() {
        String modifierKey = OsType.isMacOS() ? "⌘" : "Ctrl";
        helpLabel.setText(modifierKey + " + Click to edit button names");
    }

    private void setupUiPathField(Preference preference, JButton button, JTextField uiPath, TextFieldVerifier uiPathInputVerifier, int pathMode) {
        String savedPath = pwnChromiumExtension.pwnChromiumPreferences.get(preference);
        if (savedPath != null) {
            uiPath.setText(savedPath);
        }
        
        Runnable saveTextFieldCallback = () -> {
            String path = uiPath.getText();
            uiPathInputVerifier.verifyAsync(uiPath, valid -> {
                if (valid) {
                    pwnChromiumExtension.pwnChromiumPreferences.set(preference, path);
                }
            });
        };

        uiPath.setInputVerifier(uiPathInputVerifier);

        uiPath.addActionListener(e -> saveTextFieldCallback.run());
        button.addActionListener(e -> uiChoosePath(preference, uiPath, pathMode));
    }

    private void setupResetProfileNamesButton() {
        Runnable resetProfileNamesCallback = () -> {
            try {
                JButton[] profileButtons = {
                    blueButton, cyanButton, greenButton, yellowButton,
                    redButton, orangeButton, pinkButton, magentaButton
                };

                for (JButton b: profileButtons) {
                    String defaultColorValue = b.getName();
                    b.setText(defaultColorValue);
                    pwnChromiumExtension.pwnChromiumPreferences.setProfileName(b.getName(), defaultColorValue); 
                }
            } catch (Exception e) {
                JOptionPane.showMessageDialog(suiteFrame(), "An error resetting profile names occured. Check the extension logs");
                pwnChromiumExtension.montoyaApi.logging().logToError(e);
            }
        };
        resetProfileNamesButton.addActionListener(e -> resetProfileNamesCallback.run());
    }

    private void setupLocateBurpBrowserButton() {
        Runnable locateBurpBrowserCallback = () -> {
            locateBurpBrowserButton.setEnabled(false);

            // the lookup walks the file system, keep it off the EDT
            new SwingWorker<String, Void>() {
                @Override
                protected String doInBackground() throws Exception {
                    String path = pwnChromiumExtension.pwnChromiumPreferences.browserPath.getDefault();
                    if (path == null) {
                        throw new Exception("Failed to locate BurpBrowser automatically.");
                    }
                    return path;
                }

                @Override
                protected void done() {
                    locateBurpBrowserButton.setEnabled(true);
                    try {
                        String path = get();
                        pwnChromiumExtension.pwnChromiumPreferences.set(
                            pwnChromiumExtension.pwnChromiumPreferences.browserPath,
                            path
                        );
                        pwnChromeExePath.setText(path);
                        verifyAsync(pwnChromeExePath, null);
                    } catch (Exception e) {
                        JOptionPane.showMessageDialog(suiteFrame(), "An error locating BurpBrowser occured. Check the extension logs");
                        pwnChromiumExtension.montoyaApi.logging().logToError(e);
                    }
                }
            }.execute();
        };
        locateBurpBrowserButton.addActionListener(e -> locateBurpBrowserCallback.run());
    }

    private void setupProfileButtons() {
        JButton[] profileButtons = {
            blueButton, cyanButton, greenButton, yellowButton,
            redButton, orangeButton, pinkButton, magentaButton
        };

        ActionListener buttonPressedListener = e -> {
            JButton button = (JButton) e.getSource();
            if (isRenameKeyPressed(e)) {
                uiRenameProfileButtonInline(button);
            } else {
                uiStartDetachedPwnChromium(button);
            }
        };

        for (JButton b : profileButtons) {
            b.setText(pwnChromiumExtension.pwnChromiumPreferences.getProfileName(b.getName()));
            b.addActionListener(buttonPressedListener);
        }
    }

    private void uiChoosePath(Preference preference, JTextField uiPath, int pathMode) {
        JFileChooser fileChooser = new JFileChooser();
        fileChooser.setFileSelectionMode(pathMode);
        int result = fileChooser.showOpenDialog(suiteFrame());
        if (result == JFileChooser.APPROVE_OPTION) {
            String path = fileChooser.getSelectedFile().getAbsolutePath();
            uiPath.setText(path);
            verifyAsync(uiPath, valid -> {
                if (valid) {
                    pwnChromiumExtension.pwnChromiumPreferences.set(preference, path);
                }
            });
        } else {
            JOptionPane.showMessageDialog(suiteFrame(), "Nothing selected!");
        }
    }

    private boolean isRenameKeyPressed(ActionEvent e) {
        int RENAME_KEY_MASK = OsType.isMacOS() ? 
            ActionEvent.META_MASK : ActionEvent.CTRL_MASK;
    
        return (e.getModifiers() & RENAME_KEY_MASK) != 0;
    }

    private void uiRenameProfileButtonInline(JButton button) {
        try {
            pwnChromiumExtension.montoyaApi.logging().logToOutput("Editing the button name...");
            ButtonInlineEditor editor = new ButtonInlineEditor(button);

            Runnable profileRenamedCallback = () -> {
                String text = editor.getText();
                if (!text.isEmpty()) {
                    button.setText(text);
                    pwnChromiumExtension.pwnChromiumPreferences.setProfileName(button.getName(), text);
                }
                editor.stopEdit();
            };
            editor.setupCallback(profileRenamedCallback);
            editor.startEdit();

        } catch (Exception e) {
            JOptionPane.showMessageDialog(suiteFrame(), "An error editing the profile name has occurred. Check the extension logs");
            pwnChromiumExtension.montoyaApi.logging().logToError(e);
        }
    }

    private void uiStartDetachedPwnChromium(JButton button) {
        String chromiumExePath = pwnChromeExePath.getText();
        String chromiumProfilesPath = pwnChromeProfilesPath.getText();

        // both paths are validated in the background, the browser is launched once they pass
        verifySettingsAsync(() -> {
            pwnChromiumExtension.montoyaApi.logging().logToOutput("Launching PwnChromium...");

            String profileColor = button.getName();
            String profileName = pwnChromiumExtension.pwnChromiumPreferences.getProfileName(profileColor);

            Browser browser = new Browser(
                chromiumExePath, 
                chromiumProfilesPath,
                profileColor,
                profileName 
            );
            try {
                Process process = browser.start();
                pwnChromiumExtension.montoyaApi.logging().logToOutput(
                    String.format("PwnChromium %s started with PID: %d", profileColor, process.pid())
                );
            } catch (Exception e) {
                JOptionPane.showMessageDialog(suiteFrame(), "An error launching PwnChromium has occurred. Check the extension logs");
                pwnChromiumExtension.montoyaApi.logging().logToError(e);
            }
        });
    }

    private void verifySettingsAsync(Runnable onValid) {
        verifyAsync(pwnChromeExePath, exeValid -> {
            if (!exeValid) {
                return;
            }
            verifyAsync(pwnChromeProfilesPath, profilesValid -> {
                if (profilesValid) {
                    onValid.run();
                }
            });
        });
    }

    public PwnFoxForChromiumUI(PwnFoxForChromium pwnChromiumExtension) {
        setPwnChromiumExtension(pwnChromiumExtension);

        setupUiPathField(
            pwnChromiumExtension.pwnChromiumPreferences.browserPath,
            chooseExeButton,
            pwnChromeExePath, 
            new TextFieldVerifier(FsValidator::isChromiumExecutableValid),
            JFileChooser.FILES_ONLY
        );

        setupUiPathField(
            pwnChromiumExtension.pwnChromiumPreferences.profilesDir,
            chooseProfilesDirButton,
            pwnChromeProfilesPath,
            new TextFieldVerifier(FsValidator::isDirValid),
            JFileChooser.DIRECTORIES_ONLY
        );

        setupProfileButtons();
        setupRenameHelpLabel();

        setupResetProfileNamesButton();
        setupLocateBurpBrowserButton();
    }

    {
// GUI initializer generated by IntelliJ IDEA GUI Designer
// >>> IMPORTANT!! <<<
// DO NOT EDIT OR ADD ANY CODE HERE!
        $$$setupUI$$$();
    }

    /**
     * Method generated by IntelliJ IDEA GUI Designer
     * >>> IMPORTANT!! <<<
     * DO NOT edit this method OR call it in your code!
     *
     * @noinspection ALL
     */
    private void $$$setupUI$$$() {
        Color white = new Color(-1);
        ui = new JPanel();
        ui.setLayout(new GridLayoutManager(5, 4, new Insets(30, 30, 30, 30), -1, -1));
        settingsPanel = new JPanel();
        settingsPanel.setLayout(new GridLayoutManager(6, 4, new Insets(20, 0, 0, 0), -1, -1));
        ui.add(settingsPanel, new GridConstraints(4, 0, 1, 4, GridConstraints.ANCHOR_CENTER, GridConstraints.FILL_BOTH, GridConstraints.SIZEPOLICY_CAN_SHRINK | GridConstraints.SIZEPOLICY_CAN_GROW, GridConstraints.SIZEPOLICY_CAN_SHRINK | GridConstraints.SIZEPOLICY_CAN_GROW, null, null, null, 0, false));
        final JLabel label1 = new JLabel();
        label1.setText("Path to the browser executable");
        settingsPanel.add(label1, new GridConstraints(1, 0, 1, 1, GridConstraints.ANCHOR_WEST, GridConstraints.FILL_NONE, GridConstraints.SIZEPOLICY_FIXED, GridConstraints.SIZEPOLICY_FIXED, null, null, null, 0, false));
        pwnChromeExePath = new JTextField();
        pwnChromeExePath.setEditable(true);
        pwnChromeExePath.setEnabled(true);
        settingsPanel.add(pwnChromeExePath, new GridConstraints(2, 0, 1, 1, GridConstraints.ANCHOR_WEST, GridConstraints.FILL_HORIZONTAL, GridConstraints.SIZEPOLICY_WANT_GROW, GridConstraints.SIZEPOLICY_FIXED, null, new Dimension(150, -1), null, 0, false));
        chooseExeButton = new JButton();
        chooseExeButton.setText("Choose...");
        settingsPanel.add(chooseExeButton, new GridConstraints(2, 1, 1, 1, GridConstraints.ANCHOR_CENTER, GridConstraints.FILL_HORIZONTAL, GridConstraints.SIZEPOLICY_CAN_SHRINK | GridConstraints.SIZEPOLICY_CAN_GROW, GridConstraints.SIZEPOLICY_FIXED, null, null, null, 0, false));
        final Spacer spacer1 = new Spacer();
        settingsPanel.add(spacer1, new GridConstraints(5, 0, 1, 1, GridConstraints.ANCHOR_CENTER, GridConstraints.FILL_VERTICAL, 1, GridConstraints.SIZEPOLICY_WANT_GROW, null, null, null, 0, false));
        final Spacer spacer2 = new Spacer();
        settingsPanel.add(spacer2, new GridConstraints(2, 3, 1, 1, GridConstraints.ANCHOR_CENTER, GridConstraints.FILL_HORIZONTAL, GridConstraints.SIZEPOLICY_WANT_GROW, 1, null, null, null, 0, false));
        final JLabel label2 = new JLabel();
        Font label2Font = this.$$$getFont$$$(null, Font.BOLD, 22, label2.getFont());
        if (label2Font != null) label2.setFont(label2Font);
        label2.setText("Settings");
        settingsPanel.add(label2, new GridConstraints(0, 0, 1, 1, GridConstraints.ANCHOR_WEST, GridConstraints.FILL_NONE, GridConstraints.SIZEPOLICY_FIXED, GridConstraints.SIZEPOLICY_FIXED, null, null, null, 0, false));
        final JLabel label3 = new JLabel();
        label3.setText("Path to the PwnFox For Chromium profile data directory");
        settingsPanel.add(label3, new GridConstraints(3, 0, 1, 1, GridConstraints.ANCHOR_WEST, GridConstraints.FILL_NONE, GridConstraints.SIZEPOLICY_FIXED, GridConstraints.SIZEPOLICY_FIXED, null, null, null, 0, false));
        pwnChromeProfilesPath = new JTextField();
        pwnChromeProfilesPath.setEditable(true);
        pwnChromeProfilesPath.setEnabled(true);
        settingsPanel.add(pwnChromeProfilesPath, new GridConstraints(4, 0, 1, 1, GridConstraints.ANCHOR_WEST, GridConstraints.FILL_HORIZONTAL, GridConstraints.SIZEPOLICY_WANT_GROW, GridConstraints.SIZEPOLICY_FIXED, null, new Dimension(150, -1), null, 0, false));
        chooseProfilesDirButton = new JButton();
        chooseProfilesDirButton.setText("Choose...");
        settingsPanel.add(chooseProfilesDirButton, new GridConstraints(4, 1, 1, 1, GridConstraints.ANCHOR_CENTER, GridConstraints.FILL_HORIZONTAL, GridConstraints.SIZEPOLICY_CAN_SHRINK | GridConstraints.SIZEPOLICY_CAN_GROW, GridConstraints.SIZEPOLICY_FIXED, null, null, null, 0, false));
        locateBurpBrowserButton = new JButton();
        locateBurpBrowserButton.setText("Locate Burp Browser");
        settingsPanel.add(locateBurpBrowserButton, new GridConstraints(2, 2, 1, 1, GridConstraints.ANCHOR_CENTER, GridConstraints.FILL_HORIZONTAL, GridConstraints.SIZEPOLICY_CAN_SHRINK | GridConstraints.SIZEPOLICY_CAN_GROW, GridConstraints.SIZEPOLICY_FIXED, null, null, null, 0, false));
        buttonsPanel = new JPanel();
        buttonsPanel.setLayout(new GridLayoutManager(2, 4, new Insets(0, 0, 0, 0), -1, -1));
        ui.add(buttonsPanel, new GridConstraints(1, 0, 1, 4, GridConstraints.ANCHOR_CENTER, GridConstraints.FILL_BOTH, GridConstraints.SIZEPOLICY_CAN_SHRINK | GridConstraints.SIZEPOLICY_CAN_GROW, GridConstraints.SIZEPOLICY_CAN_SHRINK | GridConstraints.SIZEPOLICY_CAN_GROW, null, null, null, 0, false));
        blueButton = new JButton();
        blueButton.setBackground(ProfileColors.BLUE.getColor());
        blueButton.setBorderPainted(true);
        blueButton.setContentAreaFilled(true);
        blueButton.setFocusPainted(false);
        Font blueButtonFont = this.$$$getFont$$$(null, Font.BOLD, 16, blueButton.getFont());
        if (blueButtonFont != null) blueButton.setFont(blueButtonFont);
        blueButton.setForeground(white);
        blueButton.setName("Blue");
        blueButton.setText("Blue");
        buttonsPanel.add(blueButton, new GridConstraints(0, 0, 1, 1, GridConstraints.ANCHOR_CENTER, GridConstraints.FILL_HORIZONTAL, GridConstraints.SIZEPOLICY_CAN_GROW, GridConstraints.SIZEPOLICY_CAN_GROW, null, new Dimension(100, 100), null, 0, false));
        cyanButton = new JButton();
        cyanButton.setBackground(ProfileColors.CYAN.getColor());
        Font cyanButtonFont = this.$$$getFont$$$(null, Font.BOLD, 16, cyanButton.getFont());
        if (cyanButtonFont != null) cyanButton.setFont(cyanButtonFont);
        cyanButton.setForeground(white);
        cyanButton.setName("Cyan");
        cyanButton.setText("Cyan");
        buttonsPanel.add(cyanButton, new GridConstraints(0, 1, 1, 1, GridConstraints.ANCHOR_CENTER, GridConstraints.FILL_HORIZONTAL, GridConstraints.SIZEPOLICY_CAN_SHRINK | GridConstraints.SIZEPOLICY_CAN_GROW, GridConstraints.SIZEPOLICY_FIXED, null, new Dimension(100, 100), null, 0, false));
        greenButton = new JButton();
        greenButton.setBackground(ProfileColors.GREEN.getColor());
        Font greenButtonFont = this.$$$getFont$$$(null, Font.BOLD, 16, greenButton.getFont());
        if (greenButtonFont != null) greenButton.setFont(greenButtonFont);
        greenButton.setForeground(white);
        greenButton.setName("Green");
        greenButton.setText("Green");
        buttonsPanel.add(greenButton, new GridConstraints(0, 2, 1, 1, GridConstraints.ANCHOR_CENTER, GridConstraints.FILL_HORIZONTAL, GridConstraints.SIZEPOLICY_CAN_SHRINK | GridConstraints.SIZEPOLICY_CAN_GROW, GridConstraints.SIZEPOLICY_FIXED, null, new Dimension(100, 100), null, 0, false));
        yellowButton = new JButton();
        yellowButton.setBackground(ProfileColors.YELLOW.getColor());
        Font yellowButtonFont = this.$$$getFont$$$(null, Font.BOLD, 16, yellowButton.getFont());
        if (yellowButtonFont != null) yellowButton.setFont(yellowButtonFont);
        yellowButton.setForeground(white);
        yellowButton.setName("Yellow");
        yellowButton.setText("Yellow");
        buttonsPanel.add(yellowButton, new GridConstraints(0, 3, 1, 1, GridConstraints.ANCHOR_CENTER, GridConstraints.FILL_HORIZONTAL, GridConstraints.SIZEPOLICY_CAN_SHRINK | GridConstraints.SIZEPOLICY_CAN_GROW, GridConstraints.SIZEPOLICY_FIXED, null, new Dimension(100, 100), null, 0, false));
        orangeButton = new JButton();
        orangeButton.setBackground(ProfileColors.ORANGE.getColor());
        Font orangeButtonFont = this.$$$getFont$$$(null, Font.BOLD, 16, orangeButton.getFont());
        if (orangeButtonFont != null) orangeButton.setFont(orangeButtonFont);
        orangeButton.setForeground(white);
        orangeButton.setName("Orange");
        orangeButton.setText("Orange");
        buttonsPanel.add(orangeButton, new GridConstraints(1, 0, 1, 1, GridConstraints.ANCHOR_CENTER, GridConstraints.FILL_HORIZONTAL, GridConstraints.SIZEPOLICY_CAN_SHRINK | GridConstraints.SIZEPOLICY_CAN_GROW, GridConstraints.SIZEPOLICY_FIXED, null, new Dimension(100, 100), null, 0, false));
        redButton = new JButton();
        redButton.setBackground(ProfileColors.RED.getColor());
        redButton.setBorderPainted(true);
        Font redButtonFont = this.$$$getFont$$$(null, Font.BOLD, 16, redButton.getFont());
        if (redButtonFont != null) redButton.setFont(redButtonFont);
        redButton.setForeground(white);
        redButton.setName("Red");
        redButton.setText("Red");
        buttonsPanel.add(redButton, new GridConstraints(1, 1, 1, 1, GridConstraints.ANCHOR_CENTER, GridConstraints.FILL_HORIZONTAL, GridConstraints.SIZEPOLICY_CAN_SHRINK | GridConstraints.SIZEPOLICY_CAN_GROW, GridConstraints.SIZEPOLICY_FIXED, null, new Dimension(100, 100), null, 0, false));
        pinkButton = new JButton();
        pinkButton.setBackground(ProfileColors.PINK.getColor());
        Font pinkButtonFont = this.$$$getFont$$$(null, Font.BOLD, 16, pinkButton.getFont());
        if (pinkButtonFont != null) pinkButton.setFont(pinkButtonFont);
        pinkButton.setForeground(white);
        pinkButton.setName("Pink");
        pinkButton.setText("Pink");
        buttonsPanel.add(pinkButton, new GridConstraints(1, 2, 1, 1, GridConstraints.ANCHOR_CENTER, GridConstraints.FILL_HORIZONTAL, GridConstraints.SIZEPOLICY_CAN_SHRINK | GridConstraints.SIZEPOLICY_CAN_GROW, GridConstraints.SIZEPOLICY_FIXED, null, new Dimension(100, 100), null, 0, false));
        magentaButton = new JButton();
        magentaButton.setBackground(ProfileColors.MAGENTA.getColor());
        Font magentaButtonFont = this.$$$getFont$$$(null, Font.BOLD, 16, magentaButton.getFont());
        if (magentaButtonFont != null) magentaButton.setFont(magentaButtonFont);
        magentaButton.setForeground(white);
        magentaButton.setName("Magenta");
        magentaButton.setText("Magenta");
        buttonsPanel.add(magentaButton, new GridConstraints(1, 3, 1, 1, GridConstraints.ANCHOR_CENTER, GridConstraints.FILL_HORIZONTAL, GridConstraints.SIZEPOLICY_CAN_SHRINK | GridConstraints.SIZEPOLICY_CAN_GROW, GridConstraints.SIZEPOLICY_FIXED, null, new Dimension(100, 100), null, 0, false));
        final JLabel label4 = new JLabel();
        Font label4Font = this.$$$getFont$$$(null, Font.BOLD, 22, label4.getFont());
        if (label4Font != null) label4.setFont(label4Font);
        label4.setText("PwnChromium Profiles");
        ui.add(label4, new GridConstraints(0, 0, 1, 4, GridConstraints.ANCHOR_WEST, GridConstraints.FILL_NONE, GridConstraints.SIZEPOLICY_FIXED, GridConstraints.SIZEPOLICY_FIXED, null, null, null, 0, false));
        final Spacer spacer3 = new Spacer();
        ui.add(spacer3, new GridConstraints(2, 3, 2, 1, GridConstraints.ANCHOR_CENTER, GridConstraints.FILL_VERTICAL, 1, GridConstraints.SIZEPOLICY_WANT_GROW, null, null, null, 0, false));
        helpLabel = new JLabel();
        helpLabel.setText("Ctrl+Click to edit button names");
        ui.add(helpLabel, new GridConstraints(2, 0, 2, 1, GridConstraints.ANCHOR_NORTHWEST, GridConstraints.FILL_NONE, GridConstraints.SIZEPOLICY_CAN_GROW, GridConstraints.SIZEPOLICY_CAN_GROW, null, null, null, 0, false));
        resetProfileNamesButton = new JButton();
        resetProfileNamesButton.setText("Reset Profile Names");
        ui.add(resetProfileNamesButton, new GridConstraints(2, 2, 1, 1, GridConstraints.ANCHOR_CENTER, GridConstraints.FILL_HORIZONTAL, GridConstraints.SIZEPOLICY_CAN_SHRINK | GridConstraints.SIZEPOLICY_CAN_GROW, GridConstraints.SIZEPOLICY_FIXED, null, null, null, 0, false));
        final Spacer spacer4 = new Spacer();
        ui.add(spacer4, new GridConstraints(3, 2, 1, 1, GridConstraints.ANCHOR_CENTER, GridConstraints.FILL_VERTICAL, 1, GridConstraints.SIZEPOLICY_WANT_GROW, null, null, null, 0, false));
        final Spacer spacer5 = new Spacer();
        ui.add(spacer5, new GridConstraints(2, 1, 1, 1, GridConstraints.ANCHOR_CENTER, GridConstraints.FILL_HORIZONTAL, GridConstraints.SIZEPOLICY_WANT_GROW, 1, null, null, null, 0, false));
        label1.setLabelFor(pwnChromeExePath);
        label3.setLabelFor(pwnChromeProfilesPath);
    }

    /**
     * @noinspection ALL
     */
    private Font $$$getFont$$$(String fontName, int style, int size, Font currentFont) {
        if (currentFont == null) return null;
        String resultName;
        if (fontName == null) {
            resultName = currentFont.getName();
        } else {
            Font testFont = new Font(fontName, Font.PLAIN, 10);
            if (testFont.canDisplay('a') && testFont.canDisplay('1')) {
                resultName = fontName;
            } else {
                resultName = currentFont.getName();
            }
        }
        Font font = new Font(resultName, style >= 0 ? style : currentFont.getStyle(), size >= 0 ? size : currentFont.getSize());
        boolean isMac = System.getProperty("os.name", "").toLowerCase(Locale.ENGLISH).startsWith("mac");
        Font fontWithFallback = isMac ? new Font(font.getFamily(), font.getStyle(), font.getSize()) : new StyleContext().getFont(font.getFamily(), font.getStyle(), font.getSize());
        return fontWithFallback instanceof FontUIResource ? fontWithFallback : new FontUIResource(fontWithFallback);
    }

    /**
     * @noinspection ALL
     */
    public JComponent $$$getRootComponent$$$() {
        return ui;
    }

}
