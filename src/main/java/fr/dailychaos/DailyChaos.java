package fr.dailychaos;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.Set;
import java.util.HashSet;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import java.util.concurrent.ConcurrentHashMap;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.ItemEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.world.entity.Mob;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.world.InteractionResult;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.Blocks;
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
        new Quest("Le musée", "Expose cinq objets dans une salle dédiée.", "Prisme de chance"),
        new Quest("Le labyrinthe vivant", "Traverse le labyrinthe généré près de toi.", "Graine de poche"),
        new Quest("La tour express", "Atteins le sommet de la tour générée.", "Boussole des failles"),
        new Quest("Le pont suspendu", "Traverse le pont généré sans tomber.", "Pli spatial"),
        new Quest("Chasseur de monstres", "Survis à une vague de monstres.", "Cœur du Phénix"),
        new Quest("Défense de l'avant-poste", "Repousse les monstres près de l'avant-poste.", "Cube instable"),
        new Quest("Le parcours des sauts", "Termine le parcours généré.", "Graine de poche"),
        new Quest("Explorateur des cavernes", "Trouve une grotte et rapporte du minerai.", "Prisme de chance"),
        new Quest("La livraison express", "Apporte du pain et du fer à un villageois.", "Boussole des failles"),
        new Quest("Le survivant", "Passe une nuit dehors sans dormir.", "Cœur du Phénix"),
        new Quest("Le mineur prudent", "Récupère du charbon, du cuivre et du fer.", "Prisme de chance"),
        new Quest("Le botaniste", "Récolte quatre plantes ou cultures différentes.", "Graine de poche"),
        new Quest("Le gardien du trésor", "Trouve un coffre dans une structure.", "Pli spatial"),
        new Quest("La course contre-la-montre", "Atteins le point lumineux indiqué par les particules.", "Boussole des failles"),
        new Quest("Le défi du ravin", "Traverse un ravin et reviens vivant.", "Cœur du Phénix"),
        new Quest("Le collectionneur rare", "Récupère un objet peu commun.", "Prisme de chance"),
        new Quest("La petite forteresse", "Explore la forteresse générée.", "Cube instable"),
        new Quest("Le veilleur", "Reste dans la zone de défi jusqu'à la fin de la vague.", "Cœur du Phénix")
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
    private final Map<UUID, Integer> questProgress = new ConcurrentHashMap<>();
    private final Map<UUID, BlockPos> bridgeFinish = new ConcurrentHashMap<>();
    private final Map<UUID, BlockPos> bridgeReturn = new ConcurrentHashMap<>();
    private boolean questDaysLoaded = false;
    private final Map<UUID, BlockPos> challengeFinish = new ConcurrentHashMap<>();
    private record TemporaryBuild(ServerLevel level, Map<BlockPos, BlockState> blocks, long expiresAt) {}
    private final Map<UUID, TemporaryBuild> temporaryBuilds = new ConcurrentHashMap<>();
    private UUID currentBuilder;
    private record WheelSpin(String[] prizes, int roll, int ticksLeft) {}
    private final Map<UUID, WheelSpin> wheelSpins = new ConcurrentHashMap<>();
    private int lastEventIndex = -1;
    private long serverTicks;
    private long nextEventTick = 12000L;

    @Override
    public void onInitialize() {
        PayloadTypeRegistry.clientboundPlay().register(WheelPayload.TYPE, WheelPayload.CODEC);
        Relics.initialize();
        LOGGER.info("DailyChaos : reliques, quêtes et anomalies activées !");
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
            dispatcher.register(Commands.literal("dailychaos")
                .executes(context -> { showStatus(context.getSource().getPlayerOrException()); return 1; })
                .then(Commands.literal("quete").executes(context -> { showQuest(context.getSource().getPlayerOrException()); return 1; }))
                .then(Commands.literal("complete").executes(context -> { completeQuest(context.getSource().getPlayerOrException()); return 1; }))
                .then(Commands.literal("event").executes(context -> { triggerEvent(context.getSource().getPlayerOrException()); return 1; }))
                .then(Commands.literal("pont").executes(context -> { ServerPlayer p = context.getSource().getPlayerOrException(); BlockPos oldReturn = bridgeReturn.remove(p.getUUID()); if (oldReturn != null) p.teleportTo(oldReturn.getX() + 0.5, oldReturn.getY() + 1.0, oldReturn.getZ() + 0.5); cleanupBuild(p.getUUID()); bridgeFinish.remove(p.getUUID()); challengeFinish.remove(p.getUUID()); currentBuilder = p.getUUID(); generateBridge(p); currentBuilder = null; return 1; }))
                .then(Commands.literal("fail").executes(context -> { failQuest(context.getSource().getPlayerOrException()); return 1; }))
                .then(Commands.literal("help").executes(context -> {
                    ServerPlayer p = context.getSource().getPlayerOrException();
                    p.sendSystemMessage(Component.literal("§6§lDailyChaos - Guide"));
                    p.sendSystemMessage(Component.literal("§e/dailychaos §7- tableau de bord"));
                    p.sendSystemMessage(Component.literal("§e/dailychaos quete §7- quête du jour"));
                    p.sendSystemMessage(Component.literal("§e/dailychaos complete §7- valider la quête (sur l'honneur)"));
                    p.sendSystemMessage(Component.literal("§e/dailychaos event §7- tester un événement"));
                    p.sendSystemMessage(Component.literal("§e/dailychaos pont §7- générer le pont suspendu maintenant"));
                    p.sendSystemMessage(Component.literal("§e/dailychaos fail §7- déclarer un échec et recevoir un malus"));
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
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, damageSource) -> {
            if (!(entity instanceof Mob)) return;
            if (!(damageSource.getEntity() instanceof ServerPlayer player)) return;
            trackProgress(player, "kill", 1);
        });
        PlayerBlockBreakEvents.AFTER.register((world, player, pos, state, blockEntity) -> {
            if (player instanceof ServerPlayer serverPlayer) {
                String category = state.getBlock().getDescriptionId().contains("ore") ? "ore" : "block";
                trackProgress(serverPlayer, category, 1);
            }
        });
        ServerTickEvents.END_SERVER_TICK.register(this::onServerTick);
    }

    private void onServerTick(MinecraftServer server) {
        loadQuestDays(server);
        serverTicks++;
        long day = serverTicks / 24000L;
        if (serverTicks % 1200L == 0L) saveQuestDays(server);
        for (var entry : temporaryBuilds.entrySet()) {
            TemporaryBuild build = entry.getValue();
            if (serverTicks >= build.expiresAt()) {
                ServerPlayer owner = server.getPlayerList().getPlayer(entry.getKey());
                BlockPos safeReturn = bridgeReturn.remove(entry.getKey());
                if (owner != null && safeReturn != null) owner.teleportTo(safeReturn.getX() + 0.5, safeReturn.getY() + 1.0, safeReturn.getZ() + 0.5);
                cleanupBuild(entry.getKey());
            }
        }
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            tickWheel(player);
            BlockPos finish = bridgeFinish.get(player.getUUID());
            if (finish != null && player.level() == server.getLevel(player.level().dimension())
                && player.blockPosition().closerThan(finish, 2.5)) {
                BlockPos safeReturn = bridgeReturn.remove(player.getUUID());
                if (safeReturn != null) player.teleportTo(safeReturn.getX() + 0.5, safeReturn.getY() + 1.0, safeReturn.getZ() + 0.5);
                cleanupBuild(player.getUUID());
                bridgeFinish.remove(player.getUUID());
                player.sendSystemMessage(Component.literal("§a§lBRAVO ! Tu as atteint l'autre extrémité du pont !"));
                completeQuest(player);
            }
            BlockPos objective = challengeFinish.get(player.getUUID());
            if (objective != null && player.blockPosition().closerThan(objective, 2.5)) {
                challengeFinish.remove(player.getUUID());
                cleanupBuild(player.getUUID());
                player.sendSystemMessage(Component.literal("§a§lÉPREUVE TERMINÉE ! Bien joué !"));
                completeQuest(player);
            }
            Long previous = lastAnnouncedDay.get(player.getUUID());
            if (previous == null || previous.longValue() != day) {
                lastAnnouncedDay.put(player.getUUID(), day);
                saveQuestDays(server);
                questProgress.put(player.getUUID(), 0);
                announceQuest(player, day);
            }
        }
        if (serverTicks >= nextEventTick && !server.getPlayerList().getPlayers().isEmpty()) {
            nextEventTick = serverTicks + 9000L + (long)(Math.random() * 15000L);
            int eventIndex = (int)(Math.random() * (EVENTS.size() - 1));
            if (eventIndex >= lastEventIndex) eventIndex++;
            lastEventIndex = eventIndex;
            String event = EVENTS.get(eventIndex);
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
        p.sendSystemMessage(Component.literal("§7Récompense de base : §d" + q.reward()));
        p.sendSystemMessage(Component.literal("§7Difficulté : §e" + difficultyFor(day, p) + "/5"));
        String title = q.title().toLowerCase();
        BlockPos oldReturn = bridgeReturn.remove(p.getUUID());
        if (oldReturn != null) p.teleportTo(oldReturn.getX() + 0.5, oldReturn.getY() + 1.0, oldReturn.getZ() + 0.5);
        currentBuilder = p.getUUID();
        cleanupBuild(p.getUUID());
        bridgeFinish.remove(p.getUUID());
        challengeFinish.remove(p.getUUID());
        if (title.contains("labyrinthe vivant")) generateMaze(p);
        else if (title.contains("pont suspendu")) generateBridge(p);
        else if (title.contains("tour express")) generateTower(p);
        else if (title.contains("parcours des sauts")) generateParkour(p);
        else if (title.contains("petite forteresse")) generateFortress(p);
        currentBuilder = null;
        p.sendSystemMessage(Component.literal("§aLe mod suit automatiquement ta progression pour les défis compatibles."));
        if (Math.floorMod(day, 7L) == 6L) {
            String special = WEEKLY.get(Math.floorMod((int)(day / 7L), WEEKLY.size()));
            p.sendSystemMessage(Component.literal("§d§lQUÊTE ÉPIQUE DE LA SEMAINE : §f" + special));
        }
    }

    private void loadQuestDays(MinecraftServer server) {
        if (questDaysLoaded) return;
        questDaysLoaded = true;
        Path file = server.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).resolve("data").resolve("dailychaos-days.properties");
        if (!Files.exists(file)) return;
        Properties props = new Properties();
        try (InputStream in = Files.newInputStream(file)) {
            props.load(in);
            serverTicks = Long.parseLong(props.getProperty("_serverTicks", "0"));
            for (String key : props.stringPropertyNames()) {
                if (key.equals("_serverTicks")) continue;
                try { lastAnnouncedDay.put(UUID.fromString(key), Long.parseLong(props.getProperty(key))); }
                catch (RuntimeException ignored) {}
            }
        } catch (IOException e) { LOGGER.warn("Impossible de charger les jours DailyChaos", e); }
    }

    private void saveQuestDays(MinecraftServer server) {
        Path file = server.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).resolve("data").resolve("dailychaos-days.properties");
        try {
            Files.createDirectories(file.getParent());
            Properties props = new Properties();
            props.setProperty("_serverTicks", Long.toString(serverTicks));
            lastAnnouncedDay.forEach((id, value) -> props.setProperty(id.toString(), Long.toString(value)));
            try (OutputStream out = Files.newOutputStream(file)) { props.store(out, "DailyChaos quest days"); }
        } catch (IOException e) { LOGGER.warn("Impossible de sauvegarder les jours DailyChaos", e); }
    }

    private void showStatus(ServerPlayer p) {
        p.sendSystemMessage(Component.literal("§5§l✦ DAILYCHAOS ✦"));
        p.sendSystemMessage(Component.literal("§fProgression de l'histoire : §eChapitre " + (storyStep.getOrDefault(p.getUUID(), 0) + 1) + "/5"));
        p.sendSystemMessage(Component.literal("§7Utilise /dailychaos quete pour ton objectif."));
        p.sendSystemMessage(Component.literal("§7Reliques : tiens-en une en main et fais clic droit pour l’activer."));
    }

    private void showQuest(ServerPlayer p) {
        long day = ((ServerLevel) p.level()).getServer().overworld().getLevelData().getDayTime() / 24000L;
        Quest q = QUESTS.get(questIndex(p, day));
        p.sendSystemMessage(Component.literal("§6§l===== JOURNAL DE QUÊTES ====="));
        p.sendSystemMessage(Component.literal("§e" + q.title()));
        p.sendSystemMessage(Component.literal("§fObjectif : " + q.objective()));
        p.sendSystemMessage(Component.literal("§dRécompense de base : " + q.reward()));
        p.sendSystemMessage(Component.literal("§7Difficulté : §e" + difficultyFor(day, p) + "/5"));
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
        long day = ((ServerLevel) p.level()).getServer().overworld().getLevelData().getDayTime() / 24000L;
        if (bridgeFinish.containsKey(p.getUUID()) || challengeFinish.containsKey(p.getUUID())) {
            p.sendSystemMessage(Component.literal("§eTermine le parcours jusqu'à son point d'arrivée : la récompense se débloquera automatiquement."));
            return;
        }
        if (completedDay.getOrDefault(p.getUUID(), Long.MIN_VALUE) == day) {
            p.sendSystemMessage(Component.literal("§cTu as déjà terminé la quête du jour."));
            return;
        }
        completedDay.put(p.getUUID(), day);
        cleanupBuild(p.getUUID());
        bridgeFinish.remove(p.getUUID());
        challengeFinish.remove(p.getUUID());
        Quest q = QUESTS.get(questIndex(p, day));
        giveRelic(p, q.reward());
        spinRewardWheel(p, difficultyFor(day, p));
        if (q.title().toLowerCase().contains("monstres") || q.title().toLowerCase().contains("chasseur") || q.title().toLowerCase().contains("défense")) giveChallengeGear(p, difficultyFor(day, p));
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

    private void trackProgress(ServerPlayer p, String action, int amount) {
        long day = ((ServerLevel) p.level()).getServer().overworld().getLevelData().getDayTime() / 24000L;
        if (completedDay.getOrDefault(p.getUUID(), Long.MIN_VALUE) == day) return;
        Quest q = QUESTS.get(questIndex(p, day));
        String title = q.title().toLowerCase();
        boolean matches = (action.equals("kill") && (title.contains("monstres") || title.contains("chasseur") || title.contains("défense") || title.contains("veilleur")))
            || (action.equals("ore") && title.contains("mineur"))
            || (action.equals("block") && title.contains("collectionneur"));
        if (!matches) return;
        int goal = title.contains("veilleur") ? 8 : title.contains("mineur") ? 8 : title.contains("collectionneur") ? 12 : 5;
        int progress = questProgress.merge(p.getUUID(), amount, Integer::sum);
        p.sendSystemMessage(Component.literal("§e[DAILYCHAOS] Progression : " + Math.min(progress, goal) + "/" + goal));
        if (progress >= goal) {
            p.sendSystemMessage(Component.literal("§a§lDÉFI RÉUSSI AUTOMATIQUEMENT !"));
            completeQuest(p);
        }
    }

    private int difficultyFor(long day, ServerPlayer p) {
        int timeLevel = 1 + (int)Math.floorMod(day / 3L, 5L);
        int storyLevel = Math.min(5, storyStep.getOrDefault(p.getUUID(), 0) + 1);
        return Math.min(5, Math.max(timeLevel, storyLevel));
    }

    private void spinRewardWheel(ServerPlayer p, int difficulty) {
        String[] prizes = difficulty >= 5
            ? new String[]{"Cœur du Phénix", "Cube instable", "Pli spatial", "Prisme de chance", "Boussole des failles"}
            : difficulty >= 3
                ? new String[]{"Prisme de chance", "Graine de poche", "Boussole des failles", "Pli spatial", "8 diamants"}
                : new String[]{"Graine de poche", "Prisme de chance", "16 fers", "8 ors", "Boussole des failles"};
        int roll = (int)(Math.random() * prizes.length);
        wheelSpins.put(p.getUUID(), new WheelSpin(prizes, roll, 160));
        ServerPlayNetworking.send(p, new WheelPayload(String.join("|", prizes), roll, 160));
        run(p, "playsound minecraft:block.note_block.pling master @s ~ ~ ~ 1 1.4");
        run(p, "particle minecraft:firework ~ ~1 ~ 0.6 0.6 0.6 0.02 18 force");
    }

    private void tickWheel(ServerPlayer p) {
        WheelSpin spin = wheelSpins.get(p.getUUID());
        if (spin == null) return;
        int left = spin.ticksLeft();
        if (left % 12 == 0) {
            int step = (160 - left) / 12;
            run(p, "playsound minecraft:block.note_block.hat master @s ~ ~ ~ 0.55 " + (0.65F + Math.min(step, 20) * 0.035F));
            run(p, "particle minecraft:happy_villager ~ ~1 ~ 0.25 0.35 0.25 0.01 5 force");
        }
        if (left <= 1) {
            wheelSpins.remove(p.getUUID());
            String prize = spin.prizes()[spin.roll()];
            if (prize.endsWith("diamants")) run(p, "give @s minecraft:diamond 8");
            else if (prize.endsWith("fers")) run(p, "give @s minecraft:iron_ingot 16");
            else if (prize.endsWith("ors")) run(p, "give @s minecraft:gold_ingot 8");
            else giveRelic(p, prize);
            p.sendSystemMessage(Component.literal("§a§l✦ RÉCOMPENSE DAILYCHAOS : §e" + prize + " §a✦"));
            run(p, "playsound minecraft:ui.toast.challenge_complete master @s ~ ~ ~ 0.9 1");
        } else wheelSpins.put(p.getUUID(), new WheelSpin(spin.prizes(), spin.roll(), left - 1));
    }

    private void giveChallengeGear(ServerPlayer p, int difficulty) {
        if (difficulty <= 2) {
            run(p, "give @s minecraft:iron_sword");
            run(p, "give @s minecraft:shield");
            run(p, "give @s minecraft:iron_helmet");
        } else if (difficulty <= 4) {
            run(p, "give @s minecraft:iron_sword");
            run(p, "give @s minecraft:iron_chestplate");
            run(p, "give @s minecraft:shield");
            run(p, "give @s minecraft:cooked_beef 8");
        } else {
            run(p, "give @s minecraft:diamond_sword");
            run(p, "give @s minecraft:diamond_helmet");
            run(p, "give @s minecraft:diamond_chestplate");
            run(p, "give @s minecraft:golden_apple");
            run(p, "give @s minecraft:cooked_beef 16");
        }
    }

    private void failQuest(ServerPlayer p) {
        long day = ((ServerLevel) p.level()).getServer().overworld().getLevelData().getDayTime() / 24000L;
        p.sendSystemMessage(Component.literal("§c§lÉCHEC DU DÉFI ! §7La roue des malus tourne..."));
        int malus = (int)(Math.random() * 4);
        if (malus == 0) run(p, "effect give @s minecraft:slowness 45 0 true");
        else if (malus == 1) run(p, "effect give @s minecraft:weakness 45 0 true");
        else if (malus == 2) run(p, "effect give @s minecraft:mining_fatigue 35 0 true");
        else run(p, "clear @s minecraft:gold_ingot");
        p.sendSystemMessage(Component.literal("§cMalus appliqué. Réessaie au prochain défi !"));
    }

    private int challengeY(ServerPlayer p) {
        return Math.min(300, Math.max(200, p.getBlockY() + 40));
    }

    private boolean areaIsClear(ServerLevel level, int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
        for (int x = minX; x <= maxX; x++) {
            for (int y = minY; y <= maxY; y++) {
                for (int z = minZ; z <= maxZ; z++) {
                    if (!level.getBlockState(new BlockPos(x, y, z)).isAir()) return false;
                }
            }
        }
        return true;
    }

    private void put(ServerLevel level, int x, int y, int z, net.minecraft.world.level.block.Block block) {
        BlockPos pos = new BlockPos(x, y, z);
        if (level.getBlockState(pos).isAir()) {
            BlockState placed = block.defaultBlockState();
            level.setBlock(pos, placed, 3);
            if (currentBuilder != null) {
                TemporaryBuild old = temporaryBuilds.get(currentBuilder);
                Map<BlockPos, BlockState> tracked = old == null ? new ConcurrentHashMap<>() : old.blocks();
                tracked.put(pos.immutable(), placed);
                temporaryBuilds.put(currentBuilder, new TemporaryBuild(level, tracked, serverTicks + 20L * 60L * 15L));
            }
        }
    }

    private void cleanupBuild(UUID playerId) {
        TemporaryBuild build = temporaryBuilds.remove(playerId);
        if (build == null) return;
        for (var entry : build.blocks().entrySet()) {
            BlockPos pos = entry.getKey();
            if (build.level().getBlockState(pos).equals(entry.getValue())) {
                build.level().setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            }
        }
    }

    private boolean isBridgeGap(int dx, int difficulty) {
        int gaps = 5 + difficulty;
        for (int i = 0; i < gaps; i++) {
            int start = 5 + (i * 50) / Math.max(1, gaps - 1);
            int length = (i % 2 == 0 || difficulty >= 4) ? 3 : 2;
            if (dx >= start && dx < start + length) return true;
        }
        return false;
    }

    private void generateBridge(ServerPlayer p) {
        ServerLevel level = (ServerLevel) p.level();
        int x = p.getBlockX();
        int z = p.getBlockZ();
        int y = challengeY(p);
        if (!areaIsClear(level, x - 32, y, z - 3, x + 32, y + 3, z + 3)) {
            p.sendSystemMessage(Component.literal("§cPont annulé : l'espace en hauteur n'est pas entièrement libre. Ta construction n'a pas été modifiée. Éloigne-toi d'un endroit encombré et attends une prochaine tentative."));
            return;
        }
        int difficulty = difficultyFor(((ServerLevel) p.level()).getServer().overworld().getLevelData().getDayTime() / 24000L, p);
        for (int dx = -30; dx <= 30; dx++) {
            boolean gap = isBridgeGap(dx + 30, difficulty);
            if (!gap) for (int dz = -1; dz <= 1; dz++) put(level, x + dx, y, z + dz, Blocks.SPRUCE_PLANKS);
            if (!gap && Math.abs(dx) >= 27) {
                for (int dz : new int[]{-1, 1}) {
                    put(level, x + dx, y + 1, z + dz, Blocks.OAK_FENCE);
                    put(level, x + dx, y + 2, z + dz, Blocks.OAK_FENCE);
                }
            }
        }
        for (int dx : new int[]{-30, 30}) {
            for (int dz = -2; dz <= 2; dz++) put(level, x + dx, y, z + dz, Blocks.SPRUCE_PLANKS);
            put(level, x + dx, y + 1, z, Blocks.LANTERN);
        }
        bridgeReturn.put(p.getUUID(), p.blockPosition());
        p.teleportTo(x - 29.0, y + 1.0, z + 0.5);
        p.fallDistance = 0.0F;
        BlockPos finish = new BlockPos(x + 30, y + 1, z);
        bridgeFinish.put(p.getUUID(), finish);
        p.sendSystemMessage(Component.literal("§aPont suspendu de 60 blocs généré à Y=" + y + " ! Tu es téléporté au DÉBUT."));
        p.sendSystemMessage(Component.literal("§eDifficulté " + difficulty + "/5 : parcours long avec des séries de trous de 1 à 3 blocs. Garde ton élan !"));
    }

    private void generateTower(ServerPlayer p) {
        ServerLevel level = (ServerLevel) p.level();
        int x = p.getBlockX();
        int z = p.getBlockZ();
        int y = Math.min(challengeY(p), 270);
        if (!areaIsClear(level, x - 4, y, z - 4, x + 4, y + 47, z + 4)) {
            p.sendSystemMessage(Component.literal("§cTour annulée : l'espace en hauteur est occupé. Aucun bloc n'a été modifié."));
            return;
        }
        for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) put(level, x + dx, y, z + dz, Blocks.STONE_BRICKS);
        for (int h = 0; h <= 45; h++) {
            for (int dx = -2; dx <= 2; dx++) {
                for (int dz = -2; dz <= 2; dz++) {
                    if (Math.abs(dx) == 2 || Math.abs(dz) == 2) put(level, x + dx, y + h, z + dz, Blocks.STONE_BRICKS);
                }
            }
            put(level, x, y + h, z + 1, Blocks.STONE_BRICKS);
            if (h >= 1) put(level, x, y + h, z, Blocks.LADDER);
        }
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) put(level, x + dx, y + 46, z + dz, Blocks.GOLD_BLOCK);
        p.teleportTo(x + 0.5, y + 1.0, z + 0.5);
        p.fallDistance = 0.0F;
        challengeFinish.put(p.getUUID(), new BlockPos(x, y + 47, z));
        p.sendSystemMessage(Component.literal("§aTour de 45 blocs générée à Y=" + y + " ! Grimpe jusqu'à la plateforme dorée."));
    }

    private void generateParkour(ServerPlayer p) {
        ServerLevel level = (ServerLevel) p.level();
        int x = p.getBlockX();
        int z = p.getBlockZ();
        int y = challengeY(p);
        int difficulty = difficultyFor(((ServerLevel) p.level()).getServer().overworld().getLevelData().getDayTime() / 24000L, p);
        int spacing = difficulty <= 2 ? 3 : 4;
        int length = 12 * spacing + 2;
        if (!areaIsClear(level, x - 3, y, z - 3, x + length + 2, y + 12, z + 3)) {
            p.sendSystemMessage(Component.literal("§cParcours annulé : l'espace nécessaire n'est pas libre. Aucun bloc n'a été modifié."));
            return;
        }
        for (int i = 0; i < 13; i++) {
            int px = x + i * spacing;
            int py = y + (i % 3) * (difficulty >= 4 ? 2 : 1);
            int halfWidth = difficulty >= 3 ? 0 : 1;
            for (int dx = 0; dx < (difficulty >= 4 ? 1 : 2); dx++)
                for (int dz = -halfWidth; dz <= halfWidth; dz++) put(level, px + dx, py, z + dz, Blocks.SMOOTH_STONE);
        }
        for (int dz = -1; dz <= 1; dz++) put(level, x + 12 * spacing, y + (difficulty >= 4 ? 3 : 2), z + dz, Blocks.GOLD_BLOCK);
        p.teleportTo(x + 0.5, y + 1.0, z + 0.5);
        p.fallDistance = 0.0F;
        challengeFinish.put(p.getUUID(), new BlockPos(x + 12 * spacing, y + (difficulty >= 4 ? 3 : 2) + 1, z));
        p.sendSystemMessage(Component.literal("§aParcours de 13 plateformes niveau " + difficulty + "/5 généré à Y=" + y + " ! Rejoins la plateforme dorée tout au bout."));
    }

    private void generateFortress(ServerPlayer p) {
        ServerLevel level = (ServerLevel) p.level();
        int x = p.getBlockX();
        int z = p.getBlockZ();
        int y = challengeY(p);
        if (!areaIsClear(level, x - 11, y, z - 11, x + 11, y + 7, z + 11)) {
            p.sendSystemMessage(Component.literal("§cForteresse annulée : l'espace en hauteur est occupé. Aucun bloc n'a été modifié."));
            return;
        }
        for (int dx = -10; dx <= 10; dx++) for (int dz = -10; dz <= 10; dz++) {
            put(level, x + dx, y, z + dz, Blocks.STONE_BRICKS);
            if ((Math.abs(dx) == 10 || Math.abs(dz) == 10) && !(dx == 0 && dz == -10)) {
                for (int h = 1; h <= 5; h++) put(level, x + dx, y + h, z + dz, Blocks.STONE_BRICKS);
            }
        }
        for (int dx : new int[]{-10, 10}) for (int dz : new int[]{-10, 10}) {
            for (int h = 6; h <= 7; h++) put(level, x + dx, y + h, z + dz, Blocks.STONE_BRICKS);
        }
        for (int h = 1; h <= 4; h++) for (int d = -9; d <= 9; d++) {
            if (d != -6 && d != 6) put(level, x, y + h, z + d, Blocks.STONE_BRICKS);
            if (d != -6 && d != 6) put(level, x + d, y + h, z, Blocks.STONE_BRICKS);
        }
        put(level, x, y + 1, z, Blocks.CHEST);
        p.teleportTo(x + 0.5, y + 1.0, z - 9.5);
        p.fallDistance = 0.0F;
        challengeFinish.put(p.getUUID(), new BlockPos(x, y + 1, z));
        p.sendSystemMessage(Component.literal("§aPetite forteresse générée à Y=" + y + " ! Entre et trouve le coffre au centre."));
    }

    private void generateMaze(ServerPlayer p) {
        ServerLevel level = (ServerLevel) p.level();
        int x = p.getBlockX();
        int z = p.getBlockZ();
        int y = challengeY(p);
        if (!areaIsClear(level, x - 12, y, z - 12, x + 12, y + 4, z + 12)) {
            p.sendSystemMessage(Component.literal("§cLabyrinthe annulé : l'espace en hauteur n'est pas libre. Aucun bloc n'a été modifié."));
            return;
        }
        for (int dx = -12; dx <= 12; dx++) for (int dz = -12; dz <= 12; dz++) put(level, x + dx, y, z + dz, Blocks.STONE_BRICKS);
        for (int dx = -12; dx <= 12; dx++) {
            for (int h = 1; h <= 2; h++) {
                if (dx != -11) put(level, x + dx, y + h, z - 12, Blocks.STONE_BRICKS);
                if (dx != 11) put(level, x + dx, y + h, z + 12, Blocks.STONE_BRICKS);
            }
        }
        for (int dz = -12; dz <= 12; dz++) {
            for (int h = 1; h <= 2; h++) {
                put(level, x - 12, y + h, z + dz, Blocks.STONE_BRICKS);
                if (dz != 11) put(level, x + 12, y + h, z + dz, Blocks.STONE_BRICKS);
            }
        }
        for (int h = 1; h <= 2; h++) {
            for (int dz = -10; dz <= 10; dz++) if (dz != -8 && dz != 7) put(level, x - 6, y + h, z + dz, Blocks.STONE_BRICKS);
            for (int dz = -10; dz <= 10; dz++) if (dz != 8 && dz != -7) put(level, x, y + h, z + dz, Blocks.STONE_BRICKS);
            for (int dz = -10; dz <= 10; dz++) if (dz != -8 && dz != 7) put(level, x + 6, y + h, z + dz, Blocks.STONE_BRICKS);
        }
        put(level, x - 11, y + 1, z - 11, Blocks.EMERALD_BLOCK);
        put(level, x + 11, y + 1, z + 11, Blocks.GOLD_BLOCK);
        p.teleportTo(x - 11.0, y + 1.0, z - 10.0);
        p.fallDistance = 0.0F;
        challengeFinish.put(p.getUUID(), new BlockPos(x + 11, y + 1, z + 11));
        p.sendSystemMessage(Component.literal("§aGrand labyrinthe 25×25 généré à Y=" + y + " ! Départ : émeraude, sortie : or."));
        p.sendSystemMessage(Component.literal("§7La zone a été vérifiée avant construction : aucun bloc existant n'a été remplacé."));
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
