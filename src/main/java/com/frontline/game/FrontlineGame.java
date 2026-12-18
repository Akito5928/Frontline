package com.frontline.game;

import com.frontline.entity.FLBotEntity;
import com.frontline.faction.Faction;
import com.frontline.faction.FactionPicker;
import com.frontline.faction.FactionRegistry;
import com.frontline.map.MapDefinition;
import com.frontline.map.MapLoader;
import com.frontline.map.ObjectiveDef;
import com.frontline.match.FrontlineMatch;
import com.frontline.match.MatchResult;
import com.frontline.match.MatchState;
import com.frontline.match.RosterPlanner;
import com.frontline.network.HudPacket;
import com.frontline.objective.CapturePoint;
import com.frontline.ping.PingType;
import com.frontline.player.LifeState;
import com.frontline.score.ScoreEvent;
import com.frontline.spawn.Position;
import com.frontline.spawn.SpawnValidator;
import com.frontline.team.Team;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * Frontline: attackers clear the sectors of the map in order (every objective of a sector), then capture the HQ.
 * Up to 32 vs 32 (humans and BOTs). Rules live in FrontlineMatch; this class connects them to Minecraft.
 */
public final class FrontlineGame extends MatchSession {
    private final MapDefinition map;
    private final ArenaLayout layout;
    private final FrontlineMatch match;
    private final Faction attackerFaction;
    private final Faction defenderFaction;

    public FrontlineGame(ServerPlayer starter, StartParams p) {
        super(starter, p);
        this.map = MapLoader.load(p.size() >= 16 ? "frontline_xl" : "frontline_large");
        this.layout = new ArenaLayout(map, starter.blockPosition().getX(), starter.blockPosition().getY(),
                starter.blockPosition().getZ());
        List<List<String>> sectorIds = new ArrayList<>();
        for (int s = 0; s < map.sectorCount(); s++) {
            List<String> ids = new ArrayList<>();
            for (ObjectiveDef o : map.objectivesIn(s)) {
                ids.add(o.id());
            }
            sectorIds.add(ids);
        }
        this.match = new FrontlineMatch(config, sectorIds);

        int count = FactionRegistry.all().size();
        Faction own = FactionRegistry.get(p.faction());
        Faction enemy = FactionRegistry.get(FactionPicker.enemyOf(p.faction(), count));
        this.attackerFaction = p.side() == 0 ? own : enemy;
        this.defenderFaction = p.side() == 0 ? enemy : own;

        ArenaBuilder.build(level, layout);

        Slot human = addHuman(starter, p.side(), p.classId(), p.primaryId(), p.attachments());
        for (int t = 0; t < 2; t++) {
            int bots = RosterPlanner.botsNeeded(p.size(), t == p.side() ? 1 : 0);
            for (int i = 0; i < bots; i++) {
                addBot(t);
            }
        }
        begin();
        Vec3 pos = pickSpawn(human);
        starter.teleportTo(level, pos.x, pos.y, pos.z, spawnYaw(human), 0.0F);
        broadcast(Component.literal("[FL] FRONTLINE: " + attackerFaction.name() + " (attackers) vs " + defenderFaction.name()
                + " (defenders), " + p.size() + "v" + p.size() + ". Attackers: clear every sector, then capture the HQ."));
    }

    @Override
    public int modeId() {
        return StartParams.FRONTLINE;
    }

    @Override
    protected MatchState state() {
        return match.state();
    }

    @Override
    protected void advance(MatchState to) {
        match.advance(to);
    }

    @Override
    protected int teamCount() {
        return 2;
    }

    @Override
    protected String teamName(int team) {
        return (team == 0 ? attackerFaction : defenderFaction).name();
    }

    @Override
    protected int teamColor(int team) {
        return (team == 0 ? attackerFaction : defenderFaction).color();
    }

    @Override
    protected float spawnYaw(Slot s) {
        return layout.spawnYaw(Team.values()[s.team]);
    }

    private List<ObjectiveDef> activeDefs() {
        return match.activeSector() < map.sectorCount() ? map.objectivesIn(match.activeSector()) : List.of();
    }

    private Vec3 objectivePos(ObjectiveDef o) {
        return new Vec3(layout.objectiveX(o), layout.standY(), layout.objectiveZ(o));
    }

    @Override
    protected Vec3 pickSpawn(Slot s) {
        Vec3 leader = squadLeaderSpawn(s, layout.standY());
        if (leader != null) {
            return leader;
        }
        List<Position> enemies = enemyPositions(s);
        double baseX = layout.spawnX(Team.values()[s.team], Math.min(match.activeSector(), map.sectorCount() - 1));
        double baseZ = layout.centerZ();
        double spreadZ = Math.min((map.maxZ() - map.minZ()) * 0.8D, 30.0D + params.size());
        for (int i = 0; i < 40; i++) {
            double x = baseX + (level.random.nextDouble() - 0.5D) * 8.0D;
            double z = baseZ + (level.random.nextDouble() - 0.5D) * spreadZ;
            if (standable(x, layout.standY(), z) && SpawnValidator.isSafe(new Position(x, layout.standY(), z), enemies,
                    config.spawnDangerRadius())) {
                return new Vec3(x, layout.standY(), z);
            }
        }
        return new Vec3(baseX, layout.standY(), baseZ);
    }

