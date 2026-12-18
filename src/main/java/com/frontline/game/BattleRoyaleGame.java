package com.frontline.game;

import com.frontline.FrontLineMod;
import com.frontline.entity.FLBotEntity;
import com.frontline.faction.FactionRegistry;
import com.frontline.match.MatchState;
import com.frontline.mode.battleroyale.BattleRoyaleMatch;
import com.frontline.mode.battleroyale.LootTable;
import com.frontline.mode.battleroyale.SafeZone;
import com.frontline.mode.battleroyale.ZonePhase;
import com.frontline.network.HudPacket;
import com.frontline.player.DownState;
import com.frontline.registry.ModItems;
import com.frontline.weapon.Weapons;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

/**
 * Battle Royale: drop onto an island, loot, survive the shrinking zone. Solo, Duo or Squad (4).
 * No respawn; down and revive for Duo/Squad. Rules live in BattleRoyaleMatch/SafeZone/LootTable.
 */
public final class BattleRoyaleGame extends MatchSession {
    private enum LootKind { GUN, AMMO, MEDKIT, ARMOR }

    private record LootItem(UUID id, Vec3 pos, LootKind kind, int amount, String gunId) {}

    private static final class Airdrop {
        final Vec3 pos;
        int ticksLeft = 20 * 90;

        Airdrop(Vec3 pos) {
            this.pos = pos;
        }
    }

    private static final int DROP_HEIGHT = 120;

    private final int teamSize;
    private final int teams;
    private final int islandSize;
    private final int fy;
    private final int standY;
    private final int cx;
    private final int cz;
    private final BattleRoyaleMatch br;
    private final SafeZone zone;
    private final LootTable lootTable;
    private final LootTable airdropTable;
    private final List<int[]> lootPoints;
    private final Vec3[] anchors;
    private final List<LootItem> loot = new ArrayList<>();
    private final List<Airdrop> airdrops = new ArrayList<>();
    private final Set<Integer> dropping = new HashSet<>();
    private final Set<Integer> announcedOut = new HashSet<>();
    private final Map<Integer, Vec3> roam = new HashMap<>();
    private final Random random;
    private final double prevBorderSize;
    private final double prevBorderX;
    private final double prevBorderZ;
    private int lastPhase = -1;

    public BattleRoyaleGame(ServerPlayer starter, StartParams p) {
        super(starter, p);
        this.teamSize = p.format();
        this.teams = (p.size() + teamSize - 1) / teamSize;
        this.standY = starter.blockPosition().getY();
        this.fy = standY - 1;
        this.cx = starter.blockPosition().getX();
        this.cz = starter.blockPosition().getZ();
        this.random = new Random(level.random.nextLong());

        JsonObject cfg = readConfig();
        this.islandSize = cfg.get("size").getAsInt();
        List<ZonePhase> phases = new ArrayList<>();
        for (JsonElement el : cfg.getAsJsonArray("zone")) {
            JsonObject o = el.getAsJsonObject();
            phases.add(new ZonePhase(o.get("wait").getAsInt(), o.get("shrink").getAsInt(),
                    o.get("endRadius").getAsDouble(), o.get("dps").getAsDouble()));
        }
        this.zone = new SafeZone(cx + 0.5D, cz + 0.5D, islandSize / 2.0D, phases, random.nextLong());
        this.lootTable = buildLootTable(cfg.getAsJsonArray("loot"));
        this.airdropTable = buildLootTable(cfg.getAsJsonArray("airdrop"));

        Map<String, List<String>> teamMembers = new LinkedHashMap<>();
        Slot human = addHuman(starter, 0, null, null, List.of());
        human.armor = com.frontline.combat.ArmorModel.standard(0);
        List<Slot> all = new ArrayList<>();
        all.add(human);
        for (int t = 0; t < teams; t++) {
            int bots = t == 0 ? teamSize - 1 : teamSize;
            for (int i = 0; i < bots; i++) {
                Slot b = addBot(t);
                b.primaryId = null;                      // BOTs also start with nothing and have to loot
                b.botMedkits = 0;
                all.add(b);
            }
        }
        for (Slot s : all) {
            teamMembers.computeIfAbsent("T" + s.team, k -> new ArrayList<>()).add(squadKey(s));
        }
        BattleRoyaleMatch.Mode mode = teamSize == 1 ? BattleRoyaleMatch.Mode.SOLO
                : teamSize == 2 ? BattleRoyaleMatch.Mode.DUO : BattleRoyaleMatch.Mode.SQUAD;
        this.br = new BattleRoyaleMatch(mode, teamMembers);

        this.prevBorderSize = level.getWorldBorder().getSize();
        this.prevBorderX = level.getWorldBorder().getCenterX();
        this.prevBorderZ = level.getWorldBorder().getCenterZ();
        level.getWorldBorder().setCenter(cx + 0.5D, cz + 0.5D);
        level.getWorldBorder().setSize(islandSize);

        this.lootPoints = ArenaBuilder.buildIsland(level, cx, fy, cz, islandSize, cfg.get("towns").getAsInt(), random.nextLong());
        this.anchors = new Vec3[teams];
        double radius = islandSize * 0.4D;
        for (int t = 0; t < teams; t++) {
            double a = random.nextDouble() * Math.PI * 2.0D;
            double d = Math.sqrt(random.nextDouble()) * radius;
            anchors[t] = new Vec3(cx + 0.5D + Math.cos(a) * d, standY + DROP_HEIGHT, cz + 0.5D + Math.sin(a) * d);
        }
        begin();
        broadcast(Component.literal("[FL] BATTLE ROYALE: " + p.size() + " fighters, " + teams + " teams. "
                + "You will drop in a few seconds - loot up and stay inside the zone."));
    }

