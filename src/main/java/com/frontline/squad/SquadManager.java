package com.frontline.squad;

import com.frontline.team.Team;

import java.util.ArrayList;
import java.util.List;

/** Squads of up to 4 (humans and BOTs mixed). The leader is the first member; leadership passes on when the leader leaves. */
public final class SquadManager {
    public static final int MAX_SIZE = 4;

    public static final class Squad {
        private final int id;
        private final Team team;
        private final List<String> members = new ArrayList<>();

        private Squad(int id, Team team) {
            this.id = id;
            this.team = team;
        }

        public int id() { return id; }
        public Team team() { return team; }
        public List<String> members() { return List.copyOf(members); }
        public String leader() { return members.isEmpty() ? null : members.get(0); }
    }

    private final List<Squad> squads = new ArrayList<>();
    private int nextId = 1;

    /** Adds a member to the first squad of the team with room, or opens a new one. Returns the squad. */
    public Squad assign(Team team, String memberId) {
        if (squadOf(memberId) != null) {
            throw new IllegalArgumentException("already in a squad: " + memberId);
        }
        for (Squad s : squads) {
            if (s.team == team && s.members.size() < MAX_SIZE) {
                s.members.add(memberId);
                return s;
            }
        }
        Squad s = new Squad(nextId++, team);
        s.members.add(memberId);
        squads.add(s);
        return s;
    }

    public void remove(String memberId) {
        Squad s = squadOf(memberId);
        if (s == null) {
            return;
        }
        s.members.remove(memberId);
        if (s.members.isEmpty()) {
            squads.remove(s);
        }
    }

    public Squad squadOf(String memberId) {
        for (Squad s : squads) {
            if (s.members.contains(memberId)) {
                return s;
            }
        }
        return null;
    }

    public boolean isLeader(String memberId) {
        Squad s = squadOf(memberId);
        return s != null && memberId.equals(s.leader());
    }

    public List<Squad> squads() {
        return List.copyOf(squads);
    }
}
