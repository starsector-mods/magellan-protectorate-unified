package data.scripts.magellan.submarkets;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.FactionAPI;
import com.fs.starfarer.api.campaign.RepLevel;
import com.fs.starfarer.api.campaign.SectorAPI;
import com.fs.starfarer.api.campaign.SubmarketPlugin.TransferAction;
import com.fs.starfarer.api.campaign.econ.MarketAPI;
import com.fs.starfarer.api.campaign.econ.SubmarketAPI;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

public class MagellanFactionShipMarketsTest {

    @Test
    public void testSkytigersUsesSubmarketFactionAndHandlesNulls() {
        SectorAPI sector = mock(SectorAPI.class);
        FactionAPI playerFaction = mock(FactionAPI.class);
        FactionAPI protectorateFaction = mock(FactionAPI.class);
        FactionAPI startigersFaction = mock(FactionAPI.class);
        MarketAPI market = mock(MarketAPI.class);
        SubmarketAPI submarket = mock(SubmarketAPI.class);
        FleetMemberAPI destroyer = mock(FleetMemberAPI.class);
        ShipHullSpecAPI spec = mock(ShipHullSpecAPI.class);

        when(sector.getFaction("player")).thenReturn(playerFaction);
        when(submarket.getMarket()).thenReturn(market);
        when(market.getFaction()).thenReturn(protectorateFaction);
        when(submarket.getFaction()).thenReturn(startigersFaction);
        when(startigersFaction.getDisplayName()).thenReturn("Skytiger Guard");
        when(destroyer.getHullSpec()).thenReturn(spec);
        when(spec.getHullSize()).thenReturn(HullSize.DESTROYER);

        // Market faction is Friendly, but submarket faction (Skytigers) is Neutral -> must block!
        when(protectorateFaction.getRelationshipLevel(playerFaction)).thenReturn(RepLevel.FRIENDLY);
        when(startigersFaction.getRelationshipLevel(playerFaction)).thenReturn(RepLevel.NEUTRAL);

        try (MockedStatic<Global> globalMock = mockStatic(Global.class)) {
            globalMock.when(Global::getSector).thenReturn(sector);

            SkytigersShipMarket plugin = new SkytigersShipMarket();
            plugin.init(submarket);

            assertFalse(plugin.isEnabled(null));
            assertTrue(plugin.isIllegalOnSubmarket(destroyer, TransferAction.PLAYER_BUY));
            assertTrue(plugin.getIllegalTransferText(destroyer, TransferAction.PLAYER_BUY).contains("Skytiger Guard"));
            assertTrue(plugin.getTooltipAppendix(null).contains("Skytiger Guard"));

            // Null submarket faction must not NPE
            when(submarket.getFaction()).thenReturn(null);
            assertFalse(plugin.isEnabled(null));
            assertTrue(plugin.isIllegalOnSubmarket(destroyer, TransferAction.PLAYER_BUY));
            assertEquals("", plugin.getIllegalTransferText(destroyer, TransferAction.PLAYER_BUY));
        }
    }

    @Test
    public void testBlackcollarHandlesNullSubmarketFactionSafely() {
        SectorAPI sector = mock(SectorAPI.class);
        MarketAPI market = mock(MarketAPI.class);
        SubmarketAPI submarket = mock(SubmarketAPI.class);
        FleetMemberAPI cruiser = mock(FleetMemberAPI.class);
        ShipHullSpecAPI spec = mock(ShipHullSpecAPI.class);

        when(submarket.getMarket()).thenReturn(market);
        when(submarket.getFaction()).thenReturn(null);
        when(cruiser.getHullSpec()).thenReturn(spec);
        when(spec.getHullSize()).thenReturn(HullSize.CRUISER);

        try (MockedStatic<Global> globalMock = mockStatic(Global.class)) {
            globalMock.when(Global::getSector).thenReturn(sector);

            BlackcollarShipMarket plugin = new BlackcollarShipMarket();
            plugin.init(submarket);

            assertFalse(plugin.isEnabled(null));
            assertTrue(plugin.isIllegalOnSubmarket(cruiser, TransferAction.PLAYER_BUY));
            assertEquals("", plugin.getIllegalTransferText(cruiser, TransferAction.PLAYER_BUY));
        }
    }
}
