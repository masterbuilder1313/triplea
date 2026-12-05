package games.strategy.engine.data;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import games.strategy.engine.delegate.IDelegate;
import games.strategy.triplea.delegate.TestDelegate;
import java.util.Properties;
import javax.annotation.Nullable;
import org.jetbrains.annotations.NonNls;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

final class GameSequenceTest {
  @Nested
  final class SetRoundAndStepTest {
    @NonNls private static final String GAME_STEP_NAME = "gameStep";
    @NonNls private static final String OTHER_GAME_STEP_NAME = "otherGameStep";

    private final GameData gameData = new GameData();
    private final GamePlayer player = new GamePlayer("player", gameData);
    private final GameSequence gameSequence = new GameSequence(gameData);

    private GameStep newGameStep(final String displayName, final @Nullable GamePlayer player) {
      final IDelegate delegate = new TestDelegate();
      delegate.initialize("delegateName", "delegateDisplayName");
      return new GameStep("stepName", displayName, player, delegate, gameData, new Properties());
    }

    @Test
    void shouldSetRound() {
      gameSequence.addStep(newGameStep(GAME_STEP_NAME, player));

      final int round = 42;
      gameSequence.setRoundAndStep(round, null, null);

      assertThat(gameSequence.getRound()).isEqualTo(round);
    }

    @Test
    void shouldSetStepIndexWhenPlayerIsNullAndStepExists() {
      gameSequence.addStep(newGameStep(GAME_STEP_NAME, null));
      gameSequence.addStep(newGameStep(OTHER_GAME_STEP_NAME, null));

      gameSequence.setRoundAndStep(1, OTHER_GAME_STEP_NAME, null);

      assertThat(gameSequence.getStepIndex()).isEqualTo(1);
    }

    @Test
    void shouldSetStepIndexToZeroWhenPlayerIsNullAndStepNotExists() {
      gameSequence.addStep(newGameStep(GAME_STEP_NAME, null));

      gameSequence.setRoundAndStep(1, OTHER_GAME_STEP_NAME, null);

      assertThat(gameSequence.getStepIndex()).isEqualTo(0);
    }

    @Test
    void shouldSetStepIndexWhenPlayerIsNotNullAndStepExists() {
      gameSequence.addStep(newGameStep(GAME_STEP_NAME, player));
      gameSequence.addStep(newGameStep(OTHER_GAME_STEP_NAME, player));

      gameSequence.setRoundAndStep(1, OTHER_GAME_STEP_NAME, player);

      assertThat(gameSequence.getStepIndex()).isEqualTo(1);
    }

    @Test
    void shouldSetStepIndexToZeroWhenPlayerIsNotNullAndStepNotExists() {
      gameSequence.addStep(newGameStep(GAME_STEP_NAME, player));

      gameSequence.setRoundAndStep(1, GAME_STEP_NAME, player);

      assertThat(gameSequence.getStepIndex()).isEqualTo(0);
    }
  }

  @Nested
  final class MoveStepAfterTest {
    private final GameData gameData = new GameData();
    private final GamePlayer player = new GamePlayer("player", gameData);
    private final GameSequence gameSequence = new GameSequence(gameData);
    private final GameStep first = newStep("first");
    private final GameStep second = newStep("second");
    private final GameStep third = newStep("third");
    private final GameStep fourth = newStep("fourth");

    private GameStep newStep(final String name) {
      final IDelegate delegate = new TestDelegate();
      delegate.initialize("delegateName", "delegateDisplayName");
      final GameStep step = new GameStep(name, name, player, delegate, gameData, new Properties());
      gameSequence.addStep(step);
      return step;
    }

    @Test
    void shouldPutStepRightAfterAnchor() {
      gameSequence.moveStepAfter(0, 2);

      assertThat(gameSequence.getSteps()).containsExactly(second, third, first, fourth);
    }

    @Test
    void shouldMoveStepBackwards() {
      gameSequence.moveStepAfter(3, 0);

      assertThat(gameSequence.getSteps()).containsExactly(first, fourth, second, third);
    }

    @Test
    void shouldKeepTheCurrentStep() {
      gameSequence.setStepIndex(1);

      gameSequence.moveStepAfter(0, 2);

      assertThat(gameSequence.getStep()).isSameAs(second);
      assertThat(gameSequence.getStepIndex()).isZero();
    }

    @Test
    void shouldRejectMovingStepAfterItself() {
      assertThatThrownBy(() -> gameSequence.moveStepAfter(1, 1))
          .isInstanceOf(IllegalArgumentException.class);
    }
  }
}
