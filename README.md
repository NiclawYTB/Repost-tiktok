# Repost-tiktok

Projet Android Kotlin / Jetpack Compose pour préparer une publication TikTok avec confirmation utilisateur. Respecter les consignes de [AGENT.md](AGENT.md) et l'architecture dans [ARCHITECTURE.md](ARCHITECTURE.md).

## Module paramètres et historique
Voir [docs/SETTINGS_HISTORY.md](docs/SETTINGS_HISTORY.md) pour les fonctionnalités, les points d'intégration et les commandes de build.

## Build
- Android Studio récent
- JDK 17
- Android SDK 35
- `./gradlew test :app:assembleDebug`
- Chaque push lance aussi ce build sur GitHub Actions ; l'APK debug est dans les artefacts du run.

## Modules
- `:app` : écrans Compose, réglages, historique, partage vers TikTok
- `:overlay` : bulle flottante (voir [overlay/README.md](overlay/README.md))
- `:url-validator` : validation des liens TikTok, sans réseau
- `:media-policy` : contrôle local des métadonnées (format, taille, durée, dimensions) avant aperçu/partage

## Import et limites
Les vidéos proviennent du Photo Picker/SAF du téléphone. Le module `:media-policy` accepte les formats vidéo listés dans sa documentation, avec une limite par défaut de 1 Gio et 10 minutes ; les limites peuvent être ajustées. Il refuse les tailles ou MIME inconnus au lieu de contourner le contrôle.
Un lien est vérifié, jamais téléchargé : l'app n'utilise pas de scraping non officiel. Republie uniquement du contenu dont tu détiens les droits ou que tu es autorisé à réutiliser.

## Autorisations
- Superposition (`SYSTEM_ALERT_WINDOW`) : demandée quand tu actives la bulle.
- Notifications : la bulle tourne en service de premier plan, avec une notification pour la masquer.

## Statut
Le module de politique média est ajouté au build et à la suite de tests JVM. L'appel depuis l'écran d'import et la validation réelle d'un URI restent à intégrer ; le module ne remplace pas Android MediaMetadataRetriever / ContentResolver.
