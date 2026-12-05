package games.strategy.triplea.ui;

import games.strategy.engine.data.GameData;
import games.strategy.engine.data.GamePlayer;
import games.strategy.engine.data.ProductionRule;
import games.strategy.engine.delegate.IDelegate;
import games.strategy.triplea.delegate.CombatMovePurchase;
import games.strategy.triplea.delegate.PurchaseDelegate;
import java.util.Optional;
import javax.annotation.Nullable;
import javax.swing.JFrame;
import org.triplea.java.collections.IntegerMap;

/**
 * The units a player plans to buy while making combat moves, with the "Buy Units During Combat
 * Move" game option on. The plan is bought when combat move is done.
 *
 * <p>The plan is also stored as pending production on the purchase delegate that follows combat
 * move, so that it is kept in a save game. That copy is only trusted when this client has no plan
 * of its own, which is the case right after loading a game.
 */
public class CombatMovePurchasePlan {
  @Nullable private GamePlayer player;
  private int round;
  @Nullable private IntegerMap<ProductionRule> purchase;

  /** Returns the current plan of {@code player} during its combat move, starting from a save. */
  public synchronized IntegerMap<ProductionRule> getForCombatMove(
      final GameData data, final GamePlayer gamePlayer) {
    if (purchase != null) {
      return Optional.ofNullable(getOwnPlan(data, gamePlayer))
          .map(IntegerMap::new)
          .orElseGet(IntegerMap::new);
    }
    return CombatMovePurchase.findPurchaseDelegateForCurrentCombatMove(data, gamePlayer)
        .map(PurchaseDelegate::getPendingProductionRules)
        .map(IntegerMap::new)
        .orElseGet(IntegerMap::new);
  }

  /**
   * Opens the purchase window during combat move, filled in with the current plan, and stores what
   * the player picks as the new plan. Must be called on the event dispatch thread.
   */
  public IntegerMap<ProductionRule> editDuringCombatMove(
      final JFrame parent,
      final GameData data,
      final GamePlayer gamePlayer,
      final UiContext uiContext) {
    final IntegerMap<ProductionRule> edited =
        TabbedProductionPanel.getProduction(
            gamePlayer, parent, data, false, getForCombatMove(data, gamePlayer), uiContext);
    setForCombatMove(data, gamePlayer, edited);
    return edited;
  }

  /** Stores the plan of {@code gamePlayer}, made during its combat move. */
  public synchronized void setForCombatMove(
      final GameData data,
      final GamePlayer gamePlayer,
      final IntegerMap<ProductionRule> newPurchase) {
    player = gamePlayer;
    round = data.getSequence().getRound();
    purchase = new IntegerMap<>(newPurchase);
    CombatMovePurchase.findPurchaseDelegateForCurrentCombatMove(data, gamePlayer)
        .ifPresent(delegate -> delegate.setPendingProductionRules(new IntegerMap<>(newPurchase)));
  }

  /**
   * Returns the plan to buy at the start of the purchase step that follows combat move, if the
   * player made one, and forgets it.
   */
  public synchronized Optional<IntegerMap<ProductionRule>> takeForPurchaseStep(
      final GameData data, final GamePlayer gamePlayer) {
    if (!CombatMovePurchase.isEnabled(data)) {
      return Optional.empty();
    }
    final IntegerMap<ProductionRule> plan =
        purchase != null ? getOwnPlan(data, gamePlayer) : pendingOfCurrentStep(data).orElse(null);
    clear();
    setPendingOfCurrentStep(data, null);
    return Optional.ofNullable(plan).filter(p -> p.totalValues() > 0).map(IntegerMap::new);
  }

  public synchronized void clear() {
    player = null;
    purchase = null;
  }

  @Nullable
  private IntegerMap<ProductionRule> getOwnPlan(final GameData data, final GamePlayer gamePlayer) {
    if (purchase == null || !gamePlayer.equals(player) || round != data.getSequence().getRound()) {
      return null;
    }
    return purchase;
  }

  /** Puts {@code plan} back as the pending production of the current purchase step. */
  public static void setPendingOfCurrentStep(
      final GameData data, @Nullable final IntegerMap<ProductionRule> plan) {
    try (GameData.Unlocker ignored = data.acquireReadLock()) {
      if (data.getSequence().getStep().getDelegate() instanceof PurchaseDelegate delegate) {
        delegate.setPendingProductionRules(plan);
      }
    }
  }

  private static Optional<IntegerMap<ProductionRule>> pendingOfCurrentStep(final GameData data) {
    try (GameData.Unlocker ignored = data.acquireReadLock()) {
      final IDelegate delegate = data.getSequence().getStep().getDelegate();
      return delegate instanceof PurchaseDelegate purchaseDelegate
          ? Optional.ofNullable(purchaseDelegate.getPendingProductionRules())
          : Optional.empty();
    }
  }
}
