package com.sharedfate;

import java.util.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.phys.Vec3;

/** Server-authoritative incapacitation. A downed player is still alive; only
 * a forfeiture, expiry, or team elimination enters the original death/reset path. */
public final class DownedPlayers {
    public static final int WINDOW_TICKS = 60 * 20;
    public static final int REVIVE_TICKS = 5 * 20;
    private static final double RESCUE_RANGE_SQUARED = 2.5 * 2.5;
    private static final Map<ServerPlayer, State> DOWNED = new IdentityHashMap<>();
    private static final Set<ServerPlayer> FINALIZING = Collections.newSetFromMap(new IdentityHashMap<>());

    private static final class State {
        final ServerLevel level;
        final Vec3 anchor;
        final DamageSource cause;
        final boolean oldGlow;
        final boolean oldGravity;
        int remaining = WINDOW_TICKS;
        int progress;
        int correctionCooldown;
        ServerPlayer rescuer;

        State(ServerPlayer p, DamageSource cause) {
            this.level = p.level();
            this.anchor = p.position();
            this.cause = cause;
            this.oldGlow = p.hasGlowingTag();
            this.oldGravity = p.isNoGravity();
        }
    }

    private DownedPlayers() {}

    public static boolean isDowned(ServerPlayer player) {
        return DOWNED.containsKey(player);
    }

    /** Called at HEAD of the existing death mixin, before any shared item wipe. */
    public static boolean intercept(ServerPlayer p, DamageSource cause) {
        if (FINALIZING.contains(p) || !SharedFate.isActive(p) ||
            !SharedFate.enabled(p.level().getServer())) return false;
        if (isDowned(p)) {
            if (cause.is(DamageTypes.GENERIC_KILL) || cause.is(DamageTypes.FELL_OUT_OF_WORLD)) {
                State st = DOWNED.remove(p);
                SharedFate.data(st.level.getServer()).clearDowned(p.getUUID());
                restore(p, st);
                return false;
            }
            p.setHealth(1.0F);
            return true;
        }
        // An admin /kill and the void are intentionally real deaths.
        if (cause.is(DamageTypes.GENERIC_KILL) || cause.is(DamageTypes.FELL_OUT_OF_WORLD)) return false;

        State st = new State(p, cause);
        DOWNED.put(p, st);
        SharedFate.data(p.level().getServer()).markDowned(p.getUUID(), st.oldGlow, st.oldGravity);
        p.setHealth(1.0F);
        p.stopUsingItem();
        p.stopRiding();
        if (p.containerMenu != p.inventoryMenu) {
            if (p.connection != null) p.closeContainer(); else p.doCloseContainer();
        }
        // Normal menu closure returns items; do not discard their contents until true death.
        p.inventoryMenu.removed(p);
        freeze(p, st);
        // If no eligible living teammate remains, the rescue window cannot be used.
        // Finalize the downed group synchronously, not after one minute.
        if (SharedFate.members(p.level().getServer()).stream()
                .noneMatch(x -> x.isAlive() && !isDowned(x))) {
            eliminateTeam(p);
            return true;
        }
        tellTeam(p, "shared_fate.downed", "%s is down! Sneak nearby for 5 seconds to revive within 60 seconds.", p.getDisplayName());
        return true;
    }

    private static void eliminateTeam(ServerPlayer last) {
        MinecraftServer server = last.level().getServer();
        List<ServerPlayer> victims = new ArrayList<>(SharedFate.members(server).stream()
            .filter(DownedPlayers::isDowned).toList());
        if (!victims.contains(last)) victims.add(last);
        tellTeam(last, "shared_fate.team_wipe", "Team eliminated! All downed players are dead.");
        // Clear shared inventory and temporary menus once, before any vanilla death drops.
        DeathReset.onDeath(last);
        for (ServerPlayer p : victims) DeathReset.afterTeamReset(p, () -> finish(p));
    }

    private static void freeze(ServerPlayer p, State s) {
        p.setHealth(1.0F);
        p.setNoGravity(true);
        p.setGlowingTag(true);
        p.setSprinting(false);
        p.setPose(Pose.SWIMMING);
        p.setDeltaMovement(Vec3.ZERO);
        p.resetFallDistance();
        p.stopUsingItem();
        if (p.isPassenger()) p.stopRiding();
        if (p.position().distanceToSqr(s.anchor) > 0.0001) {
            correctPosition(p, s);
        }
    }

