package data.scripts.bounty;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.impl.campaign.intel.bar.events.BaseBarEventCreator;
import com.fs.starfarer.api.impl.campaign.intel.bar.PortsideBarEvent;

public class magellan_MarauderBarEventCreator extends BaseBarEventCreator {
    @Override
    public PortsideBarEvent createBarEvent() {
        boolean m1Done = magellan_BountyUtils.isAnyMemoryFlagTrue(
                "magellan_marauder1_done", "$magellan_marauder1_done", "$marauder_1_succeeded");
        boolean m2Done = magellan_BountyUtils.isAnyMemoryFlagTrue(
                "magellan_marauder2_done", "$magellan_marauder2_done", "$marauder_2_succeeded");
        if (!m1Done) {
            return new magellan_Marauder1Bounty();
        } else if (!m2Done) {
            return new magellan_Marauder2Bounty();
        } else {
            return new magellan_Marauder3Bounty();
        }
    }
}
