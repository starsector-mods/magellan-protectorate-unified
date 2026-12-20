package data.scripts.campaign.intel;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.SettingsAPI;
import com.fs.starfarer.api.campaign.FactionAPI;
import com.fs.starfarer.api.campaign.SectorAPI;
import com.fs.starfarer.api.campaign.SectorEntityToken;
import com.fs.starfarer.api.campaign.comm.IntelInfoPlugin;
import com.fs.starfarer.api.campaign.comm.IntelInfoPlugin.ArrowData;
import com.fs.starfarer.api.campaign.comm.IntelManagerAPI;
import com.fs.starfarer.api.campaign.econ.EconomyAPI;
import com.fs.starfarer.api.campaign.econ.MarketAPI;
import com.fs.starfarer.api.campaign.listeners.ListenerManagerAPI;
import com.fs.starfarer.api.impl.campaign.ids.Tags;
import com.fs.starfarer.api.impl.campaign.intel.events.BaseEventIntel;
import com.fs.starfarer.api.impl.campaign.intel.events.BaseEventIntel.EventStageData;
import com.fs.starfarer.api.impl.campaign.intel.events.BaseEventIntel.StageIconSize;
import com.fs.starfarer.api.ui.TooltipMakerAPI;
import com.fs.starfarer.api.ui.TooltipMakerAPI.TooltipCreator;
import data.campaign.ids.magellan_Factions;
import data.campaign.ids.magellan_Tags;
import data.scripts.campaign.intel.magellan_LevellerInsurgencyIntel.LevellerOperation;
import data.scripts.campaign.intel.magellan_LevellerInsurgencyIntel.Stage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.awt.Color;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

public class magellan_LevellerInsurgencyIntelTest {

    private SectorAPI sectorMock;
    private IntelManagerAPI intelManagerMock;
    private EconomyAPI economyMock;
    private SettingsAPI settingsMock;
    private FactionAPI factionMock;
    private ListenerManagerAPI listenerManagerMock;

    @BeforeEach
    public void setUp() {
        sectorMock = mock(SectorAPI.class);
        intelManagerMock = mock(IntelManagerAPI.class);
        economyMock = mock(EconomyAPI.class);
        settingsMock = mock(SettingsAPI.class);
        factionMock = mock(FactionAPI.class);
        listenerManagerMock = mock(ListenerManagerAPI.class);

        com.fs.starfarer.api.campaign.CampaignClockAPI clockMock = mock(com.fs.starfarer.api.campaign.CampaignClockAPI.class);
        com.fs.starfarer.api.campaign.rules.MemoryAPI memoryMock = mock(com.fs.starfarer.api.campaign.rules.MemoryAPI.class);

        when(sectorMock.getClock()).thenReturn(clockMock);
        when(sectorMock.getListenerManager()).thenReturn(listenerManagerMock);
        when(sectorMock.getMemoryWithoutUpdate()).thenReturn(memoryMock);
        when(clockMock.getElapsedDaysSince(anyLong())).thenReturn(0.0f);
        when(sectorMock.getIntelManager()).thenReturn(intelManagerMock);
        when(sectorMock.getEconomy()).thenReturn(economyMock);
        when(sectorMock.getFaction(magellan_Factions.MG_LEVELLERS)).thenReturn(factionMock);
        when(sectorMock.getPlayerFaction()).thenReturn(factionMock);
        when(factionMock.getBaseUIColor()).thenReturn(Color.WHITE);
        when(factionMock.getDarkUIColor()).thenReturn(Color.DARK_GRAY);
        when(factionMock.getCrest()).thenReturn("graphics/Magellan/factions/crest_levellers.png");
        when(settingsMock.getSpriteName(anyString(), anyString())).thenAnswer(inv -> inv.getArgument(1));
        when(settingsMock.getColor(anyString())).thenReturn(Color.WHITE);
        when(settingsMock.getFloat(anyString())).thenReturn(1.0f);
        when(settingsMock.getString(anyString())).thenReturn("test");
    }

