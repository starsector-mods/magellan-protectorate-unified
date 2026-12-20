package data.scripts.magellan.listeners;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.SectorAPI;
import com.fs.starfarer.api.campaign.econ.EconomyAPI;
import com.fs.starfarer.api.campaign.econ.MarketAPI;
import com.fs.starfarer.api.impl.campaign.ids.Factions;
import com.fs.starfarer.api.impl.campaign.ids.Submarkets;
import data.campaign.ids.magellan_Submarkets;
import data.campaign.ids.magellan_Tags;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.util.Arrays;

import static org.mockito.Mockito.*;

public class MagellanIndieSubmarketListenerTest {

    @Test
    public void testCapturedIndieMarketGainsVanillaOpenMarket() {
        MarketAPI captured = mock(MarketAPI.class);
        when(captured.isHidden()).thenReturn(false);
        when(captured.isPlanetConditionMarketOnly()).thenReturn(false);
        when(captured.hasSubmarket(magellan_Submarkets.SUBMARKET_MAGELLAN_OPEN)).thenReturn(true);
        when(captured.hasTag(magellan_Tags.MAGELLAN_INDMARKET)).thenReturn(true);
        when(captured.getFactionId()).thenReturn(Factions.PLAYER);
        when(captured.hasSubmarket(Submarkets.SUBMARKET_OPEN)).thenReturn(false);

        MagellanIndieSubmarketListener.syncMarket(captured);

        verify(captured).addSubmarket(Submarkets.SUBMARKET_OPEN);
        verify(captured, never()).removeSubmarket(anyString());
    }

    @Test
    public void testRecapturedIndieOrPirateMarketRemovesDuplicateVanillaOpenMarket() {
        MarketAPI indieRetaken = mock(MarketAPI.class);
        when(indieRetaken.isHidden()).thenReturn(false);
        when(indieRetaken.isPlanetConditionMarketOnly()).thenReturn(false);
        when(indieRetaken.hasSubmarket(magellan_Submarkets.SUBMARKET_MAGELLAN_OPEN)).thenReturn(true);
        when(indieRetaken.hasTag(magellan_Tags.MAGELLAN_INDMARKET)).thenReturn(true);
        when(indieRetaken.getFactionId()).thenReturn(Factions.INDEPENDENT);
        when(indieRetaken.hasSubmarket(Submarkets.SUBMARKET_OPEN)).thenReturn(true);

        MarketAPI pirateNormal = mock(MarketAPI.class);
        when(pirateNormal.isHidden()).thenReturn(false);
        when(pirateNormal.isPlanetConditionMarketOnly()).thenReturn(false);
        when(pirateNormal.hasSubmarket(magellan_Submarkets.SUBMARKET_MAGELLAN_OPEN)).thenReturn(true);
        when(pirateNormal.hasTag(magellan_Tags.MAGELLAN_INDMARKET)).thenReturn(true);
        when(pirateNormal.getFactionId()).thenReturn(Factions.PIRATES);
        when(pirateNormal.hasSubmarket(Submarkets.SUBMARKET_OPEN)).thenReturn(false);

        MarketAPI unrelated = mock(MarketAPI.class);
        when(unrelated.isHidden()).thenReturn(false);
        when(unrelated.isPlanetConditionMarketOnly()).thenReturn(false);
        when(unrelated.hasSubmarket(magellan_Submarkets.SUBMARKET_MAGELLAN_OPEN)).thenReturn(false);
        when(unrelated.hasTag(magellan_Tags.MAGELLAN_INDMARKET)).thenReturn(false);
        when(unrelated.getFactionId()).thenReturn(Factions.HEGEMONY);

        SectorAPI sectorMock = mock(SectorAPI.class);
        EconomyAPI economyMock = mock(EconomyAPI.class);
        when(sectorMock.getEconomy()).thenReturn(economyMock);
        when(economyMock.getMarketsCopy()).thenReturn(Arrays.asList(indieRetaken, pirateNormal, unrelated));

        try (MockedStatic<Global> globalMock = mockStatic(Global.class)) {
            globalMock.when(Global::getSector).thenReturn(sectorMock);

            MagellanIndieSubmarketListener listener = new MagellanIndieSubmarketListener();
            listener.reportEconomyTick(0);

            verify(indieRetaken).removeSubmarket(Submarkets.SUBMARKET_OPEN);
            verify(pirateNormal, never()).addSubmarket(anyString());
            verify(pirateNormal, never()).removeSubmarket(anyString());
            verify(unrelated, never()).addSubmarket(anyString());
        }
    }
}
