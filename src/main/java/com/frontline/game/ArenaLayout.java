package com.frontline.game;

import com.frontline.map.MapDefinition;
import com.frontline.map.ObjectiveDef;
import com.frontline.team.Team;

import java.util.List;

/**
 * Absolute geometry of the arena for one match (map coordinates + origin). Pure numbers, unit tested.
 * Attackers spawn at HQ, then forward behind the last cleared sector. Defenders spawn behind the sector
 * under attack, so both sides always fight close together (and inside the server's entity-ticking range).
 */
public record ArenaLayout(MapDefinition map, int x0, int standY, int z0) {
    private static final double ATTACKER_FORWARD_OFFSET = 12.0;
    private static final double DEFENDER_BACK_OFFSET = 28.0;

    public int floorY() {
        return standY - 1;
    }

    public double centerZ() {
        return z0 + 0.5;
    }

    public double objectiveX(ObjectiveDef o) {
        return x0 + o.x() + 0.5;
    }

    public double objectiveZ(ObjectiveDef o) {
        return z0 + o.z() + 0.5;
    }

    public double sectorCenterX(int sector) {
        List<ObjectiveDef> list = map.objectivesIn(Math.max(0, Math.min(sector, map.sectorCount() - 1)));
        double sum = 0;
        for (ObjectiveDef o : list) {
            sum += o.x();
        }
        return x0 + sum / list.size() + 0.5;
    }

    public double attackerSpawnX(int clearedSectors) {
        if (clearedSectors <= 0) {
            return x0 + map.attackerSpawnX() + 0.5;
        }
        return sectorCenterX(clearedSectors - 1) - ATTACKER_FORWARD_OFFSET;
    }

    public double defenderSpawnX(int activeSector) {
        double x = sectorCenterX(activeSector) + DEFENDER_BACK_OFFSET;
        return Math.min(x, x0 + map.maxX() - 6.0);
    }

    public double spawnX(Team team, int activeSector) {
        return team == Team.ATTACKERS ? attackerSpawnX(activeSector) : defenderSpawnX(activeSector);
    }

    public float spawnYaw(Team team) {
        // Minecraft yaw: -90 faces +X, 90 faces -X
        return team == Team.ATTACKERS ? -90.0F : 90.0F;
    }
}