    @Test
    public void testBaseEventIntelStagesAndFlags() {
        try (MockedStatic<Global> globalMock = mockStatic(Global.class)) {
            globalMock.when(Global::getSector).thenReturn(sectorMock);
            globalMock.when(Global::getSettings).thenReturn(settingsMock);

            magellan_LevellerInsurgencyIntel intel = new magellan_LevellerInsurgencyIntel();

            assertTrue(intel instanceof BaseEventIntel);
            assertEquals(magellan_LevellerInsurgencyIntel.MAX_LOGISTICS, intel.getMaxProgress());
            assertFalse(intel.hasSmallDescription());
            assertTrue(intel.hasLargeDescription());
            assertFalse(intel.withMonthlyFactors());
            assertFalse(intel.withOneTimeFactors());

            EventStageData agitation = intel.getDataFor(Stage.AGITATION);
            EventStageData insurgency = intel.getDataFor(Stage.INSURGENCY);
            EventStageData revolution = intel.getDataFor(Stage.REVOLUTION);

            assertNotNull(agitation);
            assertEquals(0, agitation.progress);
            assertEquals(StageIconSize.SMALL, agitation.iconSize);
            assertFalse(agitation.showIconIfFirstStage);
            assertFalse(agitation.sendIntelUpdateOnReaching);

            assertNotNull(insurgency);
            assertEquals(100, insurgency.progress);
            assertEquals(StageIconSize.MEDIUM, insurgency.iconSize);
            assertFalse(insurgency.sendIntelUpdateOnReaching);

            assertNotNull(revolution);
            assertEquals(200, revolution.progress);
            assertEquals(StageIconSize.LARGE, revolution.iconSize);
            assertFalse(revolution.sendIntelUpdateOnReaching);

            assertNotNull(intel.getBarColor());
            assertNotNull(intel.getBarBracketColor());
            assertNotNull(intel.getStageIconImpl(Stage.AGITATION));
            assertNotNull(intel.getStageIconImpl(Stage.INSURGENCY));
            assertNotNull(intel.getStageIconImpl(Stage.REVOLUTION));
        }
    }

    @Test
    public void testIntelTags() {
        try (MockedStatic<Global> globalMock = mockStatic(Global.class)) {
            globalMock.when(Global::getSector).thenReturn(sectorMock);
            globalMock.when(Global::getSettings).thenReturn(settingsMock);

            magellan_LevellerInsurgencyIntel intel = new magellan_LevellerInsurgencyIntel();
            Set<String> tags = intel.getIntelTags(null);

            assertTrue(tags.contains(Tags.INTEL_MAJOR_EVENT));
            assertTrue(tags.contains(Tags.INTEL_MILITARY));
            assertTrue(tags.contains(Tags.INTEL_HOSTILITIES));
            assertTrue(tags.contains("Magellan"));
            assertFalse(tags.contains(magellan_Tags.INTEL_FACTIONS));
            assertFalse(tags.contains("factions"));
            assertTrue(tags.contains(magellan_Factions.MG_LEVELLERS));
            assertTrue(tags.contains(magellan_Factions.MG_PROTECTORATE));
        }
    }