    private static void correctPosition(ServerPlayer p, State st) {
        p.setDeltaMovement(Vec3.ZERO);
        if (p.connection != null) {
            if (st.correctionCooldown > 0) {
                p.setPos(st.anchor);
                return;
            }
            p.connection.teleport(st.anchor.x, st.anchor.y, st.anchor.z, p.getYRot(), p.getXRot());
            st.correctionCooldown = 5;
        } else {
            p.setPos(st.anchor);
        }
    }

    /** Called after PacketUtils has dispatched the packet to the server thread. */
    public static boolean rejectMovement(ServerPlayer p, double x, double y, double z, float yaw, float pitch) {
        State st = DOWNED.get(p);
        if (st == null) return false;
        double distance = st.anchor.distanceToSqr(x, y, z);
        if (!Double.isFinite(distance) || !Float.isFinite(yaw) || !Float.isFinite(pitch)) return true;
        p.setYRot(yaw);
        p.setXRot(pitch);
        if (distance > 0.0001) correctPosition(p, st);
        return true;
    }

    public static void resyncInventory(ServerPlayer p) {
        if (p.connection != null) p.containerMenu.broadcastFullState();
    }

    private static boolean validRescuer(ServerPlayer rescuer, ServerPlayer patient, Set<ServerPlayer> used) {
        return rescuer != patient && !used.contains(rescuer) &&
            SharedFate.isActive(rescuer) && rescuer.isAlive() && !isDowned(rescuer) &&
            rescuer.level() == patient.level() && rescuer.isShiftKeyDown() &&
            rescuer.distanceToSqr(patient) <= RESCUE_RANGE_SQUARED &&
            rescuer.hasLineOfSight(patient);
    }

    public static void tick(MinecraftServer server) {
        Set<ServerPlayer> used = Collections.newSetFromMap(new IdentityHashMap<>());
        for (ServerPlayer p : new ArrayList<>(DOWNED.keySet())) {
            State st = DOWNED.get(p);
            if (st == null || st.level.getServer() != server) continue;
            if (!SharedFate.isActive(p) || !SharedFate.enabled(server) || p.level() != st.level || p.isRemoved()) {
                // An administrative mode/dimension change or disconnect cannot bypass consequences.
                finish(p);
                continue;
            }
            if (st.correctionCooldown > 0) --st.correctionCooldown;
            freeze(p, st);
            if (--st.remaining <= 0) {
                finish(p);
                continue;
            }
            ServerPlayer chosen = st.rescuer;
            if (chosen == null || !validRescuer(chosen, p, used)) {
                if (chosen != null && chosen.connection != null)
                    chosen.sendSystemMessage(localized(chosen, "shared_fate.revive.interrupted", "Rescue interrupted."), true);
                st.progress = 0;
                chosen = SharedFate.members(server).stream()
                    .filter(x -> validRescuer(x, p, used))
                    .min(Comparator.comparingDouble(p::distanceToSqr))
                    .orElse(null);
                st.rescuer = chosen;
            }
            if (chosen != null) {
                used.add(chosen);
                if (++st.progress >= REVIVE_TICKS) {
                    revive(p, st, chosen);
                    continue;
                }
                if (st.progress % 5 == 1) {
                    String bar = progressBar(st.progress);
                    int seconds = (REVIVE_TICKS - st.progress + 19) / 20;
                    chosen.sendSystemMessage(localized(chosen, "shared_fate.revive.progress", "Reviving %s %s %ss", p.getDisplayName(), bar, seconds), true);
                    p.sendSystemMessage(localized(p, "shared_fate.revive.patient", "%s is reviving you %s %ss", chosen.getDisplayName(), bar, seconds), true);
                }
            } else if (st.remaining % 20 == 0 || st.remaining == WINDOW_TICKS - 1) {
                p.sendSystemMessage(localized(p, "shared_fate.downed.timer", "Downed: %ss remaining. /sharedfate giveup to give up.", (st.remaining + 19) / 20), true);
            }
        }
    }

    private static String progressBar(int ticks) {
        int filled = Math.min(10, Math.max(0, ticks / (REVIVE_TICKS / 10)));
        return "[" + "■".repeat(filled) + "□".repeat(10 - filled) + "]";
    }

