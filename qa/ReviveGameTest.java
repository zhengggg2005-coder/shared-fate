package com.sharedfate;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.UUID;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

public final class ReviveGameTest {
    private static final class TrackingPlayer extends ServerPlayer {
        int resetMessages;
        TrackingPlayer(MinecraftServer server, ServerLevel level, GameProfile profile, ClientInformation info) {
            super(server, level, profile, info);
        }
        @Override public void sendSystemMessage(Component message) {
            if (message.getString().contains("清空")) resetMessages++;
            super.sendSystemMessage(message);
        }
    }

    private TrackingPlayer survivalPlayer(GameTestHelper h, String name) {
        var profile = new GameProfile(UUID.randomUUID(), name);
        var cookie = CommonListenerCookie.createInitial(profile, false);
        var server = h.getLevel().getServer();
        TrackingPlayer p = new TrackingPlayer(server, h.getLevel(), profile, cookie.clientInformation());
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        server.getPlayerList().placeNewPlayer(connection, p, cookie);
        p.setGameMode(GameType.SURVIVAL);
        return p;
    }
    @GameTest(maxTicks = 60)
    public void rescueAndRealDeath(GameTestHelper h) {
        ServerPlayer a = survivalPlayer(h, "ReviveTestA");
        ServerPlayer b = survivalPlayer(h, "ReviveTestB");
        ServerPlayer c = survivalPlayer(h, "ReviveTestC");
        MinecraftServer s = h.getLevel().getServer();
        a.setGameMode(GameType.SURVIVAL);
        b.setGameMode(GameType.SURVIVAL);
        Vec3 anchor = h.absoluteVec(new Vec3(1.5, 2, 1.5));
        Vec3 near = anchor.add(1, 0, 0);
        a.teleportTo(anchor.x, anchor.y, anchor.z);
        b.teleportTo(near.x, near.y, near.z);
        a.getInventory().clearContent();
        b.getInventory().clearContent();
        c.getInventory().clearContent();
        h.assertTrue(SharedFate.enable(s), "enable succeeds with empty backpacks");
        h.assertTrue(SharedFate.isActive(a) && SharedFate.isActive(b), "both players share");
        a.getInventory().setItem(0, new ItemStack(Items.DIAMOND, 12));
        a.connection.handleAcceptPlayerLoad(new net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket());
        b.connection.handleAcceptPlayerLoad(new net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket());
        c.connection.handleAcceptPlayerLoad(new net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket());
        a.setHealth(1f);
        a.setInvulnerableTime(0);
        h.assertTrue(a.hurtServer(h.getLevel(), a.damageSources().generic(), 10f), "real damage enters server death path");
        h.assertTrue(DownedPlayers.isDowned(a), "lethal damage intercepted before real death");
        h.assertTrue(a.isAlive() && a.getHealth() == 1f, "downed is alive at one health");
        h.assertTrue(a.getPose() == Pose.SWIMMING && a.hasGlowingTag(), "crawl and glow");
        h.assertTrue(b.getInventory().getItem(0).getCount() == 12, "no initial wipe");
        h.assertTrue(!a.hurtServer(h.getLevel(), a.damageSources().generic(), 100f), "no further damage while downed");
        h.assertTrue(SharedFate.data(s).pending(a.getUUID()) != null, "crash recovery marker stored");
        h.assertTrue(!SharedFate.disable(s), "cannot disable during rescue");
        h.assertTrue(DownedPlayers.rejectMovement(a, anchor.x + 8, anchor.y, anchor.z, 0f, 0f), "downed movement packet rejected");
        h.assertTrue(a.position().distanceToSqr(anchor) < 0.01, "downed anchor remains fixed");

        // Wrong distance and released crouch cannot accumulate progress.
        b.teleportTo(anchor.x + 10, anchor.y, anchor.z);
        b.setShiftKeyDown(true);
        for (int i=0; i<110; i++) DownedPlayers.tick(s);
        h.assertTrue(DownedPlayers.isDowned(a), "distant crouch does not revive");
        b.teleportTo(near.x, near.y, near.z);
        h.assertTrue(b.hasLineOfSight(a), "test players have clear line of sight");
        for (int i=0; i<40; i++) DownedPlayers.tick(s);
        b.setShiftKeyDown(false);
        DownedPlayers.tick(s);
        b.setShiftKeyDown(true);
        for (int i=0; i<99; i++) DownedPlayers.tick(s);
        h.assertTrue(DownedPlayers.isDowned(a), "interruption resets read bar");
        DownedPlayers.tick(s);
        h.assertTrue(!DownedPlayers.isDowned(a) && a.isAlive(), "100 consecutive ticks revive");
        h.assertTrue(a.getHealth() == 4f && !a.hasGlowingTag(), "revived health and glow restored");
        h.assertTrue(b.getInventory().getItem(0).getCount() == 12, "revive preserves shared inventory");
        h.assertTrue(SharedFate.data(s).pending(a.getUUID()) == null, "recovery marker cleared");

        // A voluntary abandonment is a real death and only now clears all shared items.
        b.setShiftKeyDown(false);
        a.setHealth(0f);
        a.die(a.damageSources().generic());
        h.assertTrue(DownedPlayers.isDowned(a), "second lethal event downed again");
        h.assertTrue(DownedPlayers.finish(a), "giveup succeeds");
        h.assertTrue(!DownedPlayers.isDowned(a) && !a.isAlive(), "real death after giveup");
        h.assertTrue(b.isAlive() && b.getInventory().getItem(0).isEmpty(), "teammate alive and inventory cleared");
        b.getInventory().setItem(0, new ItemStack(Items.COBBLESTONE, 7));
        a.die(a.damageSources().generic());
        h.assertTrue(b.getInventory().getItem(0).getCount() == 7, "duplicate death does not wipe twice");

        b.setHealth(0f);
        b.die(b.damageSources().generic());
        for (int i=0; i<1199; i++) DownedPlayers.tick(s);
        h.assertTrue(DownedPlayers.isDowned(b) && b.getInventory().getItem(0).getCount() == 7, "alive until 1200th tick");
        DownedPlayers.tick(s);
        h.assertTrue(!DownedPlayers.isDowned(b) && !b.isAlive(), "deadline finalizes death");
        h.assertTrue(b.getInventory().getItem(0).isEmpty(), "deadline clears inventory");
        h.assertTrue(SharedFate.isActive(c) && c.isAlive(), "standing third teammate remains active");
        c.getInventory().setItem(0, new ItemStack(Items.IRON_INGOT, 2));
        c.setHealth(0f);
        c.die(c.damageSources().genericKill());
        h.assertTrue(!DownedPlayers.isDowned(c) && !c.isAlive(), "admin kill is an immediate real death");
        h.assertTrue(c.getInventory().getItem(0).isEmpty(), "admin kill wipes shared inventory");
        // Three active players and one nonparticipant: last ordinary lethal hit triggers
        // all three actual deaths immediately, with no tick/timeout required.
        TrackingPlayer d = survivalPlayer(h, "WipeTestD");
        TrackingPlayer e = survivalPlayer(h, "WipeTestE");
        TrackingPlayer f = survivalPlayer(h, "WipeTestF");
        TrackingPlayer outsider = survivalPlayer(h, "WipeOutside");
        outsider.setGameMode(GameType.CREATIVE);
        outsider.getInventory().setItem(0, new ItemStack(Items.GOLD_INGOT, 11));
        outsider.setGameMode(GameType.SURVIVAL);
        h.assertTrue(!SharedFate.isActive(outsider) && outsider.isAlive(), "private inventory player not participating");
        for (ServerPlayer member : java.util.List.of(d,e,f,outsider)) {
            member.connection.handleAcceptPlayerLoad(new net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket());
            member.teleportTo(anchor.x, anchor.y, anchor.z);
        }
        d.getInventory().setItem(0, new ItemStack(Items.DIAMOND, 13));
        for (ServerPlayer member : java.util.List.of(d,e)) {
            member.setHealth(1f);
            member.setInvulnerableTime(0);
            h.assertTrue(member.hurtServer(h.getLevel(), member.damageSources().generic(), 10f), "ordinary lethal hit");
            h.assertTrue(member.isAlive() && DownedPlayers.isDowned(member), "first two await rescue");
            h.assertTrue(f.getInventory().getItem(0).getCount() == 13, "no early wipe with standing teammate");
        }
        h.assertTrue(d.resetMessages == 0 && e.resetMessages == 0 && f.resetMessages == 0, "no reset until last down");
        f.setHealth(1f);
        f.setInvulnerableTime(0);
        h.assertTrue(f.hurtServer(h.getLevel(), f.damageSources().generic(), 10f), "last ordinary lethal hit");
        for (ServerPlayer member : java.util.List.of(d,e,f)) {
            h.assertTrue(!member.isAlive() && !DownedPlayers.isDowned(member), "all instantly dead, not downed");
            h.assertTrue(!member.hasGlowingTag() && !member.isNoGravity(), "temporary glow/gravity restored");
            h.assertTrue(SharedFate.data(s).pending(member.getUUID()) == null, "no pending marker after wipe");
            h.assertTrue(member.getInventory().getItem(0).isEmpty(), "shared backpack cleared");
        }
        h.assertTrue(d.resetMessages == 1 && e.resetMessages == 1 && f.resetMessages == 1, "shared reset emitted exactly once");
        h.assertTrue(outsider.isAlive() && outsider.getInventory().getItem(0).getCount() == 11 && outsider.resetMessages == 0,
            "nonparticipant alive with personal items");
        TrackingPlayer g = survivalPlayer(h, "WipeTestG");
        g.connection.handleAcceptPlayerLoad(new net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket());
        g.getInventory().setItem(0, new ItemStack(Items.EMERALD, 3));
        for (ServerPlayer member : java.util.List.of(d,e,f)) member.die(member.damageSources().generic());
        h.assertTrue(g.getInventory().getItem(0).getCount() == 3, "duplicate old deaths do not reset new pool");
        g.setHealth(1f);
        g.setInvulnerableTime(0);
        h.assertTrue(g.hurtServer(h.getLevel(), g.damageSources().generic(), 10f), "last solo lethal hit");
        h.assertTrue(!g.isAlive() && !DownedPlayers.isDowned(g) && g.getInventory().getItem(0).isEmpty(),
            "solo cannot be rescued; immediate death, nonparticipant cannot count as rescuer");
        System.out.println("WIPE_QA_PASS: three live members, two downed with loot intact; last lethal hit instantly kills all; one reset; flags/markers restored; nonparticipant untouched; duplicate death safe; solo immediate");
        System.out.println("REVIVE_QA_PASS: checks including downed pose, glow, damage protection, distance, interruption, revive, giveup, timeout, no double wipe");
        h.succeed();
    }
}
