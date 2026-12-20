package data.campaign.fleets;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.BattleAPI;
import com.fs.starfarer.api.campaign.CampaignClockAPI;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.CargoAPI;
import com.fs.starfarer.api.campaign.FactionAPI;
import com.fs.starfarer.api.campaign.FleetDataAPI;
import com.fs.starfarer.api.campaign.SectorAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.util.Misc;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

public class magellan_NecksnapperManagerTest {

    private MockedStatic<Global> globalMock;
    private SectorAPI sectorMock;
    private MemoryAPI memoryMock;

    @BeforeEach
    public void setUp() {
        globalMock = mockStatic(Global.class);
        sectorMock = mock(SectorAPI.class);
        memoryMock = mock(MemoryAPI.class);

        globalMock.when(Global::getSector).thenReturn(sectorMock);
        when(sectorMock.getMemoryWithoutUpdate()).thenReturn(memoryMock);
    }

    @AfterEach
    public void tearDown() {
        if (globalMock != null) {
            globalMock.close();
        }
    }

    @Test
    public void testGrantEscalationRewards_Stage3() {
        CampaignFleetAPI playerFleet = mock(CampaignFleetAPI.class);
        CargoAPI cargo = mock(CargoAPI.class);
        com.fs.starfarer.api.util.MutableValue creditsVal = mock(com.fs.starfarer.api.util.MutableValue.class);

        when(playerFleet.getCargo()).thenReturn(cargo);
        when(cargo.getCredits()).thenReturn(creditsVal);

        magellan_NecksnapperManager.grantEscalationRewards(playerFleet, 3);

        verify(creditsVal).add(200000f);
        verify(cargo).addWeapons(eq("magellan_electrolance_med"), eq(2));
        verify(cargo).addWeapons(eq("magellan_solenoidbattery"), eq(1));
        verify(cargo).addFighters(eq("magellan_mech_wing"), eq(1));
        verify(cargo).addFighters(eq("magellan_mech_breacher_wing"), eq(1));
    }

    @Test
    public void testGrantEscalationRewards_Stage2() {
        CampaignFleetAPI playerFleet = mock(CampaignFleetAPI.class);
        CargoAPI cargo = mock(CargoAPI.class);
        com.fs.starfarer.api.util.MutableValue creditsVal = mock(com.fs.starfarer.api.util.MutableValue.class);

        when(playerFleet.getCargo()).thenReturn(cargo);
        when(cargo.getCredits()).thenReturn(creditsVal);

        magellan_NecksnapperManager.grantEscalationRewards(playerFleet, 2);

        verify(creditsVal).add(100000f);
        verify(cargo).addWeapons(eq("magellan_quenchgun"), eq(2));
        verify(cargo).addWeapons(eq("magellan_bonecracker"), eq(1));
        verify(cargo).addFighters(eq("magellan_corvette_blackcollar_wing"), eq(1));
    }

    @Test
    public void testGrantEscalationRewards_Stage1() {
        CampaignFleetAPI playerFleet = mock(CampaignFleetAPI.class);
        CargoAPI cargo = mock(CargoAPI.class);
        com.fs.starfarer.api.util.MutableValue creditsVal = mock(com.fs.starfarer.api.util.MutableValue.class);

        when(playerFleet.getCargo()).thenReturn(cargo);
        when(cargo.getCredits()).thenReturn(creditsVal);

        magellan_NecksnapperManager.grantEscalationRewards(playerFleet, 1);

        verify(creditsVal).add(50000f);
        verify(cargo).addWeapons(eq("magellan_medgatling"), eq(2));
        verify(cargo).addFighters(eq("magellan_corvette_startiger_wing"), eq(1));
    }

