package games.strategy.triplea.settings;

import com.google.common.annotations.VisibleForTesting;
import games.strategy.triplea.settings.SelectionComponent.SaveContext.ValueSensitivity;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;
import javax.annotation.Nullable;
import javax.swing.JComponent;

/**
 * Executes a 'save' action.
 *
 * <p>Input: set of settings Output: a message describing any settings that could not be saved. Side
 * effects: value of each setting is read from UI, validated, and valid values are persisted to
 * system settings
 */
final class SaveFunction {
  private SaveFunction() {}

  /** Returns a message listing the settings that failed validation, if any. */
  static Optional<String> saveSettings(
      final Iterable<? extends SelectionComponent<JComponent>> selectionComponents,
      final Runnable settingsFlushToDisk) {
    final StringBuilder failMsg = new StringBuilder();
    final AtomicBoolean anyUpdated = new AtomicBoolean(false);

    // save all the values, save stuff that is valid and that was updated
    selectionComponents.forEach(
        selectionComponent -> {
          final SelectionComponent.SaveContext context =
              new SelectionComponent.SaveContext() {
                @Override
                public void reportError(
                    final GameSetting<?> gameSetting,
                    final String message,
                    final @Nullable Object value,
                    final ValueSensitivity valueSensitivity) {
                  failMsg.append(
                      String.format(
                          "Could not set %s to %s (%s)\n",
                          gameSetting,
                          toDisplayString(
                              value, gameSetting.getDefaultValue().orElse(null), valueSensitivity),
                          message));
                }

                @Override
                public <T> void setValue(
                    final GameSetting<T> gameSetting,
                    final @Nullable T value,
                    final ValueSensitivity valueSensitivity) {
                  if (doesNewSettingValueDiffer(gameSetting, value)) {
                    gameSetting.setValue(value);
                    anyUpdated.set(true);
                  }
                }
              };
          selectionComponent.save(context);
        });

    if (anyUpdated.get()) {
      settingsFlushToDisk.run();
    }

    return failMsg.isEmpty()
        ? Optional.empty()
        : Optional.of("Some changes were not saved:\n\n" + failMsg);
  }

  private static boolean doesNewSettingValueDiffer(
      final GameSetting<?> setting, final @Nullable Object newValue) {
    return !Objects.deepEquals(setting.getValue().orElse(null), newValue);
  }

  @VisibleForTesting
  static String toDisplayString(
      final @Nullable Object value,
      final @Nullable Object defaultValue,
      final ValueSensitivity valueSensitivity) {
    if ((value == null) || Objects.deepEquals(value, defaultValue)) {
      return (defaultValue != null)
          ? ("<default> (" + toDisplayString(defaultValue, null, valueSensitivity) + ")")
          : "<unset>";
    } else if (value instanceof String) {
      return toDisplayString((String) value, valueSensitivity);
    } else if (value instanceof char[]) {
      return toDisplayString((char[]) value, valueSensitivity);
    }

    return toDisplayString(Objects.toString(value), valueSensitivity);
  }

  private static String toDisplayString(
      final String value, final ValueSensitivity valueSensitivity) {
    return (valueSensitivity == ValueSensitivity.SENSITIVE) ? mask(value.length()) : value;
  }

  private static String toDisplayString(
      final char[] value, final ValueSensitivity valueSensitivity) {
    return (valueSensitivity == ValueSensitivity.SENSITIVE)
        ? mask(value.length)
        : new String(value);
  }

  private static String mask(final int length) {
    return "*".repeat(length);
  }
}
