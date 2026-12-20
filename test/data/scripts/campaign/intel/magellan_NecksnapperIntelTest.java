package data.scripts.campaign.intel;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.SettingsAPI;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.FactionAPI;
import com.fs.starfarer.api.campaign.LocationAPI;
import com.fs.starfarer.api.campaign.SectorAPI;
import com.fs.starfarer.api.campaign.comm.IntelInfoPlugin.ArrowData;
import com.fs.starfarer.api.campaign.comm.IntelInfoPlugin.ListInfoMode;
import com.fs.starfarer.api.campaign.listeners.ListenerManagerAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.impl.campaign.fleets.RouteLocationCalculator;
import com.fs.starfarer.api.impl.campaign.ids.Tags;
import com.fs.starfarer.api.impl.campaign.intel.events.BaseEventIntel;
import com.fs.starfarer.api.impl.campaign.intel.events.BaseEventIntel.EventStageData;
import com.fs.starfarer.api.impl.campaign.intel.events.BaseEventIntel.StageIconSize;
import com.fs.starfarer.api.ui.TooltipMakerAPI;
import com.fs.starfarer.api.ui.TooltipMakerAPI.TooltipCreator;
import data.campaign.fleets.magellan_NecksnapperManager;
import data.campaign.ids.magellan_Factions;
import data.scripts.campaign.intel.magellan_NecksnapperIntel.Stage;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.lwjgl.util.vector.Vector2f;
import org.mockito.MockedStatic;

import java.awt.Color;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

public class magellan_NecksnapperIntelTest {

    private MockedStatic<Global> globalMock;
    private MockedStatic<RouteLocationCalculator> routeCalcMock;
    private SectorAPI sectorMock;
    private MemoryAPI memoryMock;
    private SettingsAPI settingsMock;
    private ListenerManagerAPI listenerManagerMock;

    @BeforeEach
    public void setUp() {
        globalMock = mockStatic(Global.class);
        routeCalcMock = mockStatic(RouteLocationCalculator.class);

        sectorMock = mock(SectorAPI.class);
        memoryMock = mock(MemoryAPI.class);
        settingsMock = mock(SettingsAPI.class);
        listenerManagerMock = mock(ListenerManagerAPI.class);

        FactionAPI playerFactionMock = mock(FactionAPI.class);
        when(playerFactionMock.getBaseUIColor()).thenReturn(Color.WHITE);
        when(playerFactionMock.getDarkUIColor()).thenReturn(Color.DARK_GRAY);

        FactionAPI protectorateMock = mock(FactionAPI.class);
        when(protectorateMock.getBaseUIColor()).thenReturn(Color.LIGHT_GRAY);
        when(protectorateMock.getDarkUIColor()).thenReturn(Color.DARK_GRAY);
        when(protectorateMock.getCrest()).thenReturn("graphics/Magellan/factions/crest_protectorate.png");

        FactionAPI startigersMock = mock(FactionAPI.class);
        when(startigersMock.getCrest()).thenReturn("graphics/Magellan/factions/crest_skytigers.png");

        FactionAPI blackcollarMock = mock(FactionAPI.class);
        when(blackcollarMock.getCrest()).thenReturn("graphics/Magellan/factions/crest_blackcollar.png");

        com.fs.starfarer.api.campaign.CampaignClockAPI clockMock = mock(com.fs.starfarer.api.campaign.CampaignClockAPI.class);
        when(clockMock.getElapsedDaysSince(anyLong())).thenReturn(0.0f);

        globalMock.when(Global::getSector).thenReturn(sectorMock);
        globalMock.when(Global::getSettings).thenReturn(settingsMock);
        when(sectorMock.getClock()).thenReturn(clockMock);
        when(sectorMock.getMemoryWithoutUpdate()).thenReturn(memoryMock);
        when(sectorMock.getListenerManager()).thenReturn(listenerManagerMock);
        when(sectorMock.getPlayerFaction()).thenReturn(playerFactionMock);
        when(sectorMock.getFaction(magellan_Factions.MG_PROTECTORATE)).thenReturn(protectorateMock);
        when(sectorMock.getFaction(magellan_Factions.MG_SKYTIGER)).thenReturn(startigersMock);
        when(sectorMock.getFaction(magellan_Factions.MG_BLACKCOLLAR)).thenReturn(blackcollarMock);

        when(settingsMock.getSpriteName(anyString(), anyString())).thenReturn("sprite");
        when(settingsMock.getColor(anyString())).thenReturn(Color.WHITE);
        when(settingsMock.getFloat(anyString())).thenReturn(2000f);
    }