    @Test
    public void testThreatGettersAndSetters() {
        when(memoryMock.getFloat(magellan_NecksnapperManager.KEY)).thenReturn(120f);
        assertEquals(120f, magellan_NecksnapperManager.getThreat(), 0.001f);

        magellan_NecksnapperManager.setThreat(250f);
        verify(memoryMock).set(eq(magellan_NecksnapperManager.KEY), eq(250f));
        verify(memoryMock).set(eq("$magellan_necksnapper_discovered"), eq(true));

        when(memoryMock.contains(magellan_NecksnapperManager.COOLDOWN_KEY)).thenReturn(true);
        assertTrue(magellan_NecksnapperManager.isUnderCooldown());
    }

    @Test
    public void testReportBattleFinished_UsesDestroyedFPAndSubfactions() {
        magellan_NecksnapperManager manager = new magellan_NecksnapperManager();

        CampaignFleetAPI playerFleet = mock(CampaignFleetAPI.class);
        CampaignFleetAPI enemyFleet = mock(CampaignFleetAPI.class);
        FactionAPI blackcollarFaction = mock(FactionAPI.class);
        FleetDataAPI enemyData = mock(FleetDataAPI.class);
        FleetMemberAPI lostCruiser = mock(FleetMemberAPI.class);
        FleetMemberAPI survivingFrigate = mock(FleetMemberAPI.class);
        BattleAPI battle = mock(BattleAPI.class);

        when(sectorMock.getPlayerFleet()).thenReturn(playerFleet);
        when(battle.isPlayerInvolved()).thenReturn(true);
        when(battle.getPlayerInvolvementFraction()).thenReturn(1.0f);
        when(battle.getNonPlayerSideSnapshot()).thenReturn(Collections.singletonList(enemyFleet));

        when(enemyFleet.getFaction()).thenReturn(blackcollarFaction);
        when(blackcollarFaction.getId()).thenReturn("magellan_blackcollar");
        when(enemyFleet.getFleetData()).thenReturn(enemyData);
        when(enemyFleet.getFleetPoints()).thenReturn(999); // Surviving FP must NOT be used
        when(lostCruiser.getFleetPointCost()).thenReturn(20);
        when(survivingFrigate.getFleetPointCost()).thenReturn(5);
        when(enemyData.getSnapshot()).thenReturn(new ArrayList<>(Arrays.asList(lostCruiser, survivingFrigate)));
        when(enemyData.getMembersListCopy()).thenReturn(Collections.singletonList(survivingFrigate));

        when(memoryMock.getFloat(magellan_NecksnapperManager.KEY)).thenReturn(0f);
        when(memoryMock.contains(magellan_NecksnapperManager.COOLDOWN_KEY)).thenReturn(false);

        manager.reportBattleFinished(playerFleet, battle);

        // 20 destroyed FP * 1.0 involvement * 0.5 = 10f threat
        verify(memoryMock).set(eq(magellan_NecksnapperManager.KEY), eq(10f));
        verify(memoryMock).set(eq("$magellan_necksnapper_discovered"), eq(true));
    }

    @Test
    public void testReportBattleFinished_IgnoresNonPlayerBattleAndCooldown() {
        magellan_NecksnapperManager manager = new magellan_NecksnapperManager();

        CampaignFleetAPI winner = mock(CampaignFleetAPI.class);
        BattleAPI nonPlayerBattle = mock(BattleAPI.class);
        when(nonPlayerBattle.isPlayerInvolved()).thenReturn(false);

        clearInvocations(memoryMock);
        manager.reportBattleFinished(winner, nonPlayerBattle);
        verify(memoryMock, never()).set(eq(magellan_NecksnapperManager.KEY), anyFloat());

        // During ceasefire cooldown, threat accrual is ignored
        BattleAPI playerBattle = mock(BattleAPI.class);
        CampaignFleetAPI enemyFleet = mock(CampaignFleetAPI.class);
        FactionAPI startigersFaction = mock(FactionAPI.class);
        FleetDataAPI enemyData = mock(FleetDataAPI.class);
        FleetMemberAPI lostShip = mock(FleetMemberAPI.class);

        when(playerBattle.isPlayerInvolved()).thenReturn(true);
        when(playerBattle.getPlayerInvolvementFraction()).thenReturn(1.0f);
        when(playerBattle.getNonPlayerSideSnapshot()).thenReturn(Collections.singletonList(enemyFleet));
        when(enemyFleet.getFaction()).thenReturn(startigersFaction);
        when(startigersFaction.getId()).thenReturn("magellan_startigers");
        when(enemyFleet.getFleetData()).thenReturn(enemyData);
        when(lostShip.getFleetPointCost()).thenReturn(40);
        when(enemyData.getSnapshot()).thenReturn(new ArrayList<>(Collections.singletonList(lostShip)));
        when(enemyData.getMembersListCopy()).thenReturn(Collections.emptyList());
        when(memoryMock.contains(magellan_NecksnapperManager.COOLDOWN_KEY)).thenReturn(true);

        manager.reportBattleFinished(winner, playerBattle);
        verify(memoryMock, never()).set(eq(magellan_NecksnapperManager.KEY), anyFloat());
    }