    private static JsonObject readConfig() {
        try (InputStream in = BattleRoyaleGame.class.getResourceAsStream("/frontline/maps/br_island.json")) {
            if (in == null) {
                throw new IllegalStateException("br_island.json not found");
            }
            return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (java.io.IOException e) {
            throw new IllegalStateException("Could not read br_island.json: " + e.getMessage(), e);
        }
    }

    /** Loot entries whose weapons/ammo do not exist in TACZ are dropped, never guessed. */
    private static LootTable buildLootTable(JsonArray array) {
        List<LootTable.Entry> entries = new ArrayList<>();
        for (JsonElement el : array) {
            JsonObject o = el.getAsJsonObject();
            String type = o.get("type").getAsString();
            int weight = o.get("weight").getAsInt();
            int min = o.has("min") ? o.get("min").getAsInt() : 1;
            int max = o.has("max") ? o.get("max").getAsInt() : min;
            if (type.equals("gun") || type.equals("ammo")) {
                ResourceLocation id = ResourceLocation.tryParse(o.get("id").getAsString());
                if (id == null || !Weapons.get().validateWeapon(id)) {
                    FrontLineMod.LOGGER.warn("BR loot: '{}' not found in TACZ, skipped", o.get("id").getAsString());
                    continue;
                }
                entries.add(new LootTable.Entry(type + ":" + id, weight, min, max));
            } else {
                entries.add(new LootTable.Entry(type, weight, min, max));
            }
        }
        boolean hasGun = entries.stream().anyMatch(e -> e.itemId().startsWith("gun:"));
        if (!hasGun) {
            throw new IllegalStateException("No Battle Royale weapon exists in TACZ (is the default gun pack installed?)");
        }
        return new LootTable(entries);
    }

    @Override
    public int modeId() {
        return StartParams.BATTLE_ROYALE;
    }

    @Override
    protected int teamCount() {
        return teams;
    }

    @Override
    protected String teamName(int team) {
        int n = FactionRegistry.all().size();
        return FactionRegistry.get(team).name() + (team >= n ? " " + (team / n + 1) : "");
    }

    @Override
    protected int teamColor(int team) {
        return FactionRegistry.get(team).color();
    }

    @Override
    protected boolean allowLateJoin() {
        return false;
    }

    @Override
    protected int respawnDelay() {
        return Integer.MAX_VALUE;                         // no respawn in Battle Royale
    }

    @Override
    protected int initialArmor(Slot s) {
        return 0;
    }

    @Override
    protected void giveLoadout(Slot s, ServerPlayer sp) {
        sp.getInventory().clearContent();                 // everything has to be looted
    }

    @Override
    protected float spawnYaw(Slot s) {
        return random.nextFloat() * 360.0F;
    }

    @Override
    protected Vec3 pickSpawn(Slot s) {
        Vec3 a = anchors[Math.min(s.team, anchors.length - 1)];
        return new Vec3(a.x + (random.nextDouble() - 0.5D) * 10.0D, a.y + random.nextDouble() * 6.0D,
                a.z + (random.nextDouble() - 0.5D) * 10.0D);
    }

    @Override
    protected void afterSpawn(Slot s) {
        Entity e = entityOf(s);
        if (e instanceof LivingEntity le) {
            le.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 20 * 90, 0, false, false, false));
            dropping.add(s.id);
        }
        if (s.bot && e instanceof FLBotEntity bot) {
            bot.mags = 0;
            bot.medkits = 0;
        }
    }

    // ------------------------------------------------------------------ down, revive, elimination

    @Override
    protected boolean canDown(Slot s) {
        if (teamSize == 1) {
            return false;
        }
        for (Slot o : slots) {
            if (o != s && o.team == s.team && isAlive(o)) {
                return true;
            }
        }
        return false;
    }

    @Override
    protected DownState newDownState() {
        return DownState.battleRoyale();
    }

    @Override
    protected boolean canRevive(Slot reviver) {
        return true;                                       // any teammate can revive in Battle Royale
    }

    @Override
    protected void onDowned(Slot s) {
        br.onLethalDamage(squadKey(s));
    }

    @Override
    protected void onRevived(Slot s) {
        br.revive(squadKey(s));
    }

    @Override
    protected void onConfirmedDeath(Slot victim, Slot killer) {
        br.forceEliminate(squadKey(victim));
        dropping.remove(victim.id);
    }

    // ------------------------------------------------------------------ the match

    @Override
    protected void onDeployed() {
        for (int[] p : lootPoints) {
            int n = 2 + random.nextInt(2);
            for (int i = 0; i < n; i++) {
                spawnDrop(lootTable.roll(random), p[0] + 0.5D + (random.nextDouble() - 0.5D) * 2.0D, fy + 1.3D,
                        p[1] + 0.5D + (random.nextDouble() - 0.5D) * 2.0D);
            }
        }
        broadcast(Component.literal("[FL] Drop! " + loot.size() + " items are lying around the towns."));
    }

    private void spawnDrop(LootTable.Drop drop, double x, double y, double z) {
        String id = drop.itemId();
        if (id.startsWith("gun:")) {
            ResourceLocation gun = ResourceLocation.tryParse(id.substring(4));
            ItemStack stack = gun == null ? ItemStack.EMPTY : Weapons.get().createGun(gun);
            if (!stack.isEmpty()) {
                spawnItem(stack, x, y, z, LootKind.GUN, 1, gun.toString());
            }
        } else if (id.startsWith("ammo:")) {
            ResourceLocation gun = ResourceLocation.tryParse(id.substring(5));
            if (gun != null) {
                for (ItemStack ammo : Weapons.get().createAmmo(gun, drop.count())) {
                    spawnItem(ammo, x, y, z, LootKind.AMMO, 2, gun.toString());
                }
            }
        } else if (id.equals("medkit")) {
            spawnItem(new ItemStack(ModItems.MEDKIT.get(), drop.count()), x, y, z, LootKind.MEDKIT, drop.count(), "");
        } else if (id.equals("armor_plate")) {
            spawnItem(new ItemStack(ModItems.ARMOR_PLATE.get(), drop.count()), x, y, z, LootKind.ARMOR, drop.count(), "");
        }
    }

    private void spawnItem(ItemStack stack, double x, double y, double z, LootKind kind, int amount, String gunId) {
        ItemEntity ie = new ItemEntity(level, x, y, z, stack);
        ie.setUnlimitedLifetime();
        ie.setDeltaMovement(Vec3.ZERO);
        level.addFreshEntity(ie);
        loot.add(new LootItem(ie.getUUID(), new Vec3(x, y, z), kind, amount, gunId));
    }

    @Override
    protected void tickMode() {
        zone.tick();
        if (zone.phaseIndex() != lastPhase) {
            if (lastPhase >= 0) {
                spawnAirdrop();
            }
            lastPhase = zone.phaseIndex();
        }
        tickLanding();
        if (tickCounter % 20 == 0) {
            applyZoneDamage();
        }
        tickAirdrops();
        for (int t = 0; t < teams; t++) {
            if (br.placementOf("T" + t) != null && announcedOut.add(t) && !(br.isFinished() && t == winnerTeam())) {
                broadcast(Component.literal("[FL] " + teamName(t) + " was eliminated (#" + br.placementOf("T" + t) + ")."));
            }
        }
        if (br.isFinished() && state() == MatchState.ACTIVE) {
            broadcast(Component.literal("[FL] " + (winnerTeam() >= 0 ? teamName(winnerTeam()) : "Nobody") + " wins!"));
            advance(MatchState.RESULTS);
        }
    }

    private int winnerTeam() {
        String w = br.winner();
        return w == null ? -1 : Integer.parseInt(w.substring(1));
    }

    /** Parachute: slow falling ends when the fighter touches the ground. */
    private void tickLanding() {
        if (dropping.isEmpty()) {
            return;
        }
        for (Integer id : new ArrayList<>(dropping)) {
            Slot s = byId.get(id);
            Entity e = s == null ? null : entityOf(s);
            if (e instanceof LivingEntity le && (le.onGround() || le.getY() < standY + 1.5D)) {
                le.removeEffect(MobEffects.SLOW_FALLING);
                dropping.remove(id);
            }
        }
    }

    private void applyZoneDamage() {
        float amount = (float) (zone.damagePerTick() * 20.0D);
        for (Slot s : new ArrayList<>(slots)) {
            if (!(isAlive(s) || s.life.state() == com.frontline.player.LifeState.DOWNED) || s.entityId == null) {
                continue;
            }
            Entity e = entityOf(s);
            if (e instanceof LivingEntity le && zone.isOutside(le.getX(), le.getZ())) {
                le.hurt(level.damageSources().outOfBorder(), amount);
            }
        }
    }

    private void spawnAirdrop() {
        double a = random.nextDouble() * Math.PI * 2.0D;
        double d = Math.sqrt(random.nextDouble()) * zone.nextRadius() * 0.7D;
        double x = zone.nextCenterX() + Math.cos(a) * d;
        double z = zone.nextCenterZ() + Math.sin(a) * d;
        Vec3 pos = new Vec3(x, fy + 1.3D, z);
        for (int i = 0; i < 5; i++) {
            spawnDrop(airdropTable.roll(random), x + (random.nextDouble() - 0.5D) * 3.0D, fy + 1.3D,
                    z + (random.nextDouble() - 0.5D) * 3.0D);
        }
        airdrops.add(new Airdrop(pos));
        broadcast(Component.literal("[FL] AIRDROP at X " + (int) x + " Z " + (int) z + "!"));
    }

    private void tickAirdrops() {
        if (airdrops.isEmpty()) {
            return;
        }
        airdrops.removeIf(a -> --a.ticksLeft <= 0);
        if (tickCounter % 10 != 0) {
            return;
        }
        DustParticleOptions dust = new DustParticleOptions(new Vector3f(1.0F, 0.9F, 0.1F), 3.0F);
        for (Airdrop a : airdrops) {
            for (Slot h : humans()) {
                ServerPlayer sp = playerOf(h);
                if (sp != null) {
                    for (int i = 0; i < 40; i += 2) {
                        level.sendParticles(sp, dust, true, a.pos.x, a.pos.y + i, a.pos.z, 1, 0.0D, 0.0D, 0.0D, 0.0D);
                    }
                }
            }
        }
    }

    @Override
    protected void onCleanup() {
        level.getWorldBorder().setCenter(prevBorderX, prevBorderZ);
        level.getWorldBorder().setSize(prevBorderSize);
        for (LootItem item : loot) {
            Entity e = level.getEntity(item.id());
            if (e != null) {
                e.discard();
            }
        }
        loot.clear();
    }

    // ------------------------------------------------------------------ BOT looting and movement

    @Override
    public ItemEntity lootFor(FLBotEntity bot) {
        Slot s = byEntity.get(bot.getUUID());
        if (s == null || loot.isEmpty()) {
            return null;
        }
        boolean hasGun = Weapons.get().holdsGun(bot);
        LootItem best = null;
        double bestScore = 0.0D;
        for (LootItem item : loot) {
            double d = bot.position().distanceTo(item.pos());
            if (d > 70.0D) {
                continue;
            }
            double value = switch (item.kind()) {
                case GUN -> hasGun ? 0.0D : 6.0D;
                case AMMO -> hasGun ? (bot.mags < 4 ? 2.5D : 0.3D) : 0.2D;
                case MEDKIT -> bot.medkits < 2 ? 1.5D : 0.3D;
                case ARMOR -> s.armor.armor() < 50 ? 1.2D : 0.2D;
            };
            double score = value / (d + 8.0D);
            if (score > bestScore) {
                bestScore = score;
                best = item;
            }
        }
        if (best == null) {
            return null;
        }
        return level.getEntity(best.id()) instanceof ItemEntity ie && ie.isAlive() ? ie : null;
    }

    @Override
    public boolean tryPickup(FLBotEntity bot, ItemEntity item) {
        Slot s = byEntity.get(bot.getUUID());
        LootItem found = null;
        for (LootItem l : loot) {
            if (l.id().equals(item.getUUID())) {
                found = l;
                break;
            }
        }
        if (s == null || found == null) {
            return false;
        }
        switch (found.kind()) {
            case GUN -> {
                if (Weapons.get().holdsGun(bot)) {
                    return false;
                }
                s.primaryId = found.gunId();
                ResourceLocation id = ResourceLocation.tryParse(found.gunId());
                if (id != null) {
                    Weapons.get().equip(bot, id);
                }
                bot.mags = Math.max(bot.mags, 2);
            }
            case AMMO -> bot.mags = Math.min(8, bot.mags + 2);
            case MEDKIT -> bot.medkits += Math.max(1, found.amount());
            case ARMOR -> s.armor = com.frontline.combat.ArmorModel.standard(Math.min(100, s.armor.armor() + 25));
        }
        item.discard();
        loot.remove(found);
        return true;
    }

    @Override
    protected Vec3 modeDestination(FLBotEntity bot, Slot s) {
        boolean outside = zone.isOutside(bot.getX(), bot.getZ());
        if (outside || zone.stage() == SafeZone.Stage.SHRINKING) {
            return new Vec3(zone.nextCenterX(), standY, zone.nextCenterZ());
        }
        if (zone.phaseIndex() == 0 && zone.stage() == SafeZone.Stage.WAITING && !lootPoints.isEmpty()) {
            Vec3 r = roam.get(s.id);
            if (r == null || bot.position().distanceToSqr(r) < 100.0D) {
                int[] p = lootPoints.get(random.nextInt(lootPoints.size()));
                r = new Vec3(p[0] + 0.5D, standY, p[1] + 0.5D);
                roam.put(s.id, r);
            }
            return r;
        }
        return new Vec3(zone.centerX(), standY, zone.centerZ());
    }

    // ------------------------------------------------------------------ HUD and results

    @Override
    protected HudExtra hudExtra(Slot s) {
        int playersAlive = 0;
        for (Slot o : slots) {
            if (o.life.state() == com.frontline.player.LifeState.ALIVE || o.life.state() == com.frontline.player.LifeState.DOWNED) {
                playersAlive++;
            }
        }
        List<HudPacket.InfoLine> info = new ArrayList<>();
        info.add(new HudPacket.InfoLine("hud.br.alive", String.valueOf(br.teamsAlive()), String.valueOf(playersAlive), 0xFFE6E6E6));
        int sec = zone.stageTicksRemaining() / 20;
        String t = String.format("%d:%02d", sec / 60, sec % 60);
        String key = zone.stage() == SafeZone.Stage.WAITING ? "hud.br.zone.waiting"
                : zone.stage() == SafeZone.Stage.SHRINKING ? "hud.br.zone.shrinking" : "hud.br.zone.final";
        info.add(new HudPacket.InfoLine(key, t, "", 0xFF9CA3AA));
        Entity me = entityOf(s);
        if (me != null && zone.isOutside(me.getX(), me.getZ()) && isAlive(s)) {
            info.add(new HudPacket.InfoLine("hud.br.outside", "", "", 0xFFFF4D4D));
        }
        List<HudPacket.Marker> markers = new ArrayList<>();
        markers.add(new HudPacket.Marker(HudPacket.MARKER_ZONE, (float) zone.centerX(), (float) zone.centerZ(), (float) zone.radius()));
        markers.add(new HudPacket.Marker(HudPacket.MARKER_NEXT_ZONE, (float) zone.nextCenterX(), (float) zone.nextCenterZ(),
                (float) zone.nextRadius()));
        for (Airdrop a : airdrops) {
            markers.add(new HudPacket.Marker(HudPacket.MARKER_AIRDROP, (float) a.pos.x, (float) a.pos.z, 0));
        }
        return new HudExtra((byte) 1, zone.stageTicksRemaining(), info, List.of(), markers, "", "", 0xFFE6E6E6, 0xFFE6E6E6);
    }

    @Override
    protected ResultInfo resultFor(Slot s) {
        int winner = winnerTeam();
        Integer place = br.placementOf("T" + s.team);
        int result = winner == s.team ? 0 : 1;
        return new ResultInfo(result, "screen.frontline.results.reason.last_standing", place == null ? 0 : place,
                winner >= 0 ? teamName(winner) : "");
    }
}
