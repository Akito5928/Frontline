package com.frontline.game;

import com.frontline.entity.FLBotEntity;
import com.frontline.faction.Faction;
import com.frontline.faction.FactionRegistry;
import com.frontline.map.MapLoader;
import com.frontline.map.StandoffMap;
import com.frontline.match.MatchState;
import com.frontline.match.RosterPlanner;
import com.frontline.mode.standoff.NeutralPoint;
import com.frontline.mode.standoff.StandoffMatch;
import com.frontline.network.HudPacket;
import com.frontline.ping.PingType;
import com.frontline.score.ScoreEvent;
import com.frontline.spawn.Position;
import com.frontline.spawn.SpawnValidator;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Standoff: 2-5 teams fight over neutral points around a shared arena; every team has an uncapturable home base.
 * A point scores for its owner every second. Rules live in StandoffMatch.
 */
public final class StandoffGame extends MatchSession {
    private static final int SCORE_TARGET = 300;
    private static final int DURATION_TICKS = 20 * 60 * 20;
    private static final int CAPTURE_TICKS = 20 * 25;

    private final StandoffMap map;
    private final StandoffLayout layout;
    private final StandoffMatch match;
    private final int teams;
    private final Faction[] factions;
    private final int[] lastOwner;
    private final Map<Integer, int[]> botChoice = new HashMap<>();   // slot id -> {point index, expire tick}

    public StandoffGame(ServerPlayer starter, StartParams p) {
        super(starter, p);
        this.map = MapLoader.loadStandoff("standoff_arena");
        this.teams = Math.min(p.format(), map.maxTeams());
        this.layout = new StandoffLayout(map, starter.blockPosition().getX(), starter.blockPosition().getY(),
                starter.blockPosition().getZ());
        List<String> pointIds = new ArrayList<>();
        for (StandoffMap.Spot s : map.points()) {
            pointIds.add(s.id());
        }
        this.match = new StandoffMatch(teams, pointIds, CAPTURE_TICKS, SCORE_TARGET, DURATION_TICKS);
        this.lastOwner = new int[pointIds.size()];
        java.util.Arrays.fill(lastOwner, NeutralPoint.NO_TEAM);
        this.factions = new Faction[teams];
        for (int t = 0; t < teams; t++) {
            factions[t] = FactionRegistry.get(p.faction() + t);
        }

        StandoffArenaBuild.run(level, layout, teams);

        Slot human = addHuman(starter, 0, p.classId(), p.primaryId(), p.attachments());
        for (int t = 0; t < teams; t++) {
            int bots = RosterPlanner.botsNeeded(p.size(), t == 0 ? 1 : 0);
            for (int i = 0; i < bots; i++) {
                addBot(t);
            }
        }
        begin();
        Vec3 pos = pickSpawn(human);
        starter.teleportTo(level, pos.x, pos.y, pos.z, spawnYaw(human), 0.0F);
        StringBuilder names = new StringBuilder();
        for (int t = 0; t < teams; t++) {
            names.append(t == 0 ? "" : " vs ").append(teamName(t));
        }
        broadcast(Component.literal("[FL] STANDOFF: " + names + " (" + p.size() + " each). Hold the neutral points: "
                + SCORE_TARGET + " points wins."));
    }

    @Override
    public int modeId() {
        return StartParams.STANDOFF;
    }

    @Override
    protected int teamCount() {
        return teams;
    }

    @Override
    protected String teamName(int team) {
        Faction f = factions[team];
        return team >= FactionRegistry.all().size() ? f.name() + " II" : f.name();
    }

    @Override
    protected int teamColor(int team) {
        return factions[team].color();
    }

    private StandoffMap.Spot home(int team) {
        return map.homes().get(Math.min(team, map.homes().size() - 1));
    }

    @Override
    protected float spawnYaw(Slot s) {
        return layout.yawTowardCentre(home(s.team));
    }

    private Vec3 pointPos(StandoffMap.Spot p) {
        return new Vec3(layout.absX(p.x()), layout.standY(), layout.absZ(p.z()));
    }

    @Override
    protected Vec3 pickSpawn(Slot s) {
        Vec3 leader = squadLeaderSpawn(s, layout.standY());
        if (leader != null) {
            return leader;
        }
        StandoffMap.Spot h = home(s.team);
        List<Position> enemies = enemyPositions(s);
        for (int i = 0; i < 30; i++) {
            double x = layout.absX(h.x()) + (level.random.nextDouble() - 0.5D) * 10.0D;
            double z = layout.absZ(h.z()) + (level.random.nextDouble() - 0.5D) * 10.0D;
            if (standable(x, layout.standY(), z) && SpawnValidator.isSafe(new Position(x, layout.standY(), z), enemies,
                    config.spawnDangerRadius())) {
                return new Vec3(x, layout.standY(), z);
            }
        }
        return new Vec3(layout.absX(h.x()), layout.standY(), layout.absZ(h.z()));
    }

    @Override
    protected boolean canDown(Slot s) {
        for (Slot o : slots) {
            if (o != s && o.team == s.team && isAlive(o) && "medic".equals(o.classId)) {
                return true;
            }
        }
        return false;
    }

    @Override
    protected void onConfirmedDeath(Slot victim, Slot killer) {
        if (killer != null && killer.team != victim.team) {
            match.onKill(killer.team);
        }
    }

