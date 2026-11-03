package api;

import java.math.BigDecimal;

/** One uncleared order from the Hub's persistent desktop-till queue. */
public class HubTillOrder {
    public Long id;
    public String reference;
    public BigDecimal totalAmount;
    public String paymentMethod;
    public String timestamp;
    public Integer itemCount;
    public Boolean refunded;
    public String serviceMode;
    public String orderState;
}