    @Test
    public void testReadResolve_DoesNotCallSectorAndCooldownExpiryDoesNotWipeThreat() {
        magellan_NecksnapperManager manager = new magellan_NecksnapperManager();
        clearInvocations(sectorMock, memoryMock);

        assertSame(manager, manager.readResolve());
        verifyNoInteractions(sectorMock);

        CampaignClockAPI clockMock = mock(CampaignClockAPI.class);
        when(sectorMock.getClock()).thenReturn(clockMock);
        when(sectorMock.isPaused()).thenReturn(false);
        when(clockMock.convertToDays(anyFloat())).thenReturn(2f);
        when(memoryMock.get(magellan_NecksnapperManager.MANAGER_KEY)).thenReturn(manager);
        when(memoryMock.getFloat(magellan_NecksnapperManager.COOLDOWN_KEY)).thenReturn(1f);
        when(memoryMock.contains(magellan_NecksnapperManager.COOLDOWN_KEY)).thenReturn(true);

        manager.advance(2f);
        verify(memoryMock).unset(magellan_NecksnapperManager.COOLDOWN_KEY);
        verify(memoryMock, never()).set(eq(magellan_NecksnapperManager.KEY), eq(0f));
    }

    @Test
    public void testReportBattleFinished_HunterRetreatWithStragglersCountsAsDefeated() {
        magellan_NecksnapperManager manager = new magellan_NecksnapperManager();

        CampaignFleetAPI playerFleet = mock(CampaignFleetAPI.class);
        CargoAPI playerCargo = mock(CargoAPI.class);
        com.fs.starfarer.api.util.MutableValue creditsVal = mock(com.fs.starfarer.api.util.MutableValue.class);
        when(playerFleet.getCargo()).thenReturn(playerCargo);
        when(playerCargo.getCredits()).thenReturn(creditsVal);

        CampaignFleetAPI hunterFleet = mock(CampaignFleetAPI.class);
        MemoryAPI hunterMem = mock(MemoryAPI.class);
        FleetDataAPI hunterData = mock(FleetDataAPI.class);
        FleetMemberAPI lostFlagship = mock(FleetMemberAPI.class);
        FleetMemberAPI survivingFrigate = mock(FleetMemberAPI.class);
        BattleAPI battle = mock(BattleAPI.class);

        when(sectorMock.getPlayerFleet()).thenReturn(playerFleet);
        when(battle.isPlayerInvolved()).thenReturn(true);
        when(battle.getPlayerInvolvementFraction()).thenReturn(1.0f);
        when(battle.getNonPlayerSideSnapshot()).thenReturn(Collections.singletonList(hunterFleet));

        when(hunterFleet.isAlive()).thenReturn(true);
        when(hunterFleet.isEmpty()).thenReturn(false);
        when(hunterFleet.isDespawning()).thenReturn(false);
        when(hunterFleet.getMemoryWithoutUpdate()).thenReturn(hunterMem);
        when(hunterMem.is("$magellan_necksnapper_fleet", true)).thenReturn(true);
        when(hunterMem.getInt("$magellan_necksnapper_stage")).thenReturn(1);
        when(hunterFleet.getFleetData()).thenReturn(hunterData);
        when(lostFlagship.getFleetPointCost()).thenReturn(30);
        when(lostFlagship.isFlagship()).thenReturn(true);
        when(survivingFrigate.getFleetPointCost()).thenReturn(5);
        when(hunterData.getSnapshot()).thenReturn(new ArrayList<>(Arrays.asList(lostFlagship, survivingFrigate)));
        when(hunterData.getMembersListCopy()).thenReturn(Collections.singletonList(survivingFrigate));

        when(memoryMock.getFloat(magellan_NecksnapperManager.KEY)).thenReturn(120f);
        when(memoryMock.contains(magellan_NecksnapperManager.COOLDOWN_KEY)).thenReturn(false);

        manager.reportBattleFinished(playerFleet, battle);

        verify(creditsVal).add(50000f);
        verify(memoryMock).unset(magellan_NecksnapperManager.HUNTER_FLEET_KEY);
        verify(hunterMem).unset("$magellan_necksnapper_fleet");
        verify(hunterFleet).clearAssignments();
        verify(memoryMock).set(eq(magellan_NecksnapperManager.KEY), eq(220f));
    }