    @AfterEach
    public void tearDown() {
        if (globalMock != null) {
            globalMock.close();
        }
        if (routeCalcMock != null) {
            routeCalcMock.close();
        }
    }

    @Test
    public void testBaseEventIntelStagesTagsAndFlags() {
        magellan_NecksnapperIntel intel = new magellan_NecksnapperIntel();

        assertTrue(intel instanceof BaseEventIntel);
        assertEquals(magellan_NecksnapperIntel.MAX_THREAT, intel.getMaxProgress());
        assertFalse(intel.hasSmallDescription());
        assertTrue(intel.hasLargeDescription());
        assertTrue(intel.isEventProgressANegativeThingForThePlayer());
        assertFalse(intel.withMonthlyFactors());
        assertFalse(intel.withOneTimeFactors());

        EventStageData inactive = intel.getDataFor(Stage.INACTIVE);
        EventStageData warning = intel.getDataFor(Stage.WARNING);
        EventStageData crisis = intel.getDataFor(Stage.CRISIS);
        EventStageData climax = intel.getDataFor(Stage.CLIMAX);

        assertNotNull(inactive);
        assertEquals(0, inactive.progress);
        assertEquals(StageIconSize.SMALL, inactive.iconSize);
        assertFalse(inactive.showIconIfFirstStage);
        assertFalse(inactive.sendIntelUpdateOnReaching);

        assertNotNull(warning);
        assertEquals(100, warning.progress);
        assertEquals(StageIconSize.SMALL, warning.iconSize);
        assertFalse(warning.sendIntelUpdateOnReaching);

        assertNotNull(crisis);
        assertEquals(200, crisis.progress);
        assertEquals(StageIconSize.MEDIUM, crisis.iconSize);
        assertFalse(crisis.sendIntelUpdateOnReaching);

        assertNotNull(climax);
        assertEquals(300, climax.progress);
        assertEquals(StageIconSize.LARGE, climax.iconSize);
        assertFalse(climax.sendIntelUpdateOnReaching);

        Set<String> tags = intel.getIntelTags(null);
        assertTrue(tags.contains(Tags.INTEL_MAJOR_EVENT));
        assertTrue(tags.contains(Tags.INTEL_MILITARY));
        assertTrue(tags.contains(Tags.INTEL_HOSTILITIES));
        assertTrue(tags.contains("Magellan"));
        assertTrue(tags.contains(magellan_Factions.MG_PROTECTORATE));

        assertEquals("graphics/Magellan/factions/crest_skytigers.png", intel.getStageIconImpl(Stage.WARNING));
        assertEquals("graphics/Magellan/factions/crest_blackcollar.png", intel.getStageIconImpl(Stage.CRISIS));
        assertEquals("graphics/Magellan/factions/crest_protectorate.png", intel.getStageIconImpl(Stage.CLIMAX));
    }

    @Test
    public void testProgressSyncAndCooldownBehavior() {
        when(memoryMock.getFloat(magellan_NecksnapperManager.KEY)).thenReturn(245f);
        when(memoryMock.contains(magellan_NecksnapperManager.COOLDOWN_KEY)).thenReturn(false);

        magellan_NecksnapperIntel intel = new magellan_NecksnapperIntel();
        assertEquals(245, intel.getProgress());
        assertEquals(245f / 350f, intel.getProgressFraction(), 0.001f);

        // Clamp above max
        when(memoryMock.getFloat(magellan_NecksnapperManager.KEY)).thenReturn(500f);
        assertEquals(350, intel.getProgress());

        // Cooldown forces progress to 0
        when(memoryMock.contains(magellan_NecksnapperManager.COOLDOWN_KEY)).thenReturn(true);
        assertEquals(0, intel.getProgress());
        assertEquals(0f, intel.getProgressFraction(), 0.001f);

        // Economy tick only syncs without mutating threat
        intel.reportEconomyTick(0);
        verify(memoryMock, never()).set(eq(magellan_NecksnapperManager.KEY), any());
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
        when(memoryMock.getFloat(magellan_NecksnapperManager.KEY)).thenReturn(210f);
        when(memoryMock.contains(magellan_NecksnapperManager.COOLDOWN_KEY)).thenReturn(false);

        magellan_NecksnapperIntel intel = new magellan_NecksnapperIntel();
        setField(intel, "stages", null);
        setField(intel, "factors", null);
        setField(intel, "random", null);
        setField(intel, "maxProgress", 0);

        when(sectorMock.hasScript(magellan_NecksnapperIntel.class)).thenReturn(false);
        when(listenerManagerMock.hasListener(intel)).thenReturn(false);
        clearInvocations(sectorMock, listenerManagerMock);

        assertSame(intel, intel.readResolve());

        assertEquals(4, intel.getStages().size());
        assertEquals(magellan_NecksnapperIntel.MAX_THREAT, intel.getMaxProgress());
        assertNotNull(intel.getFactors());
        assertNotNull(intel.getRandom());
        assertEquals(210, intel.getProgress());
        verify(sectorMock).addScript(intel);
        verify(listenerManagerMock).addListener(intel);

        // Safe when Global.getSector() is null during deserialization
        globalMock.when(Global::getSector).thenReturn(null);
        setField(intel, "stages", null);
        setField(intel, "factors", null);
        setField(intel, "random", null);
        setField(intel, "maxProgress", 0);
        assertSame(intel, intel.readResolve());
        assertEquals(4, intel.getStages().size());
        assertEquals(magellan_NecksnapperIntel.MAX_THREAT, intel.getMaxProgress());
    }

