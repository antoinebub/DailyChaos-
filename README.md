# DailyChaos

Mod Minecraft Java avec Fabric : un défi différent chaque jour, des événements surprises et des récompenses.

## Fonctionnalités
- Défi quotidien annoncé automatiquement à chaque nouveau jour Minecraft.
- 15 défis de base avec une sélection déterministe par joueur et par jour.
- Défi hebdomadaire spécial.
- Événements surprises annoncés automatiquement à intervalles variables.
- Commandes : `/dailychaos`, `/dailychaos defi`, `/dailychaos complete`, `/dailychaos event`, `/dailychaos help`.
- Récompense de validation : 3 émeraudes ; bonus de 1 diamant le jour du défi hebdomadaire.

## Compilation
Le workflow GitHub Actions compile le mod à chaque push sur `main` et publie le JAR comme artefact dans l'exécution Actions.

## Installation
Récupère le fichier JAR de l'artefact GitHub Actions, puis place-le dans le dossier `mods` de ton instance Minecraft Fabric correspondant exactement aux versions configurées dans `gradle.properties`.

## Note
La commande `/dailychaos complete` distribue la récompense sur déclaration du joueur ; le mod ne vérifie pas automatiquement que l'objectif du défi a été accompli.