    @Test
    public void testReportBattleFinished_Stage2HunterAtHighThreatDoesNotTriggerClimaxTruce() {
        magellan_NecksnapperManager manager = new magellan_NecksnapperManager();

        CampaignFleetAPI playerFleet = mock(CampaignFleetAPI.class);
        CargoAPI playerCargo = mock(CargoAPI.class);
        com.fs.starfarer.api.util.MutableValue creditsVal = mock(com.fs.starfarer.api.util.MutableValue.class);
        when(playerFleet.getCargo()).thenReturn(playerCargo);
        when(playerCargo.getCredits()).thenReturn(creditsVal);

        CampaignFleetAPI hunterFleet = mock(CampaignFleetAPI.class);
        MemoryAPI hunterMem = mock(MemoryAPI.class);
        BattleAPI battle = mock(BattleAPI.class);

        when(sectorMock.getPlayerFleet()).thenReturn(playerFleet);
        when(battle.isPlayerInvolved()).thenReturn(true);
        when(battle.getPlayerInvolvementFraction()).thenReturn(1.0f);
        when(battle.getNonPlayerSideSnapshot()).thenReturn(Collections.singletonList(hunterFleet));

        when(hunterFleet.isAlive()).thenReturn(false);
        when(hunterFleet.getMemoryWithoutUpdate()).thenReturn(hunterMem);
        when(hunterMem.is("$magellan_necksnapper_fleet", true)).thenReturn(true);
        when(hunterMem.getInt(magellan_NecksnapperManager.HUNTER_FLEET_STAGE_KEY)).thenReturn(2);

        // Even though threat already exceeded 300 while Stage 2 hunter was en route,
        // defeating a Stage 2 hunter must NOT trigger the 180-day post-Climax truce!
        when(memoryMock.getFloat(magellan_NecksnapperManager.KEY)).thenReturn(320f);
        when(memoryMock.contains(magellan_NecksnapperManager.COOLDOWN_KEY)).thenReturn(false);

        manager.reportBattleFinished(playerFleet, battle);

        verify(creditsVal).add(100000f);
        verify(memoryMock, never()).set(eq(magellan_NecksnapperManager.COOLDOWN_KEY), anyFloat());
        verify(memoryMock).set(eq(magellan_NecksnapperManager.KEY), eq(420f));
    }

