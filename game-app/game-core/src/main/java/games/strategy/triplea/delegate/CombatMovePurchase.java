package games.strategy.triplea.delegate;

import games.strategy.engine.data.GameData;
import games.strategy.engine.data.GamePlayer;
import games.strategy.engine.data.GameSequence;
import games.strategy.engine.data.GameStep;
import games.strategy.engine.delegate.IDelegate;
import games.strategy.triplea.Properties;
import java.util.Objects;
import java.util.Optional;
import lombok.experimental.UtilityClass;

/**
 * Support for the "Buy Units During Combat Move" game option. With the option on, each player's
 * purchase step runs right after their combat move step, and the player can plan the purchase while
 * moving; the plan is bought when combat move is done.
 */
@UtilityClass
public class CombatMovePurchase {

  public static boolean isEnabled(final GameData data) {
    return Properties.getBuyUnitsDuringCombatMove(data.getProperties());
  }

  /**
   * When the option is on, moves each player's purchase step to directly after that player's next
   * combat move step. Steps that are already in that order are left alone, so this is safe to run
   * again on a game loaded from a save.
   */
  public static void applyStepOrder(final GameData data) {
    if (!isEnabled(data)) {
      return;
    }
    try (GameData.Unlocker ignored = data.acquireWriteLock()) {
      reorderPurchaseSteps(data.getSequence());
    }
  }

  static void reorderPurchaseSteps(final GameSequence sequence) {
    int index = 0;
    while (index < sequence.size()) {
      final GameStep step = sequence.getStep(index);
      final int combatMoveIndex = isPurchaseStep(step) ? findCombatMoveAfter(sequence, index) : -1;
      // Never move the step the game is in or a step the turn has already passed.
      final int current = sequence.getStepIndex();
      if (combatMoveIndex != -1 && !(current >= index && current <= combatMoveIndex)) {
        sequence.moveStepAfter(index, combatMoveIndex);
        // the step now at 'index' has not been looked at yet
      } else {
        index++;
      }
    }
  }

  /**
   * Returns the index of the combat move step that the same player reaches after the step at {@code
   * purchaseIndex}, or -1 if a move, battle, placement or end of turn of anyone comes first. Steps
   * of other players that change nothing on the map, such as a purchase of a player that shares the
   * turn, are passed over.
   */
  private static int findCombatMoveAfter(final GameSequence sequence, final int purchaseIndex) {
    final GamePlayer player = sequence.getStep(purchaseIndex).getPlayerId();
    for (int i = purchaseIndex + 1; i < sequence.size(); i++) {
      final GameStep step = sequence.getStep(i);
      final boolean samePlayer = Objects.equals(player, step.getPlayerId());
      final String name = step.getName();
      if (samePlayer && isCombatMoveStep(step)) {
        return i;
      }
      if (step.getPlayerId() == null
          || GameStep.isMoveStepName(name)
          || GameStep.isBattleStepName(name)
          || GameStep.isPlaceStepName(name)
          || GameStep.isBidStepName(name)
          || GameStep.isEndTurnStepName(name)
          || (samePlayer && GameStep.isPurchaseStepName(name))) {
        return -1;
      }
    }
    return -1;
  }

  private static boolean isPurchaseStep(final GameStep step) {
    if (step.getPlayerId() == null || !GameStep.isPurchaseStepName(step.getName())) {
      return false;
    }
    final String bidProperty = step.getProperties().getProperty(GameStep.PropertyKeys.BID);
    if (bidProperty != null && Boolean.parseBoolean(bidProperty)) {
      return false;
    }
    final Optional<IDelegate> delegate = step.getDelegateOptional();
    return delegate.isPresent()
        && delegate.get() instanceof PurchaseDelegate
        && !(delegate.get() instanceof BidPurchaseDelegate);
  }

  private static boolean isCombatMoveStep(final GameStep step) {
    final String name = step.getName();
    return GameStep.isCombatMoveStepName(name)
        && !GameStep.isAirborneCombatMoveStepName(name)
        && !step.isNonCombat();
  }

  /**
   * Returns the delegate of the purchase step that follows the current combat move step of {@code
   * player}, when the option is on. The purchase planned during combat move is kept on that
   * delegate as its pending production, which is saved with the game.
   */
  public static Optional<PurchaseDelegate> findPurchaseDelegateForCurrentCombatMove(
      final GameData data, final GamePlayer player) {
    if (!isEnabled(data)) {
      return Optional.empty();
    }
    try (GameData.Unlocker ignored = data.acquireReadLock()) {
      final GameSequence sequence = data.getSequence();
      final int current = sequence.getStepIndex();
      final GameStep currentStep = sequence.getStep();
      if (!player.equals(currentStep.getPlayerId()) || !isCombatMoveStep(currentStep)) {
        return Optional.empty();
      }
      for (int i = current + 1; i < sequence.size(); i++) {
        final GameStep step = sequence.getStep(i);
        if (!player.equals(step.getPlayerId())) {
          return Optional.empty();
        }
        if (isPurchaseStep(step)) {
          return Optional.of((PurchaseDelegate) step.getDelegate());
        }
      }
      return Optional.empty();
    }
  }
}
