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

## Autorisations
- Superposition (`SYSTEM_ALERT_WINDOW`) : demandée quand tu actives la bulle.
- Notifications : la bulle tourne en service de premier plan, avec une notification pour la masquer.

## Limites
- Un lien est vérifié, jamais téléchargé : la vidéo vient du téléphone.
- L'historique indique « Préparé » après l'ouverture du partage : Android ne dit pas si la publication a abouti.
- Pas encore pris en compte : « À l'ouverture », « Import vidéo » et « Nettoyer les fichiers temporaires ».
