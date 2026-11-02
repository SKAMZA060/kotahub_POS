package api;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * One meal on the Hub's food menu.
 *
 * <p>Mirrors the Hub's FoodMenuDTO.MenuMeal. The Hub does the recipe arithmetic, so this is a read
 * model: nothing here is recalculated on the till.
 */
public class HubMeal {
    public Long id;
    public String productName;
    public Double unitPrice;

    /** Raw storage key, informational. */
    public String imageKey;

    /** Presigned and ready to load; null when the meal has no photo. */
    public String imageUrl;

    /** Cost of the materials for one unit, or null when a material has no cost price. */
    public BigDecimal unitCost;

    /** Selling price minus unitCost, or null when the cost is unknown. Never assume zero. */
    public Double unitMargin;

    /** False when a material is short. The same rounding the sale uses decides this. */
    public boolean available;

    /** Why it cannot be made, e.g. "no Polony". Null when it can. */
    public String unavailableReason;

    public List<HubRecipeLine> recipe = new ArrayList<>();

    /** True when the till may offer it right now. */
    public boolean sellable() {
        return available && unitPrice != null;
    }
}
