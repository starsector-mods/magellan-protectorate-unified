package data.campaign.fleets;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.LocationAPI;
import com.fs.starfarer.api.campaign.SectorAPI;
import com.fs.starfarer.api.campaign.StarSystemAPI;
import com.fs.starfarer.api.campaign.econ.EconomyAPI;
import com.fs.starfarer.api.campaign.econ.MarketAPI;
import com.fs.starfarer.api.impl.campaign.ids.Conditions;
import com.fs.starfarer.api.util.Misc;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.util.Collections;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

public class magellan_DisposableLevellerFleetManagerTest {

    @Test
    public void testRequiresLivingLevellerMarketAndCapsDesiredFleets() {
        SectorAPI sector = mock(SectorAPI.class);
        EconomyAPI economy = mock(EconomyAPI.class);
        StarSystemAPI system = mock(StarSystemAPI.class);
        MarketAPI protectorateMarket = mock(MarketAPI.class);
        MarketAPI levellerMarket = mock(MarketAPI.class);

        when(sector.getEconomy()).thenReturn(economy);
        when(protectorateMarket.isHidden()).thenReturn(false);
        when(protectorateMarket.getFactionId()).thenReturn("magellan_protectorate");
        when(protectorateMarket.getSize()).thenReturn(8);

        when(economy.getMarkets((LocationAPI) system)).thenReturn(Collections.singletonList(protectorateMarket));

        magellan_DisposableLevellerFleetManager manager = new magellan_DisposableLevellerFleetManager() {
            {
                this.currSpawnLoc = system;
            }
        };

        try (MockedStatic<Global> globalMock = mockStatic(Global.class);
             MockedStatic<Misc> miscMock = mockStatic(Misc.class)) {
            globalMock.when(Global::getSector).thenReturn(sector);
            miscMock.when(Misc::getCommissionFactionId).thenReturn(null);

            // No living Leveller market -> 0 fleets
            when(economy.getMarketsCopy()).thenReturn(Collections.singletonList(protectorateMarket));
            assertEquals(0, manager.getDesiredNumFleetsForSpawnLocation());

            // Decivilized Leveller market -> still 0 fleets
            when(levellerMarket.isHidden()).thenReturn(false);
            when(levellerMarket.isPlanetConditionMarketOnly()).thenReturn(false);
            when(levellerMarket.getFactionId()).thenReturn("magellan_leveller");
            when(levellerMarket.hasCondition(Conditions.DECIVILIZED)).thenReturn(true);
            when(economy.getMarketsCopy()).thenReturn(Collections.singletonList(levellerMarket));
            assertEquals(0, manager.getDesiredNumFleetsForSpawnLocation());

            // Living Leveller market + size-8 Protectorate world -> capped at 3
            when(levellerMarket.hasCondition(Conditions.DECIVILIZED)).thenReturn(false);
            when(levellerMarket.hasCondition("decivilized")).thenReturn(false);
            assertEquals(3, manager.getDesiredNumFleetsForSpawnLocation());

            // Size-3 Protectorate world -> (3 + 1) / 2 = 2
            when(protectorateMarket.getSize()).thenReturn(3);
            assertEquals(2, manager.getDesiredNumFleetsForSpawnLocation());
        }
    }
}
