package api;

/** Shop details reported by Hub for the active terminal session. */
public class HubShopProfile {
    public String shopName;
    public String city;
    public String province;
    public String address;
    public String phone;
    public String ownerName;

    /** RETAIL or FOOD_SERVICE. */
    public String businessType;

    /**
     * True when the food screens should exist on this terminal. The Hub answers this from the plan
     * AND the shop's own switch, so the till never has to guess or probe.
     */
    public boolean foodServiceEnabled;

    public boolean isFoodService() {
        return foodServiceEnabled;
    }

    public String displayLocation() {
        StringBuilder location = new StringBuilder();
        append(location, city);
        append(location, province);
        return location.toString();
    }

    private static void append(StringBuilder target, String value) {
        if (value != null && !value.isBlank()) {
            if (!target.isEmpty()) {
                target.append(", ");
            }
            target.append(value.trim());
        }
    }
}