    private static void restore(ServerPlayer p, State st) {
        p.setNoGravity(st.oldGravity);
        p.setGlowingTag(st.oldGlow);
        p.setPose(Pose.STANDING);
        p.setDeltaMovement(Vec3.ZERO);
        p.resetFallDistance();
    }

    private static void revive(ServerPlayer p, State st, ServerPlayer rescuer) {
        DOWNED.remove(p);
        SharedFate.data(st.level.getServer()).clearDowned(p.getUUID());
        restore(p, st);
        p.setHealth(Math.min(4.0F, p.getMaxHealth()));
        p.setInvulnerableTime(60);
        p.sendSystemMessage(Component.empty(), true);
        rescuer.sendSystemMessage(Component.empty(), true);
        tellTeam(p, "shared_fate.revive.success", "%s revived %s. Shared inventory preserved.", rescuer.getDisplayName(), p.getDisplayName());
        resyncInventory(p);
    }

    public static boolean finish(ServerPlayer p) {
        State st = DOWNED.remove(p);
        if (st == null) return false;
        SharedFate.data(st.level.getServer()).clearDowned(p.getUUID());
        restore(p, st);
        // Reuse the exact established real-death reset; no duplicate inventory clearing.
        finalDeath(p, st.cause);
        return true;
    }

    private static void finalDeath(ServerPlayer p, DamageSource source) {
        FINALIZING.add(p);
        try {
            p.setHealth(0.0F);
            p.die(source);
        } finally {
            FINALIZING.remove(p);
        }
    }

    public static void onLeave(ServerPlayer p) {
        if (isDowned(p)) finish(p);
    }

    /** Persisted marker is a fail-closed recovery after shutdown/crash. */
    public static void recoverPending(ServerPlayer p) {
        if (!SharedFate.isActive(p) || !p.isAlive() || isDowned(p)) return;
        SharedFateData d = SharedFate.data(p.level().getServer());
        SharedFateData.DownedMarker marker = d.pending(p.getUUID());
        if (marker == null) return;
        d.clearDowned(p.getUUID());
        p.setGlowingTag(marker.glow());
        p.setNoGravity(marker.noGravity());
        p.setPose(Pose.STANDING);
        finalDeath(p, p.damageSources().genericKill());
    }

    public static boolean hasDowned(MinecraftServer s) {
        return DOWNED.keySet().stream().anyMatch(p -> p.level().getServer() == s);
    }

    public static void stopping(MinecraftServer server) {
        // Do not leave persistent glow/no-gravity flags enabled after clean shutdown.
        // The outstanding marker is saved and will finalize death if the player rejoins.
        for (ServerPlayer p : new ArrayList<>(DOWNED.keySet())) {
            State st = DOWNED.get(p);
            if (st != null && st.level.getServer() == server) {
                DOWNED.remove(p);
                restore(p, st);
            }
        }
    }

    static Component localized(ServerPlayer p, String key, String english, Object... args) {
        String fallback = english;
        if (p != null && p.clientInformation().language().toLowerCase(Locale.ROOT).startsWith("zh")) {
            fallback = switch (key) {
            case "shared_fate.downed" -> "%s 倒地了！60秒内靠近并持续潜行5秒可救援。";
            case "shared_fate.revive.interrupted" -> "救援中断，读条重置。";
            case "shared_fate.revive.progress" -> "正在救援 %s %s 剩余%s秒";
            case "shared_fate.revive.patient" -> "%s 正在救援你 %s 剩余%s秒";
            case "shared_fate.downed.timer" -> "倒地：剩余%s秒。输入 /sharedfate giveup 放弃救援。";
            case "shared_fate.revive.success" -> "%s 救起了 %s，共享背包完整保留。";
            case "shared_fate.team_wipe" -> "队伍团灭！所有倒地成员立即死亡。";
            case "shared_fate.not_downed" -> "你当前没有倒地。";
                default -> english;
            };
        }
        return Component.translatableWithFallback(key, fallback, args);
    }

    private static void tellTeam(ServerPlayer p, String key, String english, Object... args) {
        for (ServerPlayer member : SharedFate.members(p.level().getServer())) {
            member.sendSystemMessage(localized(member, key, english, args));
        }
    }
}
