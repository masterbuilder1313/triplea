package games.strategy.triplea.delegate;

import static games.strategy.triplea.delegate.MockDelegateBridge.advanceToStep;
import static games.strategy.triplea.delegate.MockDelegateBridge.newDelegateBridge;
import static org.assertj.core.api.Assertions.assertThat;

import games.strategy.engine.data.GameData;
import games.strategy.engine.data.GamePlayer;
import games.strategy.engine.data.GameStep;
import games.strategy.engine.data.properties.IEditableProperty;
import games.strategy.triplea.Constants;
import games.strategy.triplea.xml.TestMapGameData;
import java.util.List;
import org.junit.jupiter.api.Test;

final class CombatMovePurchaseTest {
  private final GameData data = TestMapGameData.WW2V3_1941.getGameData();
  private final GamePlayer germans = data.getPlayerList().getPlayerId("Germans");

  private void enableOption() {
    option().validateAndSet(true);
  }

  private IEditableProperty<?> option() {
    return data.getProperties().getEditableProperties().stream()
        .filter(p -> p.getName().equals(Constants.BUY_UNITS_DURING_COMBAT_MOVE))
        .findFirst()
        .orElseThrow();
  }

  private List<String> stepNames() {
    return data.getSequence().getSteps().stream().map(GameStep::getName).toList();
  }

  @Test
  void optionIsOfferedForEveryMapAndOffByDefault() {
    assertThat(option().getValue()).isEqualTo(false);
    assertThat(CombatMovePurchase.isEnabled(data)).isFalse();
  }

  @Test
  void stepOrderIsUnchangedWhenOptionIsOff() {
    final List<String> before = stepNames();

    CombatMovePurchase.applyStepOrder(data);

    assertThat(stepNames()).isEqualTo(before);
  }

  @Test
  void purchaseRunsRightAfterCombatMoveForEveryPlayer() {
    enableOption();

    CombatMovePurchase.applyStepOrder(data);

    final List<String> names = stepNames();
    assertThat(names)
        .containsSubsequence(
            "germanTechActivation",
            "germanCombatMove",
            "germanPurchase",
            "germanBattle",
            "germanNonCombatMove",
            "germanPlace");
    for (final String player : List.of("russian", "german", "british", "japanese", "american")) {
      assertThat(names.indexOf(player + "Purchase"))
          .as(player)
          .isEqualTo(names.indexOf(player + "CombatMove") + 1);
    }
  }

  @Test
  void bidStepsAreNotMoved() {
    enableOption();
    final List<String> before = stepNames();

    CombatMovePurchase.applyStepOrder(data);

    assertThat(stepNames().subList(0, 12)).isEqualTo(before.subList(0, 12));
  }

  @Test
  void applyingTwiceChangesNothing() {
    enableOption();
    CombatMovePurchase.applyStepOrder(data);
    final List<String> once = stepNames();

    CombatMovePurchase.applyStepOrder(data);

    assertThat(stepNames()).isEqualTo(once);
  }

  @Test
  void turnInProgressIsLeftAloneWhenLoadingMidPurchase() {
    enableOption();
    advanceToStep(newDelegateBridge(germans), "germanPurchase");

    CombatMovePurchase.applyStepOrder(data);

    final List<String> names = stepNames();
    assertThat(data.getSequence().getStep().getName()).isEqualTo("germanPurchase");
    assertThat(names.indexOf("germanPurchase")).isLessThan(names.indexOf("germanCombatMove"));
    assertThat(names.indexOf("britishPurchase")).isEqualTo(names.indexOf("britishCombatMove") + 1);
  }

  @Test
  void findsTheFollowingPurchaseDelegateDuringCombatMove() {
    enableOption();
    CombatMovePurchase.applyStepOrder(data);
    advanceToStep(newDelegateBridge(germans), "germanCombatMove");

    assertThat(CombatMovePurchase.findPurchaseDelegateForCurrentCombatMove(data, germans))
        .containsSame((PurchaseDelegate) data.getDelegate("purchase"));
  }

  @Test
  void findsNoPurchaseDelegateOutsideCombatMove() {
    enableOption();
    CombatMovePurchase.applyStepOrder(data);
    advanceToStep(newDelegateBridge(germans), "germanNonCombatMove");

    assertThat(CombatMovePurchase.findPurchaseDelegateForCurrentCombatMove(data, germans))
        .isEmpty();
  }

  @Test
  void findsNoPurchaseDelegateWhenOptionIsOff() {
    advanceToStep(newDelegateBridge(germans), "germanCombatMove");

    assertThat(CombatMovePurchase.findPurchaseDelegateForCurrentCombatMove(data, germans))
        .isEmpty();
  }
}
