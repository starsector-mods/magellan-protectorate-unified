package data.scripts;

import com.fs.starfarer.api.combat.ShipAPI;

public class shenUtils {
    public static float lerp(float x, float y, float alpha) {
        return (1f - alpha) * x + alpha * y;
    }

    public static int clamp255(int x) {
        return Math.max(0, Math.min(255, x));
    }

    public static float effectiveRadius(ShipAPI ship) {
        if (ship == null) {
            return 0f;
        }
        if (ship.getSpriteAPI() == null || ship.isPiece()) {
            return ship.getCollisionRadius();
        } else {
            float fudgeFactor = 1.5f;
            return ((ship.getSpriteAPI().getWidth() / 2f) + (ship.getSpriteAPI().getHeight() / 2f)) * 0.5f * fudgeFactor;
        }
    }
}