    @Test
    public void testGetArrowData_NoHunterFleet() {
        when(memoryMock.get(magellan_NecksnapperManager.HUNTER_FLEET_KEY)).thenReturn(null);

        magellan_NecksnapperIntel intel = new magellan_NecksnapperIntel();
        List<ArrowData> arrows = intel.getArrowData(null);

        assertNotNull(arrows);
        assertTrue(arrows.isEmpty());
    }

    @Test
    public void testGetArrowData_ActiveHunterFleet() {
        CampaignFleetAPI hunterMock = mock(CampaignFleetAPI.class);
        CampaignFleetAPI playerMock = mock(CampaignFleetAPI.class);
        LocationAPI hunterLoc = mock(LocationAPI.class);
        LocationAPI playerLoc = mock(LocationAPI.class);

        when(hunterMock.isAlive()).thenReturn(true);
        when(hunterMock.getContainingLocation()).thenReturn(hunterLoc);
        when(playerMock.getContainingLocation()).thenReturn(playerLoc);
        when(sectorMock.getPlayerFleet()).thenReturn(playerMock);
        when(memoryMock.get(magellan_NecksnapperManager.HUNTER_FLEET_KEY)).thenReturn(hunterMock);

        magellan_NecksnapperIntel intel = new magellan_NecksnapperIntel();
        List<ArrowData> arrows = intel.getArrowData(null);

        assertNotNull(arrows);
        assertEquals(1, arrows.size());
        ArrowData arrow = arrows.get(0);
        assertEquals(hunterMock, arrow.from);
        assertEquals(playerMock, arrow.to);
        assertEquals(new Color(240, 70, 50, 200), arrow.color);
        assertEquals(15f, arrow.width);
        assertEquals(0.85f, arrow.alphaMult);

        when(hunterMock.getContainingLocation()).thenReturn(null);
        assertTrue(intel.getArrowData(null).isEmpty());
    }

    @Test
    public void testIsHidden_HonorsDiscoveredFlag() {
        magellan_NecksnapperIntel intel = new magellan_NecksnapperIntel();

        when(memoryMock.getBoolean("$magellan_necksnapper_discovered")).thenReturn(false);
        when(memoryMock.getFloat(magellan_NecksnapperManager.KEY)).thenReturn(0f);
        when(memoryMock.contains(magellan_NecksnapperManager.COOLDOWN_KEY)).thenReturn(false);
        assertTrue(intel.isHidden());

        when(memoryMock.getBoolean("$magellan_necksnapper_discovered")).thenReturn(true);
        assertFalse(intel.isHidden());
    }

