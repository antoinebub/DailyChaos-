package fr.dailychaos;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.ItemEvents;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import com.mojang.brigadier.arguments.StringArgumentType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class DailyChaos implements ModInitializer {
    public static final String MOD_ID = "dailychaos";
    private static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    private record Quest(String title, String objective, String reward) {}
    private static final List<Quest> QUESTS = List.of(
        new Quest("Le cartographe fou", "Explore un biome que tu n'as jamais visité.", "Boussole des failles"),
        new Quest("La maison impossible", "Construis une pièce secrète avec une entrée cachée.", "Graine de poche"),
        new Quest("Le collectionneur", "Trouve trois objets provenant de structures différentes.", "Prisme de chance"),
        new Quest("Le facteur dimensionnel", "Rapporte un souvenir du Nether ou de l'End.", "Pli spatial"),
        new Quest("Le jardin suspendu", "Fais pousser quatre cultures différentes.", "Graine de poche"),
        new Quest("La chasse aux couleurs", "Rassemble cinq blocs de couleurs différentes.", "Prisme de chance"),
        new Quest("Le grand saut", "Atteins un sommet et construis-y un petit refuge.", "Boussole des failles"),
        new Quest("L'archiviste", "Lis et conserve un livre trouvé ou écrit par toi.", "Prisme de chance"),
        new Quest("Le labyrinthe", "Crée un mini-labyrinthe et trouve sa sortie.", "Graine de poche"),
        new Quest("Le voyageur", "Visite trois villages différents.", "Pli spatial"),
        new Quest("La nuit étrange", "Passe une nuit loin de ton abri habituel.", "Boussole des failles"),
        new Quest("Le musée", "Expose cinq objets dans une salle dédiée.", "Prisme de chance")
    );
    private static final List<String> WEEKLY = List.of(
        "Construis une base secondaire dans un biome éloigné.",
        "Visite trois structures différentes et rapporte un souvenir de chacune.",
        "Crée une salle des trophées avec sept objets exposés.",
        "Relie deux lieux éloignés par un chemin original."
    );
    private static final List<String> EVENTS = List.of(
        "Pluie d'étoiles : des particules scintillantes entourent tout le monde !",
        "Gravité lunaire : petit saut boosté pendant quelques secondes.",
        "Visite du marchand farfelu : une relique bonus est offerte.",
        "Brouillard mystérieux : une nouvelle quête bonus apparaît !",
        "Jour de chance : chaque joueur reçoit un Prisme de chance."
    );

    private final Map<UUID, Long> lastAnnouncedDay = new ConcurrentHashMap<>();
    private final Map<UUID, Long> completedDay = new ConcurrentHashMap<>();
    private final Map<UUID, Integer> storyStep = new ConcurrentHashMap<>();
    private long serverTicks;
    private long nextEventTick = 12000L;

    @Override
    public void onInitialize() {
        Relics.initialize();
        LOGGER.info("DailyChaos : reliques, quêtes et anomalies activées !");
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
            dispatcher.register(Commands.literal("dailychaos")
                .executes(context -> { showStatus(context.getSource().getPlayerOrException()); return 1; })
                .then(Commands.literal("quete").executes(context -> { showQuest(context.getSource().getPlayerOrException()); return 1; }))
                .then(Commands.literal("complete").executes(context -> { completeQuest(context.getSource().getPlayerOrException()); return 1; }))
                .then(Commands.literal("event").executes(context -> { triggerEvent(context.getSource().getPlayerOrException()); return 1; }))
                .then(Commands.literal("help").executes(context -> {
                    ServerPlayer p = context.getSource().getPlayerOrException();
                    p.sendSystemMessage(Component.literal("§6§lDailyChaos - Guide"));
                    p.sendSystemMessage(Component.literal("§e/dailychaos §7- tableau de bord"));
                    p.sendSystemMessage(Component.literal("§e/dailychaos quete §7- quête du jour"));
                    p.sendSystemMessage(Component.literal("§e/dailychaos complete §7- valider la quête (sur l'honneur)"));
                    p.sendSystemMessage(Component.literal("§e/dailychaos event §7- tester un événement"));
                    return 1;
                }))
            )
        );
        ItemEvents.USE.register((level, player, hand) -> {
            ItemStack held = player.getItemInHand(hand);
            if (!isRelic(held)) return null;
            if (level.isClientSide()) return InteractionResult.SUCCESS;
            if (player instanceof ServerPlayer serverPlayer) useRelic(serverPlayer, held);
            return InteractionResult.SUCCESS;
        });
        ServerTickEvents.END_SERVER_TICK.register(this::onServerTick);
    }

    private void onServerTick(MinecraftServer server) {
        serverTicks++;
        long day = serverTicks / 24000L;
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            Long previous = lastAnnouncedDay.get(player.getUUID());
            if (previous == null || previous.longValue() != day) {
                lastAnnouncedDay.put(player.getUUID(), day);
                announceQuest(player, day);
            }
        }
        if (serverTicks >= nextEventTick && !server.getPlayerList().getPlayers().isEmpty()) {
            nextEventTick = serverTicks + 9000L + (long)(Math.random() * 15000L);
            String event = EVENTS.get((int)(Math.random() * EVENTS.size()));
            for (ServerPlayer p : server.getPlayerList().getPlayers()) {
                p.sendSystemMessage(Component.literal("§d§l[ANOMALIE DAILYCHAOS] §f" + event));
                if (event.startsWith("Visite du marchand")) giveRelic(p, "Prisme de chance");
                if (event.startsWith("Jour de chance")) giveRelic(p, "Prisme de chance");
                if (event.startsWith("Gravité")) run(p, "effect give @s minecraft:jump_boost 12 2 true");
            }
        }
    }

    private int questIndex(ServerPlayer p, long day) {
        return Math.floorMod(Long.hashCode(day * 31L + p.getUUID().hashCode()), QUESTS.size());
    }

    private void announceQuest(ServerPlayer p, long day) {
        Quest q = QUESTS.get(questIndex(p, day));
        p.sendSystemMessage(Component.literal("§6§l[DAILYCHAOS] §eNouvelle quête : " + q.title()));
        p.sendSystemMessage(Component.literal("§f" + q.objective()));
        p.sendSystemMessage(Component.literal("§7Récompense possible : §d" + q.reward()));
        p.sendSystemMessage(Component.literal("§7Tape §e/dailychaos quete §7pour le journal."));
        if (Math.floorMod(day, 7L) == 6L) {
            String special = WEEKLY.get(Math.floorMod((int)(day / 7L), WEEKLY.size()));
            p.sendSystemMessage(Component.literal("§d§lQUÊTE ÉPIQUE DE LA SEMAINE : §f" + special));
        }
    }

    private void showStatus(ServerPlayer p) {
        p.sendSystemMessage(Component.literal("§5§l✦ DAILYCHAOS ✦"));
        p.sendSystemMessage(Component.literal("§fProgression de l'histoire : §eChapitre " + (storyStep.getOrDefault(p.getUUID(), 0) + 1) + "/5"));
        p.sendSystemMessage(Component.literal("§7Utilise /dailychaos quete pour ton objectif."));
        p.sendSystemMessage(Component.literal("§7Reliques : tiens-en une en main et fais clic droit pour l’activer."));
    }

    private void showQuest(ServerPlayer p) {
        long day = serverTicks / 24000L;
        Quest q = QUESTS.get(questIndex(p, day));
        p.sendSystemMessage(Component.literal("§6§l===== JOURNAL DE QUÊTES ====="));
        p.sendSystemMessage(Component.literal("§e" + q.title()));
        p.sendSystemMessage(Component.literal("§fObjectif : " + q.objective()));
        p.sendSystemMessage(Component.literal("§dRécompense : " + q.reward()));
        if (completedDay.getOrDefault(p.getUUID(), Long.MIN_VALUE) == day) {
            p.sendSystemMessage(Component.literal("§aQuête terminée aujourd'hui."));
        } else {
            p.sendSystemMessage(Component.literal("§7Une fois l'objectif accompli : §e/dailychaos complete"));
        }
        int chapter = storyStep.getOrDefault(p.getUUID(), 0);
        p.sendSystemMessage(Component.literal("§5Histoire : " + chapter + "/5 chapitres terminés."));
        if (Math.floorMod(day, 7L) == 6L) {
            p.sendSystemMessage(Component.literal("§dÉpique hebdo : " + WEEKLY.get(Math.floorMod((int)(day / 7L), WEEKLY.size()))));
        }
    }

    private void completeQuest(ServerPlayer p) {
        long day = Math.floorDiv(p.level().getDayTime(), 24000L);
        if (completedDay.getOrDefault(p.getUUID(), Long.MIN_VALUE) == day) {
            p.sendSystemMessage(Component.literal("§cTu as déjà terminé la quête du jour."));
            return;
        }
        completedDay.put(p.getUUID(), day);
        Quest q = QUESTS.get(questIndex(p, day));
        giveRelic(p, q.reward());
        int step = storyStep.getOrDefault(p.getUUID(), 0) + 1;
        if (step >= 5) {
            storyStep.put(p.getUUID(), 0);
            p.sendSystemMessage(Component.literal("§d§lCHAPITRE TERMINÉ ! §fTu as percé un mystère de DailyChaos."));
            giveRelic(p, "Cœur du Phénix");
        } else {
            storyStep.put(p.getUUID(), step);
            p.sendSystemMessage(Component.literal("§aQuête terminée ! §fProgression histoire : " + step + "/5."));
        }
        if (Math.floorMod(day, 7L) == 6L) {
            giveRelic(p, "Cube instable");
            p.sendSystemMessage(Component.literal("§dRécompense épique hebdomadaire débloquée !"));
        }
    }

    private void giveRelic(ServerPlayer p, String name) {
        ItemStack stack = switch (name) {
            case "Boussole des failles" -> new ItemStack(Relics.RIFT_COMPASS);
            case "Graine de poche" -> new ItemStack(Relics.POCKET_SEED);
            case "Pli spatial" -> new ItemStack(Relics.SPATIAL_FOLD);
            case "Cœur du Phénix" -> new ItemStack(Relics.PHOENIX_HEART);
            case "Cube instable" -> new ItemStack(Relics.UNSTABLE_CUBE);
            default -> new ItemStack(Relics.LUCK_PRISM);
        };
        p.getInventory().add(stack);
        p.sendSystemMessage(Component.literal("§d✦ Relique obtenue : §f" + name));
    }

    private boolean isRelic(ItemStack stack) {
        return stack.is(Relics.RIFT_COMPASS)
            || stack.is(Relics.POCKET_SEED)
            || stack.is(Relics.SPATIAL_FOLD)
            || stack.is(Relics.PHOENIX_HEART)
            || stack.is(Relics.UNSTABLE_CUBE)
            || stack.is(Relics.LUCK_PRISM);
    }

    private void useRelic(ServerPlayer p, ItemStack held) {
        if (p.getCooldowns().isOnCooldown(held)) {
            p.sendSystemMessage(Component.literal("§cCette relique recharge encore !"));
            return;
        }

        int cooldown;
        if (held.is(Relics.RIFT_COMPASS)) {
            cooldown = 200; // 10 secondes
            run(p, "effect give @s minecraft:speed 18 2 true");
            run(p, "effect give @s minecraft:night_vision 18 0 true");
            p.sendSystemMessage(Component.literal("§bLa Boussole des failles révèle le chemin ! §7(Recharge : 10 s)"));
        } else if (held.is(Relics.POCKET_SEED)) {
            cooldown = 240; // 12 secondes
            run(p, "effect give @s minecraft:slow_falling 20 0 true");
            run(p, "effect give @s minecraft:jump_boost 20 3 true");
            p.sendSystemMessage(Component.literal("§aLa Graine de poche te donne une impulsion aérienne ! §7(Recharge : 12 s)"));
        } else if (held.is(Relics.SPATIAL_FOLD)) {
            cooldown = 360; // 18 secondes
            run(p, "tp @s ^ ^ ^8");
            run(p, "particle minecraft:portal ~ ~1 ~ 0.7 0.8 0.7 0.05 35 force");
            p.sendSystemMessage(Component.literal("§5L'espace se plie autour de toi ! §7(Recharge : 18 s)"));
        } else if (held.is(Relics.PHOENIX_HEART)) {
            cooldown = 600; // 30 secondes
            run(p, "effect give @s minecraft:regeneration 12 2 true");
            run(p, "effect give @s minecraft:fire_resistance 30 0 true");
            p.sendSystemMessage(Component.literal("§6Le Cœur du Phénix te protège dans les flammes ! §7(Recharge : 30 s)"));
        } else if (held.is(Relics.UNSTABLE_CUBE)) {
            cooldown = 160; // 8 secondes
            int roll = (int)(Math.random() * 3);
            if (roll == 0) run(p, "effect give @s minecraft:levitation 3 1 true");
            if (roll == 1) run(p, "effect give @s minecraft:glowing 20 0 true");
            if (roll == 2) run(p, "effect give @s minecraft:slow_falling 15 0 true");
            p.sendSystemMessage(Component.literal("§dLe Cube instable libère une anomalie aléatoire ! §7(Recharge : 8 s)"));
        } else if (held.is(Relics.LUCK_PRISM)) {
            cooldown = 300; // 15 secondes
            run(p, "effect give @s minecraft:luck 30 2 true");
            run(p, "particle minecraft:happy_villager ~ ~1 ~ 0.6 0.8 0.6 0.1 25 force");
            p.sendSystemMessage(Component.literal("§eLe Prisme de chance scintille ! §7(Recharge : 15 s)"));
        } else {
            return;
        }
        p.getCooldowns().addCooldown(held, cooldown);
    }

    private void triggerEvent(ServerPlayer p) {
        String event = EVENTS.get((int)(Math.random() * EVENTS.size()));
        p.sendSystemMessage(Component.literal("§d§l[ANOMALIE] §f" + event));
        if (event.startsWith("Visite du marchand") || event.startsWith("Jour de chance")) giveRelic(p, "Prisme de chance");
        else if (event.startsWith("Gravité")) run(p, "effect give @s minecraft:jump_boost 12 2 true");
        else run(p, "particle minecraft:happy_villager ~ ~1 ~ 1 1 1 0.1 45 force");
    }

    private void run(ServerPlayer p, String command) {
        ((ServerLevel) p.level()).getServer().getCommands().performPrefixedCommand(p.createCommandSourceStack(), command);
    }
}
