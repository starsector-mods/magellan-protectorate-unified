package data.scripts;

import com.fs.starfarer.api.campaign.econ.MarketAPI;
import com.fs.starfarer.api.impl.campaign.ids.Conditions;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class MagellanModPlusPluginMarketTest {
    @Test
    void facilitiesAreOnlyRestoredOnLivingProtectorateMarkets() {
        MarketAPI market = mock(MarketAPI.class);
        when(market.getFactionId()).thenReturn("magellan_protectorate");
        assertTrue(MagellanModPlusPlugin.isProtectorateMarket(market));

        when(market.getFactionId()).thenReturn("player");
        assertFalse(MagellanModPlusPlugin.isProtectorateMarket(market));

        when(market.getFactionId()).thenReturn("magellan_protectorate");
        when(market.hasCondition(Conditions.DECIVILIZED)).thenReturn(true);
        assertFalse(MagellanModPlusPlugin.isProtectorateMarket(market));
        assertFalse(MagellanModPlusPlugin.isProtectorateMarket(null));
    }
}