    @Test
    public void testCreateIntelInfo_WithActiveHunterInTransit() {
        CampaignFleetAPI hunterMock = mock(CampaignFleetAPI.class);
        CampaignFleetAPI playerMock = mock(CampaignFleetAPI.class);
        LocationAPI hunterLoc = mock(LocationAPI.class);
        LocationAPI playerLoc = mock(LocationAPI.class);
        TooltipMakerAPI infoMock = mock(TooltipMakerAPI.class);

        when(hunterMock.isAlive()).thenReturn(true);
        when(hunterMock.getName()).thenReturn("Magellan Strike Force");
        when(hunterMock.getContainingLocation()).thenReturn(hunterLoc);
        when(hunterLoc.getName()).thenReturn("Hyperspace");
        when(hunterMock.getLocationInHyperspace()).thenReturn(new Vector2f(0f, 0f));

        when(playerMock.getContainingLocation()).thenReturn(playerLoc);
        when(playerLoc.getName()).thenReturn("Corvus");
        when(playerMock.getLocationInHyperspace()).thenReturn(new Vector2f(10000f, 0f));

        when(sectorMock.getPlayerFleet()).thenReturn(playerMock);
        when(memoryMock.get(magellan_NecksnapperManager.HUNTER_FLEET_KEY)).thenReturn(hunterMock);
        when(memoryMock.getFloat(magellan_NecksnapperManager.KEY)).thenReturn(250f);

        routeCalcMock.when(() -> RouteLocationCalculator.getTravelDays(eq(hunterMock), eq(playerMock))).thenReturn(12f);

        magellan_NecksnapperIntel intel = new magellan_NecksnapperIntel();
        intel.createIntelInfo(infoMock, ListInfoMode.INTEL);

        verify(infoMock).addPara(contains("Pacification Fleet:"), anyFloat(), any(Color.class), any(Color.class), eq("Magellan Strike Force"), eq("Hyperspace"), eq("5.0 LY away"));
    }

    @Test
    public void testCreateIntelInfo_WithActiveHunterInSameSystem() {
        CampaignFleetAPI hunterMock = mock(CampaignFleetAPI.class);
        CampaignFleetAPI playerMock = mock(CampaignFleetAPI.class);
        LocationAPI sameLoc = mock(LocationAPI.class);
        TooltipMakerAPI infoMock = mock(TooltipMakerAPI.class);

        when(hunterMock.isAlive()).thenReturn(true);
        when(hunterMock.getName()).thenReturn("Magellan Interceptor");
        when(hunterMock.getContainingLocation()).thenReturn(sameLoc);
        when(sameLoc.getName()).thenReturn("Khamn");
        when(hunterMock.getLocationInHyperspace()).thenReturn(new Vector2f(500f, 500f));

        when(playerMock.getContainingLocation()).thenReturn(sameLoc);
        when(playerMock.getLocationInHyperspace()).thenReturn(new Vector2f(500f, 500f));

        when(sectorMock.getPlayerFleet()).thenReturn(playerMock);
        when(memoryMock.get(magellan_NecksnapperManager.HUNTER_FLEET_KEY)).thenReturn(hunterMock);
        when(memoryMock.getFloat(magellan_NecksnapperManager.KEY)).thenReturn(150f);

        routeCalcMock.when(() -> RouteLocationCalculator.getTravelDays(eq(hunterMock), eq(playerMock))).thenReturn(0.5f);

        magellan_NecksnapperIntel intel = new magellan_NecksnapperIntel();
        intel.createIntelInfo(infoMock, ListInfoMode.INTEL);

        verify(infoMock).addPara(contains("Pacification Fleet:"), anyFloat(), any(Color.class), any(Color.class), eq("Magellan Interceptor"), eq("Khamn"), eq("In System"));
    }

    @Test
    public void testAfterStageDescriptions_HunterInTransitAndNoAsciiBar() {
        CampaignFleetAPI hunterMock = mock(CampaignFleetAPI.class);
        CampaignFleetAPI playerMock = mock(CampaignFleetAPI.class);
        LocationAPI hunterLoc = mock(LocationAPI.class);
        LocationAPI playerLoc = mock(LocationAPI.class);
        TooltipMakerAPI infoMock = mock(TooltipMakerAPI.class);

        when(hunterMock.isAlive()).thenReturn(true);
        when(hunterMock.getName()).thenReturn("Magellan Armada");
        when(hunterMock.getFleetPoints()).thenReturn(350);
        when(hunterMock.getContainingLocation()).thenReturn(hunterLoc);
        when(hunterLoc.getName()).thenReturn("Hyperspace");
        when(hunterMock.getLocationInHyperspace()).thenReturn(new Vector2f(0f, 0f));

        when(playerMock.getContainingLocation()).thenReturn(playerLoc);
        when(playerLoc.getName()).thenReturn("Askonia");
        when(playerMock.getLocationInHyperspace()).thenReturn(new Vector2f(8000f, 0f));

        when(sectorMock.getPlayerFleet()).thenReturn(playerMock);
        when(memoryMock.get(magellan_NecksnapperManager.HUNTER_FLEET_KEY)).thenReturn(hunterMock);
        when(memoryMock.getFloat(magellan_NecksnapperManager.KEY)).thenReturn(320f);

        routeCalcMock.when(() -> RouteLocationCalculator.getTravelDays(eq(hunterMock), eq(playerMock))).thenReturn(8.5f);

        magellan_NecksnapperIntel intel = new magellan_NecksnapperIntel();
        intel.afterStageDescriptions(infoMock);

        verify(infoMock).addPara(contains("Contact State: %s"), anyFloat(), any(Color.class), any(Color.class), eq("IN TRANSIT"), anyString(), anyString());
        verify(infoMock, atLeastOnce()).addSectionHeading(contains("Escalation Tier Directory"), any(), anyFloat());
        verify(infoMock, never()).addPara(contains("[ |"), anyFloat(), any(), any(), any(String[].class));
    }