    @Test
    public void testLogisticsRatingAndProgressSync() {
        try (MockedStatic<Global> globalMock = mockStatic(Global.class)) {
            globalMock.when(Global::getSector).thenReturn(sectorMock);
            globalMock.when(Global::getSettings).thenReturn(settingsMock);

            com.fs.starfarer.api.campaign.rules.MemoryAPI mem = sectorMock.getMemoryWithoutUpdate();
            java.util.Map<String, Object> store = new java.util.HashMap<>();
            doAnswer(inv -> {
                store.put(inv.getArgument(0), inv.getArgument(1));
                return null;
            }).when(mem).set(anyString(), any());
            when(mem.get(anyString())).thenAnswer(inv -> store.get(inv.getArgument(0)));

            magellan_LevellerInsurgencyIntel intel = new magellan_LevellerInsurgencyIntel();
            assertEquals(0, intel.getProgress());
            assertEquals(0.0f, intel.getProgressFraction(), 0.01f);
            assertEquals(0.0f, intel.getLogisticsRating(), 0.01f);

            magellan_LevellerInsurgencyIntel.setLogisticsScore(150);
            assertEquals(150, intel.getProgress());
            assertEquals(0.50f, intel.getProgressFraction(), 0.01f);
            assertEquals(0.50f, intel.getLogisticsRating(), 0.01f);

            // Economy tick syncs progress without mutating memory
            intel.reportEconomyTick(0);
            assertEquals(150, intel.getProgress());

            intel.setLogisticsRating(0.85f);
            assertEquals(0.85f, intel.getLogisticsRating(), 0.01f);
            assertEquals(255, intel.getProgress());

            // Clamping bounds
            intel.setLogisticsRating(1.5f);
            assertEquals(1.0f, intel.getLogisticsRating(), 0.01f);
            assertEquals(300, intel.getProgress());

            intel.setLogisticsRating(-0.2f);
            assertEquals(0.0f, intel.getLogisticsRating(), 0.01f);
            assertEquals(0, intel.getProgress());
        }
    }

    private static void setField(Object target, String fieldName, Object value) throws Exception {
        Class<?> c = target.getClass();
        while (c != null) {
            try {
                java.lang.reflect.Field f = c.getDeclaredField(fieldName);
                f.setAccessible(true);
                f.set(target, value);
                return;
            } catch (NoSuchFieldException e) {
                c = c.getSuperclass();
            }
        }
        throw new NoSuchFieldException(fieldName);
    }

    @Test
    public void testReadResolveRecoversPreUpgradeSaveState() throws Exception {
        try (MockedStatic<Global> globalMock = mockStatic(Global.class)) {
            globalMock.when(Global::getSector).thenReturn(sectorMock);
            globalMock.when(Global::getSettings).thenReturn(settingsMock);

            com.fs.starfarer.api.campaign.rules.MemoryAPI mem = sectorMock.getMemoryWithoutUpdate();
            when(mem.get("$" + magellan_LevellerInsurgencyIntel.MEMORY_KEY_LOGISTICS_SCORE)).thenReturn(175);

            magellan_LevellerInsurgencyIntel intel = new magellan_LevellerInsurgencyIntel();
            // Simulate legacy save deserializing into BaseEventIntel with null fields
            setField(intel, "stages", null);
            setField(intel, "factors", null);
            setField(intel, "random", null);
            setField(intel, "maxProgress", 0);
            intel.sortieLocations = null;
            intel.targetMarkets = null;
            intel.operations = null;

            when(sectorMock.hasScript(magellan_LevellerInsurgencyIntel.class)).thenReturn(false);
            when(listenerManagerMock.hasListener(intel)).thenReturn(false);
            clearInvocations(sectorMock, listenerManagerMock);

            assertSame(intel, intel.readResolve());

            assertNotNull(intel.getStages());
            assertEquals(3, intel.getStages().size());
            assertEquals(magellan_LevellerInsurgencyIntel.MAX_LOGISTICS, intel.getMaxProgress());
            assertNotNull(intel.getFactors());
            assertNotNull(intel.getRandom());
            assertEquals(175, intel.getProgress());
            verify(sectorMock).addScript(intel);
            verify(listenerManagerMock).addListener(intel);

            // Also safe when Global.getSector() is null during XStream deserialization
            globalMock.when(Global::getSector).thenReturn(null);
            setField(intel, "stages", null);
            setField(intel, "factors", null);
            setField(intel, "random", null);
            setField(intel, "maxProgress", 0);
            assertSame(intel, intel.readResolve());
            assertEquals(3, intel.getStages().size());
            assertEquals(magellan_LevellerInsurgencyIntel.MAX_LOGISTICS, intel.getMaxProgress());
        }
    }

