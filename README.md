# DailyChaos

Un mod Minecraft Java/Fabric centré sur les quêtes quotidiennes, les anomalies imprévisibles et les reliques magiques uniques.

## Contenu

- 12 quêtes quotidiennes scénarisées.
- 4 quêtes épiques hebdomadaires.
- Progression d'une histoire en 5 chapitres.
- Anomalies aléatoires qui surviennent pendant la partie.
- 6 véritables objets enregistrés sous l'identifiant `dailychaos` :
  - **Boussole des failles** : vitesse et vision nocturne.
  - **Graine de poche** : saut amélioré et chute ralentie.
  - **Pli spatial** : petit déplacement instantané vers l'avant.
  - **Cœur du Phénix** : régénération et résistance au feu.
  - **Cube instable** : effet aléatoire.
  - **Prisme de chance** : effet de chance et particules.
- Les reliques s'activent au clic droit et sont réutilisables.
- Chaque relique possède son propre cooldown : Cube instable 8 s, Boussole 10 s, Graine 12 s, Prisme 15 s, Pli spatial 18 s, Cœur du Phénix 30 s.

## Commandes

- `/dailychaos` : tableau de bord.
- `/dailychaos quete` : journal et objectif du jour.
- `/dailychaos complete` : valider la quête (déclaration sur l'honneur).
- `/dailychaos event` : déclencher une anomalie de test.
- `/dailychaos help` : aide.

## Compilation

Le workflow GitHub Actions compile le mod à chaque push sur `main` et publie le JAR comme artefact de l'exécution Actions.

## Installation

Télécharge l'artefact `DailyChaos` d'une compilation réussie et place le JAR dans le dossier `mods` d'une instance Fabric Minecraft 26.4.1 avec Fabric API.

## Notes de développement

Les six reliques ont leurs propres identifiants d'objets DailyChaos. Elles s'activent avec un clic droit et déclenchent un cooldown individuel affiché par l'interface vanilla. Les définitions de modèles utilisent temporairement des modèles d'objets Minecraft existants ; des textures originales pourront les remplacer ensuite.

La validation de quête est manuelle pour le moment : le mod ne vérifie pas automatiquement chaque objectif. La progression d'histoire actuelle est conservée en mémoire pendant la session du serveur.