    @Test
    public void testAfterStageDescriptions_HunterInSystemEngaging() {
        CampaignFleetAPI hunterMock = mock(CampaignFleetAPI.class);
        CampaignFleetAPI playerMock = mock(CampaignFleetAPI.class);
        LocationAPI sameLoc = mock(LocationAPI.class);
        TooltipMakerAPI infoMock = mock(TooltipMakerAPI.class);

        when(hunterMock.isAlive()).thenReturn(true);
        when(hunterMock.getName()).thenReturn("Magellan Interceptor Wing");
        when(hunterMock.getFleetPoints()).thenReturn(150);
        when(hunterMock.getContainingLocation()).thenReturn(sameLoc);
        when(sameLoc.getName()).thenReturn("Khamn");
        when(hunterMock.getLocation()).thenReturn(new Vector2f(100f, 100f));
        when(hunterMock.getLocationInHyperspace()).thenReturn(new Vector2f(0f, 0f));

        when(playerMock.getContainingLocation()).thenReturn(sameLoc);
        when(playerMock.getLocation()).thenReturn(new Vector2f(200f, 200f));
        when(playerMock.getLocationInHyperspace()).thenReturn(new Vector2f(0f, 0f));

        when(sectorMock.getPlayerFleet()).thenReturn(playerMock);
        when(memoryMock.get(magellan_NecksnapperManager.HUNTER_FLEET_KEY)).thenReturn(hunterMock);
        when(memoryMock.getFloat(magellan_NecksnapperManager.KEY)).thenReturn(120f);

        routeCalcMock.when(() -> RouteLocationCalculator.getTravelDays(eq(hunterMock), eq(playerMock))).thenReturn(0.1f);

        magellan_NecksnapperIntel intel = new magellan_NecksnapperIntel();
        intel.afterStageDescriptions(infoMock);

        verify(infoMock).addPara(contains("Contact State: %s"), anyFloat(), any(Color.class), any(Color.class), eq("ENGAGING"), anyString(), anyString());

        // Stage descriptions only render for the active stage (WARNING for threat=120)
        TooltipMakerAPI inactiveMock = mock(TooltipMakerAPI.class);
        intel.addStageDescriptionText(inactiveMock, 600f, Stage.CLIMAX);
        verifyNoInteractions(inactiveMock);

        TooltipMakerAPI activeMock = mock(TooltipMakerAPI.class);
        intel.addStageDescriptionText(activeMock, 600f, Stage.WARNING);
        verify(activeMock, atLeastOnce()).addPara(contains("Current Posture:"), anyFloat(), any(), any(), any(String[].class));

        // Bar and stage tooltips render cleanly
        TooltipCreator barTip = intel.getBarTooltip();
        assertNotNull(barTip);
        TooltipMakerAPI tipMock = mock(TooltipMakerAPI.class);
        barTip.createTooltip(tipMock, false, null);
        verify(tipMock, atLeastOnce()).addPara(contains("Escalation threat:"), anyFloat(), any(Color.class), any(String[].class));

        for (Stage s : Stage.values()) {
            TooltipCreator stageTip = intel.getStageTooltipImpl(s);
            assertNotNull(stageTip);
            TooltipMakerAPI stageTipMock = mock(TooltipMakerAPI.class);
            stageTip.createTooltip(stageTipMock, false, null);
            verify(stageTipMock, atLeastOnce()).addTitle(anyString(), any());
        }
    }
}
