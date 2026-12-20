package data.scripts.magellan.listeners;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.econ.MarketAPI;
import com.fs.starfarer.api.campaign.listeners.EconomyTickListener;
import com.fs.starfarer.api.impl.campaign.ids.Factions;
import com.fs.starfarer.api.impl.campaign.ids.Submarkets;
import data.campaign.ids.magellan_Submarkets;
import data.campaign.ids.magellan_Tags;

import java.util.List;

/**
 * Transient economy listener ensuring Magellan independent/pirate markets that rely on
 * {@code magellan_open_market} (which hides itself when owned by other factions) gain a standard
 * vanilla {@code open_market} when captured by another faction, and avoid duplicate open markets
 * if retaken by Independents or Pirates.
 */
public class MagellanIndieSubmarketListener implements EconomyTickListener {

    @Override
    public void reportEconomyTick(int iterIndex) {
        syncAllMarkets();
    }

    @Override
    public void reportEconomyMonthEnd() {
        syncAllMarkets();
    }

    public static void syncAllMarkets() {
        if (Global.getSector() == null || Global.getSector().getEconomy() == null) {
            return;
        }
        List<MarketAPI> markets = Global.getSector().getEconomy().getMarketsCopy();
        if (markets == null) {
            return;
        }
        for (MarketAPI market : markets) {
            syncMarket(market);
        }
    }

    public static void syncMarket(MarketAPI market) {
        if (market == null || market.isHidden() || market.isPlanetConditionMarketOnly()) {
            return;
        }
        boolean hasMagellanOpen = market.hasSubmarket(magellan_Submarkets.SUBMARKET_MAGELLAN_OPEN);
        boolean hasIndieTag = market.hasTag(magellan_Tags.MAGELLAN_INDMARKET);
        if (!hasMagellanOpen && !hasIndieTag) {
            return;
        }

        String factionId = market.getFactionId();
        if (factionId == null) {
            return;
        }

        boolean isIndieOrPirate = Factions.INDEPENDENT.equals(factionId) || Factions.PIRATES.equals(factionId);
        if (!isIndieOrPirate) {
            if (!market.hasSubmarket(Submarkets.SUBMARKET_OPEN)) {
                market.addSubmarket(Submarkets.SUBMARKET_OPEN);
            }
        } else if (hasMagellanOpen && market.hasSubmarket(Submarkets.SUBMARKET_OPEN)) {
            market.removeSubmarket(Submarkets.SUBMARKET_OPEN);
        }
    }
}