    @Override
    protected boolean canDown(Slot s) {
        for (Slot o : slots) {
            if (o != s && o.team == s.team && isAlive(o) && "medic".equals(o.classId)) {
                return true;                       // a medic is around to save you (otherwise: confirmed death)
            }
        }
        return false;
    }

    @Override
    protected void onConfirmedDeath(Slot victim, Slot killer) {
        if (victim.team == 0) {
            match.onAttackerDeath();               // tickets are spent on confirmed death only
        }
    }

    @Override
    protected void onDeployed() {
        broadcast(Component.literal("[FL] Match started!"));
    }

    @Override
    protected PingType contextPing(Slot s, Vec3 pos) {
        for (ObjectiveDef o : activeDefs()) {
            Vec3 op = objectivePos(o);
            double dx = op.x - pos.x;
            double dz = op.z - pos.z;
            if (dx * dx + dz * dz <= 12.0D * 12.0D) {
                return s.team == 0 ? PingType.ATTACK : PingType.DEFEND;
            }
        }
        return PingType.LOCATION;
    }

    @Override
    protected void tickMode() {
        List<ObjectiveDef> defs = activeDefs();
        List<int[]> counts = new ArrayList<>();
        List<Slot> attackersInside = new ArrayList<>();
        double r = config.captureRadius();
        for (ObjectiveDef o : defs) {
            int[] c = new int[2];
            Vec3 op = objectivePos(o);
            for (Slot s : slots) {
                if (!isAlive(s) || s.entityId == null) {
                    continue;
                }
                Entity e = entityOf(s);
                if (e == null) {
                    continue;
                }
                double dx = e.getX() - op.x;
                double dz = e.getZ() - op.z;
                if (dx * dx + dz * dz <= r * r && Math.abs(e.getY() - layout.standY()) <= 6.0D) {
                    c[s.team == 0 ? 0 : 1]++;
                    if (s.team == 0) {
                        attackersInside.add(s);
                    }
                }
            }
            counts.add(c);
        }
        int before = match.activeSector();
        match.tick(counts);
        if (match.state() == MatchState.ACTIVE && match.activeSector() > before) {
            for (Slot s : attackersInside) {
                score.add(squadKey(s), ScoreEvent.CAPTURE);
            }
            for (ObjectiveDef cleared : map.objectivesIn(before)) {
                ArenaBuilder.paintPad(level, layout, cleared, true);
            }
            broadcast(Component.literal("[FL] Sector " + (before + 1) + " cleared! Tickets restored, the attackers move up."));
        }
    }

    @Override
    protected Vec3 modeDestination(FLBotEntity bot, Slot s) {
        List<ObjectiveDef> defs = activeDefs();
        List<CapturePoint> points = match.activeObjectives();
        Vec3 best = null;
        double bestD = Double.MAX_VALUE;
        for (int i = 0; i < defs.size() && i < points.size(); i++) {
            if (points.get(i).isCaptured()) {
                continue;
            }
            Vec3 p = objectivePos(defs.get(i));
            double d = bot.distanceToSqr(p);
            // spread BOTs over the objectives of the sector instead of everyone taking the nearest one
            d *= 0.7D + ((bot.getId() + i) % 3) * 0.3D;
            if (d < bestD) {
                bestD = d;
                best = p;
            }
        }
        if (best == null && !defs.isEmpty()) {
            best = objectivePos(defs.get(0));
        }
        return best;
    }

    @Override
    protected HudExtra hudExtra(Slot s) {
        int totalSec = match.remainingTicks() / 20;
        String time = String.format("%02d:%02d", totalSec / 60, totalSec % 60);
        List<HudPacket.InfoLine> info = new ArrayList<>();
        info.add(new HudPacket.InfoLine("hud.frontline.status", String.valueOf(match.tickets()), time, 0xFFE6E6E6));
        if (match.activeSector() < match.sectorCount()) {
            info.add(new HudPacket.InfoLine("hud.frontline.sector", String.valueOf(match.activeSector() + 1),
                    String.valueOf(match.sectorCount()), 0xFF9CA3AA));
        }
        List<HudPacket.ObjectiveStatus> objectives = new ArrayList<>();
        List<ObjectiveDef> defs = activeDefs();
        List<CapturePoint> points = match.activeObjectives();
        for (int i = 0; i < defs.size() && i < points.size(); i++) {
            Vec3 p = objectivePos(defs.get(i));
            objectives.add(new HudPacket.ObjectiveStatus(defs.get(i).id(),
                    (byte) Math.round(points.get(i).progress() * 100.0D), (float) p.x, (float) p.z,
                    0xFF000000 | defenderFaction.color()));
        }
        return new HudExtra((byte) 0, match.remainingTicks(), info, objectives, List.of(),
                attackerFaction.name(), defenderFaction.name(), 0xFF000000 | attackerFaction.color(),
                0xFF000000 | defenderFaction.color());
    }

    @Override
    protected ResultInfo resultFor(Slot s) {
        MatchResult r = match.result();
        boolean attackersWon = r.outcome() == MatchResult.Outcome.ATTACKERS_WIN;
        boolean win = attackersWon == (s.team == 0);
        return new ResultInfo(win ? 0 : 1, "screen.frontline.results.reason." + r.reason().name().toLowerCase(), 0,
                (attackersWon ? attackerFaction : defenderFaction).name());
    }
}
