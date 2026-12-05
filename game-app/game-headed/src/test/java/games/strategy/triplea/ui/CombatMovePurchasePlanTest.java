package games.strategy.triplea.ui;

import static org.assertj.core.api.Assertions.assertThat;

import games.strategy.engine.data.GameData;
import games.strategy.engine.data.GamePlayer;
import games.strategy.engine.data.ProductionRule;
import games.strategy.triplea.Constants;
import games.strategy.triplea.delegate.CombatMovePurchase;
import games.strategy.triplea.delegate.PurchaseDelegate;
import games.strategy.triplea.xml.TestMapGameData;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.triplea.java.collections.IntegerMap;

final class CombatMovePurchasePlanTest {
  private final GameData data = TestMapGameData.WW2V3_1941.getGameData();
  private final GamePlayer germans = data.getPlayerList().getPlayerId("Germans");
  private final CombatMovePurchasePlan plan = new CombatMovePurchasePlan();
  private final IntegerMap<ProductionRule> twoOfFirstRule = new IntegerMap<>();

  @BeforeEach
  void setUp() {
    data.getProperties().getEditableProperties().stream()
        .filter(p -> p.getName().equals(Constants.BUY_UNITS_DURING_COMBAT_MOVE))
        .findFirst()
        .orElseThrow()
        .validateAndSet(true);
    CombatMovePurchase.applyStepOrder(data);
    twoOfFirstRule.put(germans.getProductionFrontier().getRules().get(0), 2);
  }

  private void goToStep(final String stepName) {
    while (!data.getSequence().getStep().getName().equals(stepName)) {
      data.getSequence().next();
    }
  }

  private PurchaseDelegate purchaseDelegate() {
    return (PurchaseDelegate) data.getDelegate("purchase");
  }

  @Test
  void planMadeDuringCombatMoveIsBoughtAtThePurchaseStepOnce() {
    goToStep("germanCombatMove");
    plan.setForCombatMove(data, germans, twoOfFirstRule);
    assertThat(plan.getForCombatMove(data, germans)).isEqualTo(twoOfFirstRule);

    goToStep("germanPurchase");

    assertThat(plan.takeForPurchaseStep(data, germans)).contains(twoOfFirstRule);
    assertThat(plan.takeForPurchaseStep(data, germans)).isEmpty();
    assertThat(purchaseDelegate().getPendingProductionRules()).isNull();
  }

  @Test
  void emptyPlanShowsThePurchaseScreenInstead() {
    goToStep("germanCombatMove");
    plan.setForCombatMove(data, germans, new IntegerMap<>());
    goToStep("germanPurchase");

    assertThat(plan.takeForPurchaseStep(data, germans)).isEmpty();
  }

  @Test
  void planIsKeptOnTheDelegateForSaveGames() {
    goToStep("germanCombatMove");
    plan.setForCombatMove(data, germans, twoOfFirstRule);

    assertThat(purchaseDelegate().getPendingProductionRules()).isEqualTo(twoOfFirstRule);

    // a client that just loaded the game has no plan of its own
    final CombatMovePurchasePlan afterLoad = new CombatMovePurchasePlan();
    assertThat(afterLoad.getForCombatMove(data, germans)).isEqualTo(twoOfFirstRule);
    goToStep("germanPurchase");
    assertThat(afterLoad.takeForPurchaseStep(data, germans)).contains(twoOfFirstRule);
  }

  @Test
  void planFromAnEarlierRoundIsNotUsed() {
    goToStep("germanCombatMove");
    plan.setForCombatMove(data, germans, twoOfFirstRule);

    // the purchase step was skipped, so the plan was never bought; go to the next round
    goToStep("germanEndTurn");
    data.getSequence().next();
    goToStep("germanCombatMove");

    assertThat(plan.getForCombatMove(data, germans).totalValues()).isZero();
    goToStep("germanPurchase");
    assertThat(plan.takeForPurchaseStep(data, germans)).isEmpty();
  }

  @Test
  void nothingIsPlannedWhenTheOptionIsOff() {
    data.getProperties().getEditableProperties().stream()
        .filter(p -> p.getName().equals(Constants.BUY_UNITS_DURING_COMBAT_MOVE))
        .findFirst()
        .orElseThrow()
        .validateAndSet(false);
    goToStep("germanPurchase");
    purchaseDelegate().setPendingProductionRules(twoOfFirstRule);

    assertThat(plan.takeForPurchaseStep(data, germans)).isEmpty();
  }
}
