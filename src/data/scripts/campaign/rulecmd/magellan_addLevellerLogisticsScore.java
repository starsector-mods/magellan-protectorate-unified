package data.scripts.campaign.rulecmd;

import com.fs.starfarer.api.campaign.InteractionDialogAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.impl.campaign.rulecmd.BaseCommandPlugin;
import com.fs.starfarer.api.util.Misc;
import data.scripts.campaign.intel.magellan_LevellerInsurgencyIntel;

import java.util.List;
import java.util.Map;

/**
 * Adds a delta to the Leveller Insurgency logistics score, clamping the result to [0, MAX_LOGISTICS].
 * Usage in rules.csv: magellan_addLevellerLogisticsScore 25
 */
public class magellan_addLevellerLogisticsScore extends BaseCommandPlugin {

    @Override
    public boolean execute(String ruleId, InteractionDialogAPI dialog, List<Misc.Token> params, Map<String, MemoryAPI> memoryMap) {
        if (params == null || params.isEmpty()) {
            return false;
        }
        int delta;
        try {
            delta = Math.round(params.get(0).getFloat(memoryMap));
        } catch (Exception e) {
            try {
                delta = Integer.parseInt(params.get(0).string);
            } catch (NumberFormatException ignored) {
                return false;
            }
        }
        magellan_LevellerInsurgencyIntel.addLogisticsScore(delta);
        return true;
    }
}
