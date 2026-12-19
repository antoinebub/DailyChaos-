# DailyChaos

Un mod Fabric solo qui annonce un défi différent à chaque nouveau jour Minecraft.

## Version cible
- Minecraft Java Edition 26.4.1
- Fabric Loader 0.20.1
- Java 25
- Fabric API 0.170.0+26.4.1

## Défis inclus dans cette première version
Exploration, construction, récolte, village, spéléologie, jardinage, cartographie, collection et expéditions.

Le défi est annoncé automatiquement dans le chat au début de chaque journée Minecraft pour chaque joueur.

## Compilation
Le workflow GitHub Actions compile le mod à chaque push sur `main`. Le fichier JAR est disponible dans les artefacts de l'exécution correspondante.

Pour compiler localement avec Java 25 et Gradle 9.8 :
```bash
gradle build
```

Le JAR se trouve dans `build/libs/`.
