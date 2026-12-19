package fr.dailychaos;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class DailyChaos implements ModInitializer {
    public static final String MOD_ID = "dailychaos";
    private static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    private static final List<String> CHALLENGES = List.of(
        "Exploration : trouve une structure que tu n'as encore jamais visitée.",
        "Construction : crée un refuge avec au moins trois pièces.",
        "Récolte : rassemble 32 blocs d'un matériau de ton choix.",
        "Village : échange avec trois villageois différents.",
        "Spéléologie : explore une nouvelle grotte et rapporte un trésor.",
        "Jardinier : plante cinq cultures différentes près de ta base.",
        "Cartographe : explore une zone inconnue.",
        "Architecte : construis un pont entre deux endroits.",
        "Collectionneur : obtiens un objet que tu n'avais jamais ramassé.",
        "Expédition : passe la journée loin de ta base et reviens avec tes trouvailles.",
        "Survie : passe une journée entière sans dormir.",
        "Nettoyage : récupère un stack de blocs naturels.",
        "Cuisine : prépare cinq plats différents.",
        "Chasseur de trésor : trouve un coffre dans une structure.",
        "Déco : améliore ta base avec un nouvel espace."
    );

    private static final List<String> WEEKLY_CHALLENGES = List.of(
        "Semaine de l'explorateur : découvre trois structures différentes.",
        "Semaine du bâtisseur : construis une salle des trophées.",
        "Semaine du collectionneur : rassemble cinq objets rares.",
        "Semaine du fermier : crée une ferme avec quatre cultures.",
        "Semaine de l'aventurier : explore un biome que tu ne connais pas."
    );

    private static final List<String> RANDOM_EVENTS = List.of(
        "Météo de chance ! La prochaine trouvaille sera peut-être incroyable.",
        "Le marchand fantôme est passé : voici un petit cadeau.",
        "Ruée vers l'or ! Un bonus t'attend.",
        "Défi surprise : pars explorer pendant les cinq prochaines minutes !",
        "Jour de fête : toute l'équipe reçoit une récompense."
    );

    private final Map<UUID, Long> lastAnnouncedDay = new ConcurrentHashMap<>();
    private final Map<UUID, Long> completedDay = new ConcurrentHashMap<>();
    private long serverTicks;
    private long nextEventTick = 12000L;

    @Override
    public void onInitialize() {
        LOGGER.info("DailyChaos est prêt : défis, surprises et récompenses !");
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
            dispatcher.register(Commands.literal("dailychaos")
                .executes(context -> {
                    showStatus(context.getSource().getPlayerOrException());
                    return 1;
                })
                .then(Commands.literal("defi").executes(context -> {
                    showStatus(context.getSource().getPlayerOrException());
                    return 1;
                }))
                .then(Commands.literal("complete").executes(context -> {
                    completeChallenge(context.getSource().getPlayerOrException());
                    return 1;
                }))
                .then(Commands.literal("event").executes(context -> {
                    triggerPersonalEvent(context.getSource().getPlayerOrException());
                    return 1;
                }))
                .then(Commands.literal("help").executes(context -> {
                    ServerPlayer player = context.getSource().getPlayerOrException();
                    player.sendSystemMessage(Component.literal("§6§lDailyChaos - Commandes"));
                    player.sendSystemMessage(Component.literal("§e/dailychaos §7- voir le défi du jour"));
                    player.sendSystemMessage(Component.literal("§e/dailychaos complete §7- valider ton défi et recevoir une récompense"));
                    player.sendSystemMessage(Component.literal("§e/dailychaos event §7- déclencher une surprise"));
                    return 1;
                }))
            )
        );
        ServerTickEvents.END_SERVER_TICK.register(this::onServerTick);
    }

    private void onServerTick(MinecraftServer server) {
        serverTicks++;
        long day = Math.floorDiv(server.overworld().getDayTime(), 24000L);

        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            Long previousDay = lastAnnouncedDay.get(player.getUUID());
            if (previousDay == null || previousDay.longValue() != day) {
                lastAnnouncedDay.put(player.getUUID(), day);
                announceChallenge(player, day);
            }
        }

        if (serverTicks >= nextEventTick && !server.getPlayerList().getPlayers().isEmpty()) {
            nextEventTick = serverTicks + 12000L + (long) (Math.random() * 12000L);
            String event = RANDOM_EVENTS.get((int) (Math.random() * RANDOM_EVENTS.size()));
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                player.sendSystemMessage(Component.literal("§d§l[DailyChaos] SURPRISE ! §r§d" + event));
            }
        }
    }

    private void announceChallenge(ServerPlayer player, long day) {
        int index = Math.floorMod(Long.hashCode(day * 31L + player.getUUID().hashCode()), CHALLENGES.size());
        player.sendSystemMessage(Component.literal("§6§l[DailyChaos] §eDéfi du jour " + (day + 1) + " !"));
        player.sendSystemMessage(Component.literal("§f" + CHALLENGES.get(index)));
        player.sendSystemMessage(Component.literal("§7Tape /dailychaos pour revoir ton défi."));
        if (Math.floorMod(day, 7L) == 6L) {
            int weekly = Math.floorMod(Long.hashCode(day / 7L + player.getUUID().hashCode()), WEEKLY_CHALLENGES.size());
            player.sendSystemMessage(Component.literal("§d§l[Défi spécial de la semaine] §f" + WEEKLY_CHALLENGES.get(weekly)));
        }
    }

    private void showStatus(ServerPlayer player) {
        long day = Math.floorDiv(player.level().getDayTime(), 24000L);
        int index = Math.floorMod(Long.hashCode(day * 31L + player.getUUID().hashCode()), CHALLENGES.size());
        player.sendSystemMessage(Component.literal("§6§l===== DAILYCHAOS ====="));
        player.sendSystemMessage(Component.literal("§eDéfi du jour : §f" + CHALLENGES.get(index)));
        if (completedDay.getOrDefault(player.getUUID(), Long.MIN_VALUE) == day) {
            player.sendSystemMessage(Component.literal("§aDéfi déjà validé aujourd'hui !"));
        } else {
            player.sendSystemMessage(Component.literal("§7Quand tu as terminé : §e/dailychaos complete"));
        }
        player.sendSystemMessage(Component.literal("§7Commandes : §e/dailychaos help"));
        if (Math.floorMod(day, 7L) == 6L) {
            int weekly = Math.floorMod(Long.hashCode(day / 7L + player.getUUID().hashCode()), WEEKLY_CHALLENGES.size());
            player.sendSystemMessage(Component.literal("§dDéfi hebdomadaire : §f" + WEEKLY_CHALLENGES.get(weekly)));
        }
    }

    private void completeChallenge(ServerPlayer player) {
        long day = Math.floorDiv(player.level().getDayTime(), 24000L);
        if (completedDay.getOrDefault(player.getUUID(), Long.MIN_VALUE) == day) {
            player.sendSystemMessage(Component.literal("§cTu as déjà récupéré ta récompense aujourd'hui."));
            return;
        }
        completedDay.put(player.getUUID(), day);
        player.addItem(new ItemStack(Items.EMERALD, 3));
        player.sendSystemMessage(Component.literal("§a§lDéfi validé ! §f+3 émeraudes. Bien joué !"));
        if (Math.floorMod(day, 7L) == 6L) {
            player.addItem(new ItemStack(Items.DIAMOND, 1));
            player.sendSystemMessage(Component.literal("§dBonus hebdomadaire : §b+1 diamant !"));
        }
    }

    private void triggerPersonalEvent(ServerPlayer player) {
        int index = (int) (Math.random() * RANDOM_EVENTS.size());
        player.sendSystemMessage(Component.literal("§d§l[DailyChaos] §f" + RANDOM_EVENTS.get(index)));
        player.addItem(new ItemStack(Items.GOLD_INGOT, 1));
        player.sendSystemMessage(Component.literal("§6Petit cadeau : +1 lingot d'or !"));
    }
}
