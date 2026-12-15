package dev.leeeunseok.particlebudget;

import com.comphenix.protocol.PacketType;
import com.comphenix.protocol.events.PacketAdapter;
import com.comphenix.protocol.events.PacketContainer;
import com.comphenix.protocol.events.PacketEvent;

/** 나가는 파티클 패킷을 받는 사람마다 거른다. 메인 스레드가 아닌 곳에서 불릴 수 있어 Bukkit 위치를 직접 읽지 않는다. */
final class ParticleFilter extends PacketAdapter {
    private final ParticleBudgetPlugin budget;

    ParticleFilter(ParticleBudgetPlugin plugin) {
        super(plugin, PacketType.Play.Server.WORLD_PARTICLES);
        this.budget = plugin;
    }

    @Override
    public void onPacketSending(PacketEvent e) {
        if (e.isCancelled() || e.isPlayerTemporary()) return;
        PacketContainer p = e.getPacket();
        float x = p.getFloat().read(0), y = p.getFloat().read(1), z = p.getFloat().read(2);
        int count = p.getIntegers().read(0);
        if (!budget.rules().allow(budget.viewer(e.getPlayer()), window(), x, y, z, count)) e.setCancelled(true);
    }

    /**
     * 예산 칸은 서버 틱이 아니라 실제 시간 50ms 로 나눈다.
     * 렉이 풀릴 때 서버가 밀린 틱을 몰아서 돌면 틱 기준 예산도 그만큼 더 차기 때문이다.
     */
    private static int window() {
        return (int) (System.nanoTime() / 50_000_000L);
    }
}
