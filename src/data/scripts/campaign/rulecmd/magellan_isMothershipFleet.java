package data.scripts.campaign.rulecmd;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.InteractionDialogAPI;
import com.fs.starfarer.api.campaign.SectorEntityToken;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.impl.campaign.rulecmd.BaseCommandPlugin;
import com.fs.starfarer.api.util.Misc;

import java.util.List;
import java.util.Map;

/**
 * Rule condition returning true only when the encountered fleet contains a Magellan Exile Mothership hull.
 * Prevents MothershipFleetOpenDefault from firing on non-mothership derelict stations (e.g. supply barges or colony ships).
 */
public class magellan_isMothershipFleet extends BaseCommandPlugin {

    public static final String MOTHERSHIP_HULL_ID = "magellan_mothership_base";

    @Override
    public boolean execute(String ruleId, InteractionDialogAPI dialog, List<Misc.Token> params, Map<String, MemoryAPI> memoryMap) {
        if (dialog == null) {
            return false;
        }
        SectorEntityToken target = dialog.getInteractionTarget();
        if (!(target instanceof CampaignFleetAPI)) {
            return false;
        }
        return isMothershipFleet((CampaignFleetAPI) target);
    }

    public static boolean isMothershipFleet(CampaignFleetAPI fleet) {
        if (fleet == null || fleet.getFleetData() == null) {
            return false;
        }
        List<FleetMemberAPI> members = fleet.getFleetData().getMembersListCopy();
        if (members == null || members.isEmpty()) {
            return false;
        }
        for (FleetMemberAPI member : members) {
            if (member == null || member.getHullSpec() == null) {
                continue;
            }
            String hullId = member.getHullSpec().getHullId();
            String baseHullId = member.getHullSpec().getBaseHullId();
            if (MOTHERSHIP_HULL_ID.equals(hullId) || MOTHERSHIP_HULL_ID.equals(baseHullId)) {
                return true;
            }
        }
        return false;
    }
}
