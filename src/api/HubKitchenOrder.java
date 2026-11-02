package api;

import java.util.ArrayList;
import java.util.List;

/**
 * One service order waiting on the kitchen, as the Hub reports it.
 *
 * <p>Carries no money: a kitchen ticket is about what to make and where it goes. The Hub deliberately
 * omits prices, and the client must not add them.
 */
public class HubKitchenOrder {
    public Long id;
    public String serviceMode;   // EAT_IN | TAKEAWAY | DELIVERY
    public String state;         // PLACED | PREPARING | READY | COLLECTED
    public String tableNumber;   // null unless eat-in

    /** ISO-8601 as the Hub serialises it. */
    public String placedAt;

    public List<HubKitchenLine> items = new ArrayList<>();

    public static class HubKitchenLine {
        public String productName;
        public Integer quantity;
    }
}
