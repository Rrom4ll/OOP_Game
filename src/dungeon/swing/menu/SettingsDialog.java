package dungeon.swing.menu;

import dungeon.swing.audio.AudioSettings;
import dungeon.swing.render.UiTheme;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSlider;
import javax.swing.KeyStroke;
import javax.swing.WindowConstants;

public final class SettingsDialog {
    private SettingsDialog() {
    }

    public static void show(JFrame owner) {
        AudioSettings current = AudioSettings.load();
        int initialVolume = current.volume();

        JDialog dialog = new JDialog(owner, "Settings", true);
        dialog.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        dialog.setResizable(false);

        JPanel content = new JPanel(new BorderLayout(0, 10));
        content.setBackground(UiTheme.BG_CARD);
        content.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(UiTheme.ACCENT_GOLD, 1),
                BorderFactory.createEmptyBorder(12, 14, 12, 14)));
        dialog.setContentPane(content);

        JLabel title = new JLabel("SETTINGS");
        title.setFont(UiTheme.FONT_PIXEL_TITLE);
        title.setForeground(UiTheme.ACCENT_GOLD);
        content.add(title, BorderLayout.NORTH);

        JPanel body = new JPanel();
        body.setOpaque(false);
        body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));

        JLabel volumeLabel = new JLabel("Volume");
        volumeLabel.setFont(UiTheme.FONT_PIXEL_MED);
        volumeLabel.setForeground(UiTheme.TEXT_PRIMARY);

        JLabel percent = new JLabel(initialVolume + "%");
        percent.setFont(UiTheme.FONT_PIXEL_MED);
        percent.setForeground(UiTheme.TEXT_SECONDARY);
        percent.setHorizontalAlignment(JLabel.RIGHT);
        percent.setPreferredSize(new Dimension(52, percent.getPreferredSize().height));

        JPanel labelRow = new JPanel(new BorderLayout());
        labelRow.setOpaque(false);
        labelRow.add(volumeLabel, BorderLayout.WEST);
        labelRow.add(percent, BorderLayout.EAST);
        labelRow.setAlignmentX(Component.LEFT_ALIGNMENT);

        JSlider slider = new JSlider(0, 100, initialVolume);
        slider.setOpaque(false);
        slider.setForeground(UiTheme.ACCENT_GOLD);
        slider.setFocusable(true);
        slider.getAccessibleContext().setAccessibleName("Volume");
        slider.getAccessibleContext().setAccessibleDescription("Volume from 0 to 100 percent");
        volumeLabel.setLabelFor(slider);
        slider.setAlignmentX(Component.LEFT_ALIGNMENT);
        slider.addChangeListener(e -> percent.setText(slider.getValue() + "%"));

        JCheckBox mute = new JCheckBox("Mute", current.muted());
        mute.setOpaque(false);
        mute.setFont(UiTheme.FONT_PIXEL_SMALL_BOLD);
        mute.setForeground(UiTheme.TEXT_PRIMARY);
        mute.setAlignmentX(Component.LEFT_ALIGNMENT);
        mute.getAccessibleContext().setAccessibleName("Mute");

        body.add(labelRow);
        body.add(slider);
        body.add(Box.createVerticalStrut(6));
        body.add(mute);
        content.add(body, BorderLayout.CENTER);

        JButton done = styledButton("Done");
        JButton cancel = styledButton("Cancel");
        done.addActionListener(e -> {
            new AudioSettings(slider.getValue(), mute.isSelected()).save();
            dialog.dispose();
        });
        cancel.addActionListener(e -> dialog.dispose());

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        buttons.setOpaque(false);
        buttons.add(cancel);
        buttons.add(done);
        content.add(buttons, BorderLayout.SOUTH);

        JComponent root = dialog.getRootPane();
        root.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW)
                .put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "cancel");
        root.getActionMap().put("cancel", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                dialog.dispose();
            }
        });
        dialog.getRootPane().setDefaultButton(done);

        content.setPreferredSize(new Dimension(350, 199));
        dialog.pack();
        dialog.setLocationRelativeTo(owner);
        dialog.setVisible(true);
    }

    private static JButton styledButton(String text) {
        JButton button = new JButton(text);
        button.setFont(UiTheme.FONT_PIXEL_SMALL_BOLD);
        button.setForeground(UiTheme.TEXT_PRIMARY);
        button.setBackground(new Color(0x2A, 0x2A, 0x33));
        button.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(UiTheme.ACCENT_GOLD, 1),
                BorderFactory.createEmptyBorder(4, 14, 4, 14)));
        return button;
    }
}
