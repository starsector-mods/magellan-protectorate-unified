package data.scripts.campaign.rulecmd;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.CustomCampaignEntityAPI;
import com.fs.starfarer.api.campaign.FleetDataAPI;
import com.fs.starfarer.api.campaign.InteractionDialogAPI;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

public class magellan_isMothershipFleetTest {

    @Test
    public void testReturnsTrueForMothershipHullOrBaseHull() {
        magellan_isMothershipFleet cmd = new magellan_isMothershipFleet();

        InteractionDialogAPI dialog = mock(InteractionDialogAPI.class);
        CampaignFleetAPI fleet = mock(CampaignFleetAPI.class);
        FleetDataAPI fleetData = mock(FleetDataAPI.class);
        FleetMemberAPI drone = mock(FleetMemberAPI.class);
        ShipHullSpecAPI droneSpec = mock(ShipHullSpecAPI.class);
        FleetMemberAPI mothership = mock(FleetMemberAPI.class);
        ShipHullSpecAPI mothershipSpec = mock(ShipHullSpecAPI.class);

        when(dialog.getInteractionTarget()).thenReturn(fleet);
        when(fleet.getFleetData()).thenReturn(fleetData);
        when(drone.getHullSpec()).thenReturn(droneSpec);
        when(droneSpec.getHullId()).thenReturn("magellan_droneship");
        when(droneSpec.getBaseHullId()).thenReturn("magellan_droneship");
        when(mothership.getHullSpec()).thenReturn(mothershipSpec);
        when(mothershipSpec.getHullId()).thenReturn("magellan_mothership_base");
        when(mothershipSpec.getBaseHullId()).thenReturn("magellan_mothership_base");
        when(fleetData.getMembersListCopy()).thenReturn(Arrays.asList(drone, mothership));

        assertTrue(cmd.execute("MothershipFleetOpenDefault", dialog, Collections.emptyList(), Collections.emptyMap()));

        // Skin variant with baseHullId = magellan_mothership_base also matches
        when(mothershipSpec.getHullId()).thenReturn("magellan_mothership_base_custom");
        when(mothershipSpec.getBaseHullId()).thenReturn("magellan_mothership_base");
        assertTrue(cmd.execute("MothershipFleetOpenDefault", dialog, Collections.emptyList(), Collections.emptyMap()));
    }

    @Test
    public void testReturnsFalseForNonMothershipFleetOrNonFleetTarget() {
        magellan_isMothershipFleet cmd = new magellan_isMothershipFleet();

        assertFalse(cmd.execute("MothershipFleetOpenDefault", null, Collections.emptyList(), Collections.emptyMap()));

        InteractionDialogAPI dialog = mock(InteractionDialogAPI.class);
        CustomCampaignEntityAPI wreck = mock(CustomCampaignEntityAPI.class);
        when(dialog.getInteractionTarget()).thenReturn(wreck);
        assertFalse(cmd.execute("MothershipFleetOpenDefault", dialog, Collections.emptyList(), Collections.emptyMap()));

        CampaignFleetAPI nonMothershipFleet = mock(CampaignFleetAPI.class);
        FleetDataAPI fleetData = mock(FleetDataAPI.class);
        FleetMemberAPI turret = mock(FleetMemberAPI.class);
        ShipHullSpecAPI turretSpec = mock(ShipHullSpecAPI.class);

        when(dialog.getInteractionTarget()).thenReturn(nonMothershipFleet);
        when(nonMothershipFleet.getFleetData()).thenReturn(fleetData);
        when(turret.getHullSpec()).thenReturn(turretSpec);
        when(turretSpec.getHullId()).thenReturn("magellan_droneturret");
        when(turretSpec.getBaseHullId()).thenReturn("magellan_droneturret");
        when(fleetData.getMembersListCopy()).thenReturn(Collections.singletonList(turret));

        assertFalse(cmd.execute("MothershipFleetOpenDefault", dialog, Collections.emptyList(), Collections.emptyMap()));
    }
}
