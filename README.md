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
- Release : le même run contient `repost-tiktok-release`, signé si les secrets `KEYSTORE_BASE64` et `KEYSTORE_PASSWORD` existent dans le dépôt, non signé sinon. Ne jamais commiter la clé.

## Version légère (`light/`)
Même appli, même signature, écrans refaits sans Compose ni AndroidX. `light/build.sh` produit l'APK signé sans Gradle, avec les modules `:overlay`, `:url-validator`, `:link-resolver` et `:media-policy`. C'est la version installée sur le téléphone. Augmenter `versionCode` dans `light/AndroidManifest.xml` à chaque envoi.

## Modules
- `:app` : écrans Compose, réglages, historique, partage vers TikTok
- `:overlay` : bulle flottante (voir [overlay/README.md](overlay/README.md))
- `:url-validator` : validation des liens TikTok, sans réseau
- `:media-policy` : contrôle local des métadonnées (format, taille, durée, dimensions) avant aperçu/partage
- `:video-metadata` : lecture Android des métadonnées du fichier sélectionné, via ContentResolver et MediaMetadataRetriever
- `:link-resolver` : import d'une vidéo publique depuis son lien (voir [modules/link-resolver/README.md](modules/link-resolver/README.md))

## Import et limites
Les vidéos viennent du téléphone ou d'un lien TikTok public. Le module `:media-policy` accepte les formats vidéo listés dans sa documentation, avec une limite par défaut de 1 Gio et 10 minutes. Il refuse les tailles ou formats inconnus.
L'import par lien lit la page publique, sans compte ni contournement : TikTok peut le refuser à tout moment. Republie uniquement du contenu dont tu détiens les droits ou que tu es autorisé à réutiliser. Une fois la vidéo téléchargée, TikTok s'ouvre directement et la légende est copiée ; la publication se confirme dans TikTok.

## Autorisations
- Internet : utilisé uniquement pour l'import par lien.
- Superposition (`SYSTEM_ALERT_WINDOW`) : demandée quand tu actives la bulle.
- Notifications : la bulle tourne en service de premier plan, avec une notification pour la masquer.

## Limites
- L'historique indique « Préparé » après l'ouverture du partage : Android ne dit pas si la publication a abouti.
- Pas encore pris en compte : « À l'ouverture » et « Import vidéo ».

## Import vidéo validé
Le sélecteur Android OpenDocument garde l'accès au fichier quand le fournisseur le permet. Avant de l'afficher ou de le partager, l'application lit ses métadonnées puis applique la politique locale. Les fichiers inconnus, non lisibles, au format non pris en charge, trop lourds ou trop longs sont refusés avec un message utilisateur. Le contrôle ne scanne pas les fichiers contre les malwares et ne vérifie pas les droits de republication.
