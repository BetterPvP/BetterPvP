package me.mykindos.betterpvp.shops.shops.items;

import me.mykindos.betterpvp.shops.shops.items.data.PolynomialData;
import org.apache.commons.math3.analysis.polynomials.PolynomialFunctionLagrangeForm;


public class DynamicShopItem extends ShopItem {

    private final PolynomialData polynomialData;
    /** Stock this server changed and has not yet added to the shared row. */
    private int unsaved;
    private final PolynomialFunctionLagrangeForm buyPolynomial;
    private final PolynomialFunctionLagrangeForm sellPolynomial;

    public DynamicShopItem(int id, String store, String itemKey, int order, PolynomialData polynomialData) {
        super(id, store, itemKey, order);
        this.polynomialData = polynomialData;

        var buyX = new double[]{0, polynomialData.getBaseStock(), polynomialData.getMaxStock()};
        var buyY = new double[]{polynomialData.getMaxBuyPrice(), polynomialData.getBaseBuyPrice(), polynomialData.getMinBuyPrice()};

        var sellX = new double[]{polynomialData.getMaxStock(), polynomialData.getBaseStock(), 0};
        var sellY = new double[]{polynomialData.getMinSellPrice(), polynomialData.getBaseSellPrice(), polynomialData.getMaxSellPrice()};

        this.buyPolynomial = new PolynomialFunctionLagrangeForm(buyX, buyY);
        this.sellPolynomial = new PolynomialFunctionLagrangeForm(sellX, sellY);
    }

    @Override
    public int getBuyPrice() {
        return (int) buyPolynomial.value(polynomialData.getCurrentStock());
    }

    @Override
    public int getSellPrice() {
        return (int) sellPolynomial.value(polynomialData.getCurrentStock());
    }

    public synchronized int getCurrentStock() {
        return polynomialData.getCurrentStock();
    }

    /** Changes this server's stock, remembering the change so it is added to the stock every server shares. */
    public synchronized void setCurrentStock(int amount) {
        unsaved += amount - polynomialData.getCurrentStock();
        polynomialData.setCurrentStock(amount);
    }

    /** Hands over what this server has changed since the last save, to be added to the shared stock. */
    public synchronized int takeUnsaved() {
        final int taken = unsaved;
        unsaved = 0;
        return taken;
    }

    /** Takes back a change that could not be saved, so the next save adds it. */
    public synchronized void giveBackUnsaved(int change) {
        unsaved += change;
    }

    /** Takes the shared stock as saved, keeping what this server has changed since. */
    public synchronized void loadStock(int saved) {
        polynomialData.setCurrentStock(saved + unsaved);
    }

    public int getBaseStock() {
        return polynomialData.getBaseStock();
    }

    public int getMaxStock() {
        return polynomialData.getMaxStock();
    }

}