    @Test
    public void testTargetMarketsAndSorties() {
        try (MockedStatic<Global> globalMock = mockStatic(Global.class)) {
            globalMock.when(Global::getSector).thenReturn(sectorMock);
            globalMock.when(Global::getSettings).thenReturn(settingsMock);

            magellan_LevellerInsurgencyIntel intel = new magellan_LevellerInsurgencyIntel();
            MarketAPI marketMock = mock(MarketAPI.class);
            SectorEntityToken entityMock = mock(SectorEntityToken.class);

            when(marketMock.getPrimaryEntity()).thenReturn(entityMock);

            intel.addTargetMarket(marketMock);
            assertTrue(intel.getTargetMarkets().contains(marketMock));
            assertTrue(intel.getActiveTargetColonies().contains(marketMock));
            assertFalse(intel.getActiveSortieLocations().contains(entityMock));

            SectorEntityToken sortieEntityMock = mock(SectorEntityToken.class);
            intel.addSortieLocation(sortieEntityMock);
            assertTrue(intel.getSortieLocations().contains(sortieEntityMock));
            assertTrue(intel.getActiveSortieLocations().contains(sortieEntityMock));
            assertFalse(intel.getActiveSortieLocations().contains(entityMock));

            assertEquals(sortieEntityMock, intel.getMapLocation(null));

            intel.removeTargetMarket(marketMock);
            assertFalse(intel.getTargetMarkets().contains(marketMock));

            intel.removeSortieLocation(sortieEntityMock);
            assertFalse(intel.getSortieLocations().contains(sortieEntityMock));
        }
    }

    @Test
    public void testProgressBarClampingAndLogisticsScoreKeyPrecedence() {
        assertEquals("[ |||||||||| ] 100%", magellan_LevellerInsurgencyIntel.getProgressBar(450, 300, 10));
        assertEquals("[ ---------- ] 0%", magellan_LevellerInsurgencyIntel.getProgressBar(-50, 300, 10));
        assertEquals("[ |||||----- ] 50%", magellan_LevellerInsurgencyIntel.getProgressBar(150, 300, 10));

        try (MockedStatic<Global> globalMock = mockStatic(Global.class)) {
            globalMock.when(Global::getSector).thenReturn(sectorMock);
            globalMock.when(Global::getSettings).thenReturn(settingsMock);

            com.fs.starfarer.api.campaign.rules.MemoryAPI mem = sectorMock.getMemoryWithoutUpdate();
            when(mem.get("$" + magellan_LevellerInsurgencyIntel.MEMORY_KEY_LOGISTICS_SCORE)).thenReturn(225);
            when(mem.get(magellan_LevellerInsurgencyIntel.MEMORY_KEY_LOGISTICS_SCORE)).thenReturn(50);

            assertEquals(225, magellan_LevellerInsurgencyIntel.getLogisticsScore());
        }
    }

    @Test
    public void testOperationsAndArrowData() {
        try (MockedStatic<Global> globalMock = mockStatic(Global.class)) {
            globalMock.when(Global::getSector).thenReturn(sectorMock);
            globalMock.when(Global::getSettings).thenReturn(settingsMock);

            magellan_LevellerInsurgencyIntel intel = new magellan_LevellerInsurgencyIntel();
            SectorEntityToken originMock = mock(SectorEntityToken.class);
            SectorEntityToken targetMock = mock(SectorEntityToken.class);
            MarketAPI marketMock = mock(MarketAPI.class);
            com.fs.starfarer.api.campaign.LocationAPI locMock = mock(com.fs.starfarer.api.campaign.LocationAPI.class);

            when(originMock.getContainingLocation()).thenReturn(locMock);
            when(targetMock.getContainingLocation()).thenReturn(locMock);

            LevellerOperation op = new LevellerOperation(
                    "Arms Smuggling Run", originMock, targetMock, marketMock, 0.8f, "Active"
            );

            intel.addOperation(op);
            assertTrue(intel.getOperations().contains(op));

            List<ArrowData> arrows = intel.getArrowData(null);
            assertEquals(1, arrows.size());
            assertEquals(originMock, arrows.get(0).from);
            assertEquals(targetMock, arrows.get(0).to);

            intel.removeOperation(op);
            assertFalse(intel.getOperations().contains(op));
        }
    }

