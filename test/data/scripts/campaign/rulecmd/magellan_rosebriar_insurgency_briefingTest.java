package data.scripts.campaign.rulecmd;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.SettingsAPI;
import com.fs.starfarer.api.campaign.InteractionDialogAPI;
import com.fs.starfarer.api.campaign.SectorAPI;
import com.fs.starfarer.api.campaign.TextPanelAPI;
import com.fs.starfarer.api.campaign.comm.IntelManagerAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import data.scripts.campaign.intel.magellan_LevellerInsurgencyIntel;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.awt.Color;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.*;

public class magellan_rosebriar_insurgency_briefingTest {

    private SectorAPI sectorMock;
    private SettingsAPI settingsMock;
    private IntelManagerAPI intelManagerMock;
    private MemoryAPI memoryMock;
    private InteractionDialogAPI dialogMock;
    private TextPanelAPI textPanelMock;

    @BeforeEach
    public void setUp() {
        sectorMock = mock(SectorAPI.class);
        settingsMock = mock(SettingsAPI.class);
        intelManagerMock = mock(IntelManagerAPI.class);
        memoryMock = mock(MemoryAPI.class);
        dialogMock = mock(InteractionDialogAPI.class);
        textPanelMock = mock(TextPanelAPI.class);
        com.fs.starfarer.api.campaign.listeners.ListenerManagerAPI listenerManagerMock = mock(com.fs.starfarer.api.campaign.listeners.ListenerManagerAPI.class);

        when(sectorMock.getIntelManager()).thenReturn(intelManagerMock);
        when(sectorMock.getMemoryWithoutUpdate()).thenReturn(memoryMock);
        when(sectorMock.getListenerManager()).thenReturn(listenerManagerMock);
        when(dialogMock.getTextPanel()).thenReturn(textPanelMock);
        when(settingsMock.getColor(anyString())).thenReturn(Color.YELLOW);
        when(settingsMock.getDesignTypeColor(anyString())).thenReturn(Color.YELLOW);
    }

    @Test
    public void testExecuteSpawnsIntelAndPrintsBriefing() {
        try (MockedStatic<Global> globalMock = mockStatic(Global.class)) {
            globalMock.when(Global::getSector).thenReturn(sectorMock);
            globalMock.when(Global::getSettings).thenReturn(settingsMock);
            when(memoryMock.get("$magellan_leveller_logistics_score")).thenReturn(120);

            magellan_rosebriar_insurgency_briefing cmd = new magellan_rosebriar_insurgency_briefing();
            boolean result = cmd.execute("magellan_rosebriar_insurgency_briefing", dialogMock, Collections.emptyList(), Collections.emptyMap());

            assertTrue(result);
            verify(intelManagerMock).addIntel(any(magellan_LevellerInsurgencyIntel.class));
            verify(textPanelMock, atLeastOnce()).addParagraph(anyString(), any());
        }
    }

    @Test
    public void testExecuteResolvesSystemAndMarketDisplayNames() {
        com.fs.starfarer.api.campaign.econ.EconomyAPI economyMock = mock(com.fs.starfarer.api.campaign.econ.EconomyAPI.class);
        com.fs.starfarer.api.campaign.StarSystemAPI sysMock = mock(com.fs.starfarer.api.campaign.StarSystemAPI.class);
        com.fs.starfarer.api.campaign.econ.MarketAPI mktMock = mock(com.fs.starfarer.api.campaign.econ.MarketAPI.class);
        data.campaign.fleets.magellan_LevellerInsurgencyManager managerMock = mock(data.campaign.fleets.magellan_LevellerInsurgencyManager.class);
        com.fs.starfarer.api.campaign.CampaignFleetAPI fleetMock = mock(com.fs.starfarer.api.campaign.CampaignFleetAPI.class);
        MemoryAPI fleetMem = mock(MemoryAPI.class);

        when(sectorMock.getEconomy()).thenReturn(economyMock);
        when(sectorMock.getStarSystem("magellan_secundus")).thenReturn(sysMock);
        when(sysMock.getBaseName()).thenReturn("Voscune Secundus");
        when(economyMock.getMarket("magellan_planet_jeshad")).thenReturn(mktMock);
        when(mktMock.getName()).thenReturn("Jeshad");
        when(memoryMock.get(data.campaign.fleets.magellan_LevellerInsurgencyManager.KEY)).thenReturn(managerMock);
        when(managerMock.getActiveFleets()).thenReturn(Collections.singletonList(fleetMock));
        when(fleetMock.getName()).thenReturn("Leveller Commerce Raider");
        when(fleetMock.getMemoryWithoutUpdate()).thenReturn(fleetMem);
        when(fleetMem.getString(data.campaign.fleets.magellan_LevellerInsurgencyManager.FLAG_TARGET_SYSTEM)).thenReturn("magellan_secundus");
        when(fleetMem.getString(data.campaign.fleets.magellan_LevellerInsurgencyManager.FLAG_TARGET_MARKET)).thenReturn("magellan_planet_jeshad");

        try (MockedStatic<Global> globalMock = mockStatic(Global.class)) {
            globalMock.when(Global::getSector).thenReturn(sectorMock);
            globalMock.when(Global::getSettings).thenReturn(settingsMock);

            magellan_rosebriar_insurgency_briefing cmd = new magellan_rosebriar_insurgency_briefing();
            assertTrue(cmd.execute("magellan_rosebriar_insurgency_briefing", dialogMock, Collections.emptyList(), Collections.emptyMap()));

            verify(textPanelMock).addParagraph(contains("Voscune Secundus"), any());
            verify(textPanelMock).addParagraph(contains("(Jeshad)"), any());
        }
    }

    @Test
    public void testAddLevellerLogisticsScoreClampsAtMax300() {
        java.util.Map<String, Object> store = new java.util.HashMap<>();
        doAnswer(inv -> {
            store.put(inv.getArgument(0), inv.getArgument(1));
            return null;
        }).when(memoryMock).set(anyString(), any());
        when(memoryMock.get(anyString())).thenAnswer(inv -> store.get(inv.getArgument(0)));

        try (MockedStatic<Global> globalMock = mockStatic(Global.class)) {
            globalMock.when(Global::getSector).thenReturn(sectorMock);

            magellan_LevellerInsurgencyIntel.setLogisticsScore(250);
            magellan_addLevellerLogisticsScore cmd = new magellan_addLevellerLogisticsScore();
            com.fs.starfarer.api.util.Misc.Token token = new com.fs.starfarer.api.util.Misc.Token("150", com.fs.starfarer.api.util.Misc.TokenType.LITERAL);

            assertTrue(cmd.execute("test", dialogMock, Collections.singletonList(token), Collections.emptyMap()));
            assertEquals(300, magellan_LevellerInsurgencyIntel.getLogisticsScore());
        }
    }
}
