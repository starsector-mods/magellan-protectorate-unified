package data.campaign.procgen.themes;

import com.fs.starfarer.api.EveryFrameScript;
import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.FleetAssignment;
import com.fs.starfarer.api.campaign.SectorEntityToken;
import com.fs.starfarer.api.campaign.StarSystemAPI;
import com.fs.starfarer.api.util.Misc;
import java.util.Random;
import org.lwjgl.util.vector.Vector2f;

public class magellan_WreckageAssignmentAI implements EveryFrameScript {
    protected StarSystemAPI homeSystem;
    protected CampaignFleetAPI fleet;
    protected SectorEntityToken source;
    protected final Random random;

    public magellan_WreckageAssignmentAI(CampaignFleetAPI fleet, StarSystemAPI homeSystem, SectorEntityToken source) {
        this.fleet = fleet;
        this.homeSystem = homeSystem;
        this.source = source;
        this.random = Misc.random != null ? Misc.random : new Random();
        this.giveInitialAssignments();
    }

    protected void giveInitialAssignments() {
        if (this.fleet == null) return;
        boolean playerInSameLocation = Global.getSector() != null
                && this.fleet.getContainingLocation() == Global.getSector().getCurrentLocation();
        if ((playerInSameLocation || this.random.nextFloat() < 0.1f) && this.source != null) {
            this.fleet.setLocation(this.source.getLocation().x, this.source.getLocation().y);
            this.fleet.addAssignment(FleetAssignment.ORBIT_AGGRESSIVE, this.source, 3.0f + this.random.nextFloat() * 2.0f);
        } else {
            SectorEntityToken target = magellan_WreckageSeededFleetManager.pickEntityToGuard(this.random, this.homeSystem, this.fleet);
            if (target != null) {
                Vector2f loc = Misc.getPointAtRadius(target.getLocation(), target.getRadius() + 100.0f);
                this.fleet.setLocation(loc.x, loc.y);
            } else {
                Vector2f loc = Misc.getPointAtRadius(new Vector2f(), 5000.0f);
                this.fleet.setLocation(loc.x, loc.y);
            }
            this.pickNext();
        }
    }

    protected void pickNext() {
        if (this.fleet == null) return;
        boolean standDown = this.source != null && this.random.nextFloat() < 0.2f;
        if (!standDown) {
            SectorEntityToken target = magellan_WreckageSeededFleetManager.pickEntityToGuard(this.random, this.homeSystem, this.fleet);
            if (target != null) {
                float speed = Misc.getSpeedForBurnLevel(8.0f);
                float dist = Misc.getDistance(this.fleet.getLocation(), target.getLocation());
                float seconds = speed > 0f ? dist / speed : 0f;
                float secPerDay = (Global.getSector() != null && Global.getSector().getClock() != null)
                        ? Global.getSector().getClock().getSecondsPerDay() : 0f;
                float days = secPerDay > 0f ? seconds / secPerDay : 0f;
                days += 5.0f + 5.0f * this.random.nextFloat();
                this.fleet.addAssignment(FleetAssignment.PATROL_SYSTEM, target, days, "patrolling");
                return;
            }
            float days2 = 5.0f + 5.0f * this.random.nextFloat();
            this.fleet.addAssignment(FleetAssignment.PATROL_SYSTEM, null, days2, "patrolling");
            return;
        }
        if (this.source != null) {
            float dist2 = Misc.getDistance(this.fleet.getLocation(), this.source.getLocation());
            if (dist2 > 1000.0f) {
                this.fleet.addAssignment(FleetAssignment.GO_TO_LOCATION, this.source, 10.0f, "returning from patrol");
            }
            this.fleet.addAssignment(FleetAssignment.ORBIT_PASSIVE, this.source, 3.0f + this.random.nextFloat() * 2.0f, "standing down");
            this.fleet.addAssignment(FleetAssignment.GO_TO_LOCATION_AND_DESPAWN, this.source, 5.0f);
        }
    }

    @Override
    public void advance(float amount) {
        if (this.fleet == null) return;
        if (this.fleet.getCurrentAssignment() == null) {
            this.pickNext();
        }
    }

    @Override
    public boolean isDone() {
        return this.fleet == null || !this.fleet.isAlive() || this.fleet.isDespawning();
    }

    @Override
    public boolean runWhilePaused() {
        return false;
    }
}