    @Override
    protected PingType contextPing(Slot s, Vec3 pos) {
        for (int i = 0; i < map.points().size(); i++) {
            Vec3 p = pointPos(map.points().get(i));
            double dx = p.x - pos.x;
            double dz = p.z - pos.z;
            if (dx * dx + dz * dz <= 12.0D * 12.0D) {
                return match.points().get(i).owner() == s.team ? PingType.DEFEND : PingType.ATTACK;
            }
        }
        return PingType.LOCATION;
    }

    @Override
    protected void tickMode() {
        List<int[]> counts = new ArrayList<>();
        List<List<Slot>> inside = new ArrayList<>();
        double r = config.captureRadius();
        for (StandoffMap.Spot spot : map.points()) {
            int[] c = new int[teams];
            List<Slot> here = new ArrayList<>();
            Vec3 pp = pointPos(spot);
            for (Slot s : slots) {
                if (!isAlive(s) || s.entityId == null || s.team >= teams) {
                    continue;
                }
                Entity e = entityOf(s);
                if (e == null) {
                    continue;
                }
                double dx = e.getX() - pp.x;
                double dz = e.getZ() - pp.z;
                if (dx * dx + dz * dz <= r * r && Math.abs(e.getY() - layout.standY()) <= 6.0D) {
                    c[s.team]++;
                    here.add(s);
                }
            }
            counts.add(c);
            inside.add(here);
        }
        match.tick(counts);
        for (int i = 0; i < map.points().size(); i++) {
            int owner = match.points().get(i).owner();
            if (owner != lastOwner[i]) {
                lastOwner[i] = owner;
                StandoffMap.Spot spot = map.points().get(i);
                ArenaBuilder.paintPoint(level, l(spot.x(), true), layout.floorY(), l(spot.z(), false), owner);
                if (owner >= 0) {
                    for (Slot s : inside.get(i)) {
                        if (s.team == owner) {
                            score.add(squadKey(s), ScoreEvent.CAPTURE);
                        }
                    }
                    broadcast(Component.literal("[FL] " + teamName(owner) + " captured " + spot.id() + "."));
                }
            }
        }
        if (match.result() != null && state() == MatchState.ACTIVE) {
            advance(MatchState.RESULTS);
        }
    }

    private int l(double rel, boolean x) {
        return (x ? layout.x0() : layout.z0()) + (int) rel;
    }

    @Override
    protected Vec3 modeDestination(FLBotEntity bot, Slot s) {
        int[] choice = botChoice.get(s.id);
        if (choice == null || choice[1] < tickCounter) {
            choice = new int[]{chooseTarget(bot, s), (int) tickCounter + 400 + level.random.nextInt(400)};
            botChoice.put(s.id, choice);
        }
        return pointPos(map.points().get(choice[0]));
    }

    /** Prefer points nobody on the own team holds and that are close; sometimes defend (or flank to a far point). */
    private int chooseTarget(FLBotEntity bot, Slot s) {
        double total = 0;
        double[] w = new double[map.points().size()];
        for (int i = 0; i < w.length; i++) {
            double d = bot.position().distanceTo(pointPos(map.points().get(i)));
            double base = match.points().get(i).owner() == s.team ? 0.2D : 1.0D;
            w[i] = base / (d / 40.0D + 1.0D) + 0.05D;
            total += w[i];
        }
        double r = level.random.nextDouble() * total;
        for (int i = 0; i < w.length; i++) {
            r -= w[i];
            if (r <= 0) {
                return i;
            }
        }
        return w.length - 1;
    }

    @Override
    protected HudExtra hudExtra(Slot s) {
        int totalSec = Math.max(0, (DURATION_TICKS - match.elapsedTicks()) / 20);
        List<HudPacket.InfoLine> info = new ArrayList<>();
        info.add(new HudPacket.InfoLine("hud.standoff.time", String.format("%02d:%02d", totalSec / 60, totalSec % 60), "", 0xFFE6E6E6));
        for (int t = 0; t < teams; t++) {
            info.add(new HudPacket.InfoLine("hud.standoff.team", teamName(t),
                    match.score(t) + "/" + SCORE_TARGET, 0xFF000000 | teamColor(t)));
        }
        List<HudPacket.ObjectiveStatus> objectives = new ArrayList<>();
        for (int i = 0; i < map.points().size(); i++) {
            NeutralPoint p = match.points().get(i);
            StandoffMap.Spot spot = map.points().get(i);
            int pct = p.owner() >= 0 && p.capturingTeam() < 0 ? 100 : (int) Math.round(p.progress() * 100.0D);
            objectives.add(new HudPacket.ObjectiveStatus(spot.id(), (byte) pct, (float) layout.absX(spot.x()),
                    (float) layout.absZ(spot.z()), p.owner() >= 0 ? 0xFF000000 | teamColor(p.owner()) : 0xFF9CA3AA));
        }
        return new HudExtra((byte) 2, DURATION_TICKS - match.elapsedTicks(), info, objectives, List.of(), "", "",
                0xFFE6E6E6, 0xFFE6E6E6);
    }

    @Override
    protected ResultInfo resultFor(Slot s) {
        StandoffMatch.Result r = match.result();
        int winner = r == null ? StandoffMatch.Result.DRAW : r.winnerTeam();
        int result = winner == StandoffMatch.Result.DRAW ? 2 : (winner == s.team ? 0 : 1);
        String reason = r != null && r.reason() == StandoffMatch.Reason.SCORE_TARGET
                ? "screen.frontline.results.reason.score_target" : "screen.frontline.results.reason.time_expired";
        return new ResultInfo(result, reason, 0, winner < 0 ? "" : teamName(winner));
    }
}
