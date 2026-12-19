package fr.dailychaos;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class DailyChaos implements ModInitializer {
    public static final String MOD_ID = "dailychaos";
    private static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    private static final List<String> CHALLENGES = List.of(
        "Exploration : trouve une structure que tu n'as encore jamais visitée.",
        "Construction : crée un petit refuge avec au moins trois pièces.",
        "Récolte : rassemble 32 blocs d'un matériau de ton choix.",
        "Village : échange avec trois villageois différents.",
        "Spéléologie : découvre une nouvelle grotte et rapporte un trésor.",
        "Jardinier : plante cinq cultures différentes près de ta base.",
        "Cartographe : explore une zone inconnue et complète une partie de ta carte.",
        "Architecte : construis un pont qui relie deux endroits.",
        "Collectionneur : trouve un objet que tu n'avais encore jamais obtenu.",
        "Expédition : passe la journée loin de ta base et reviens avec tes trouvailles."
    );

    private final Map<UUID, Long> lastAnnouncedDay = new ConcurrentHashMap<>();

    @Override
    public void onInitialize() {
        LOGGER.info("DailyChaos se prépare : un nouveau défi chaque jour !");
        ServerTickEvents.END_SERVER_TICK.register(this::onServerTick);
    }

    private void onServerTick(MinecraftServer server) {
        long day = server.overworld().getDayTime() / 24000L;

        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            Long previousDay = lastAnnouncedDay.get(player.getUUID());
            if (previousDay == null || previousDay != day) {
                lastAnnouncedDay.put(player.getUUID(), day);
                announceChallenge(player, day);
            }
        }
    }

    private void announceChallenge(ServerPlayer player, long day) {
        int index = Math.floorMod(Long.hashCode(day * 31L + player.getUUID().hashCode()), CHALLENGES.size());
        player.sendSystemMessage(Component.literal("§6§l[DailyChaos] §eDéfi du jour " + (day + 1) + " !"));
        player.sendSystemMessage(Component.literal("§f" + CHALLENGES.get(index)));
        player.sendSystemMessage(Component.literal("§7Bonne chance ! Le prochain défi arrivera au prochain jour Minecraft."));
    }
}
