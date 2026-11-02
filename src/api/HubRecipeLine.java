package api;

import java.math.BigDecimal;

/** One material a meal consumes per unit. Read-only on the till: recipes are edited in the Hub. */
public class HubRecipeLine {
    public Long componentProductId;
    public BigDecimal quantity;
}