    @Test
    public void testCreateIntelInfoStageDescriptionsAndTooltips() {
        try (MockedStatic<Global> globalMock = mockStatic(Global.class)) {
            globalMock.when(Global::getSector).thenReturn(sectorMock);
            globalMock.when(Global::getSettings).thenReturn(settingsMock);

            com.fs.starfarer.api.campaign.rules.MemoryAPI mem = sectorMock.getMemoryWithoutUpdate();
            when(mem.get("$" + magellan_LevellerInsurgencyIntel.MEMORY_KEY_LOGISTICS_SCORE)).thenReturn(140);

            magellan_LevellerInsurgencyIntel intel = new magellan_LevellerInsurgencyIntel();
            TooltipMakerAPI infoMock = mock(TooltipMakerAPI.class);

            intel.createIntelInfo(infoMock, IntelInfoPlugin.ListInfoMode.INTEL);
            verify(infoMock, atLeastOnce()).addPara(eq(intel.getName()), any(), anyFloat());

            // Only active stage (INSURGENCY for score=140) writes stage description
            TooltipMakerAPI inactiveMock = mock(TooltipMakerAPI.class);
            intel.addStageDescriptionText(inactiveMock, 600f, Stage.AGITATION);
            verifyNoInteractions(inactiveMock);

            TooltipMakerAPI activeMock = mock(TooltipMakerAPI.class);
            intel.addStageDescriptionText(activeMock, 600f, Stage.INSURGENCY);
            verify(activeMock, atLeastOnce()).addPara(contains("Operational Readiness:"), anyFloat(), any(), any(), any(String[].class));

            // afterStageDescriptions renders headings without ASCII progress bar
            TooltipMakerAPI afterMock = mock(TooltipMakerAPI.class);
            intel.afterStageDescriptions(afterMock);
            verify(afterMock, atLeastOnce()).addSectionHeading(contains("Infiltrated Colonies"), any(), anyFloat());
            verify(afterMock, atLeastOnce()).addSectionHeading(contains("Active Partisan Sorties"), any(), anyFloat());
            verify(afterMock, atLeastOnce()).addSectionHeading(contains("Dual-Path Strategic Guidance"), any(), anyFloat());
            verify(afterMock, never()).addPara(contains("[ |"), anyFloat(), any(), any(), any(String[].class));

            // Bar and stage tooltips render cleanly
            TooltipCreator barTip = intel.getBarTooltip();
            assertNotNull(barTip);
            TooltipMakerAPI tipMock = mock(TooltipMakerAPI.class);
            barTip.createTooltip(tipMock, false, null);
            verify(tipMock, atLeastOnce()).addPara(contains("Insurgency logistics:"), anyFloat(), any(Color.class), any(String[].class));

            for (Stage s : Stage.values()) {
                TooltipCreator stageTip = intel.getStageTooltipImpl(s);
                assertNotNull(stageTip);
                TooltipMakerAPI stageTipMock = mock(TooltipMakerAPI.class);
                stageTip.createTooltip(stageTipMock, false, null);
                verify(stageTipMock, atLeastOnce()).addTitle(anyString(), any());
            }
        }
    }

    @Test
    public void testSingletonAndCreationAccessors() {
        try (MockedStatic<Global> globalMock = mockStatic(Global.class)) {
            globalMock.when(Global::getSector).thenReturn(sectorMock);
            globalMock.when(Global::getSettings).thenReturn(settingsMock);

            when(intelManagerMock.getFirstIntel(magellan_LevellerInsurgencyIntel.class)).thenReturn(null);
            assertNull(magellan_LevellerInsurgencyIntel.get());

            magellan_LevellerInsurgencyIntel created = magellan_LevellerInsurgencyIntel.getOrCreate();
            assertNotNull(created);
            verify(intelManagerMock).addIntel(created);

            when(intelManagerMock.getFirstIntel(magellan_LevellerInsurgencyIntel.class)).thenReturn(created);
            assertSame(created, magellan_LevellerInsurgencyIntel.get());
            assertSame(created, magellan_LevellerInsurgencyIntel.getInstance());
        }
    }
}