    @Test
    public void testReportBattleFinished_Stage3HunterTriggers180DayClimaxTruce() {
        magellan_NecksnapperManager manager = new magellan_NecksnapperManager();

        CampaignFleetAPI playerFleet = mock(CampaignFleetAPI.class);
        CargoAPI playerCargo = mock(CargoAPI.class);
        com.fs.starfarer.api.util.MutableValue creditsVal = mock(com.fs.starfarer.api.util.MutableValue.class);
        when(playerFleet.getCargo()).thenReturn(playerCargo);
        when(playerCargo.getCredits()).thenReturn(creditsVal);

        CampaignFleetAPI hunterFleet = mock(CampaignFleetAPI.class);
        MemoryAPI hunterMem = mock(MemoryAPI.class);
        BattleAPI battle = mock(BattleAPI.class);

        when(sectorMock.getPlayerFleet()).thenReturn(playerFleet);
        when(battle.isPlayerInvolved()).thenReturn(true);
        when(battle.getPlayerInvolvementFraction()).thenReturn(1.0f);
        when(battle.getNonPlayerSideSnapshot()).thenReturn(Collections.singletonList(hunterFleet));

        when(hunterFleet.isAlive()).thenReturn(false);
        when(hunterFleet.getMemoryWithoutUpdate()).thenReturn(hunterMem);
        when(hunterMem.is("$magellan_necksnapper_fleet", true)).thenReturn(true);
        when(hunterMem.getInt(magellan_NecksnapperManager.HUNTER_FLEET_STAGE_KEY)).thenReturn(3);

        // Defeating the Stage 3 Grand Armada triggers 180-day truce and resets threat to 0
        when(memoryMock.getFloat(magellan_NecksnapperManager.KEY)).thenReturn(290f);
        when(memoryMock.contains(magellan_NecksnapperManager.COOLDOWN_KEY)).thenReturn(false);

        manager.reportBattleFinished(playerFleet, battle);

        verify(creditsVal).add(200000f);
        verify(memoryMock).set(eq(magellan_NecksnapperManager.COOLDOWN_KEY), eq(180f));
        verify(memoryMock).set(eq(magellan_NecksnapperManager.KEY), eq(0f));
    }

    @Test
    public void testReportBattleFinished_LegacyHunterWithoutStageFlagFallsBackToThreat() {
        magellan_NecksnapperManager manager = new magellan_NecksnapperManager();

        CampaignFleetAPI playerFleet = mock(CampaignFleetAPI.class);
        CargoAPI playerCargo = mock(CargoAPI.class);
        com.fs.starfarer.api.util.MutableValue creditsVal = mock(com.fs.starfarer.api.util.MutableValue.class);
        when(playerFleet.getCargo()).thenReturn(playerCargo);
        when(playerCargo.getCredits()).thenReturn(creditsVal);

        CampaignFleetAPI hunterFleet = mock(CampaignFleetAPI.class);
        MemoryAPI hunterMem = mock(MemoryAPI.class);
        BattleAPI battle = mock(BattleAPI.class);

        when(sectorMock.getPlayerFleet()).thenReturn(playerFleet);
        when(battle.isPlayerInvolved()).thenReturn(true);
        when(battle.getPlayerInvolvementFraction()).thenReturn(1.0f);
        when(battle.getNonPlayerSideSnapshot()).thenReturn(Collections.singletonList(hunterFleet));

        when(hunterFleet.isAlive()).thenReturn(false);
        when(hunterFleet.getMemoryWithoutUpdate()).thenReturn(hunterMem);
        when(hunterMem.is("$magellan_necksnapper_fleet", true)).thenReturn(true);
        when(hunterMem.getInt(magellan_NecksnapperManager.HUNTER_FLEET_STAGE_KEY)).thenReturn(0);
        when(hunterMem.getInt("$magellan_necksnapper_stage")).thenReturn(0);

        when(memoryMock.getFloat(magellan_NecksnapperManager.KEY)).thenReturn(310f);
        when(memoryMock.contains(magellan_NecksnapperManager.COOLDOWN_KEY)).thenReturn(false);

        manager.reportBattleFinished(playerFleet, battle);

        verify(creditsVal).add(200000f);
        verify(memoryMock).set(eq(magellan_NecksnapperManager.COOLDOWN_KEY), eq(180f));
        verify(memoryMock).set(eq(magellan_NecksnapperManager.KEY), eq(0f));
    }
}
