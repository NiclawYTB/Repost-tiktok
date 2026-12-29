# Repost TikTok — Android MVP

Application native Android en Kotlin, Jetpack Compose, Material 3, Navigation Compose et Preferences DataStore.

## Fonctionnalités
- Accueil sombre et navigation Accueil / Aperçu / Légende / Réglages.
- Import vidéo depuis le sélecteur système Android (GetContent, MIME video/*).
- Aperçu vidéo local avec VideoView.
- Édition séparée de la légende et des hashtags.
- Hashtags par défaut chargés et enregistrés localement via Preferences DataStore.
- Partage vidéo et texte via Android Sharesheet. L'utilisateur choisit TikTok si disponible, puis vérifie et confirme manuellement la publication.
- Le message de statut indique un partage transmis, jamais une publication confirmée.

## Compilation
Prérequis : Android Studio récent, JDK 17, Android SDK 35, Android Gradle Plugin 8.7.3.
1. Cloner le dépôt et ouvrir la racine dans Android Studio.
2. Laisser Gradle synchroniser les dépendances.
3. Choisir la configuration app et un appareil Android 8.0+ ou émulateur.
4. Build > Make Project puis Run.

Commande attendue avec Gradle et SDK configurés : `./gradlew test :app:assembleDebug`.
Le wrapper Gradle n'est pas encore inclus.

## Tests
HashtagComposerTest vérifie le trim des presets, l'assemblage caption/hashtags et les champs vides. Les tests sont écrits, leur exécution doit être confirmée par un build Android réel.

## Architecture actuelle
- MainActivity.kt : activité, routes Compose, écrans et ViewModel.
- RepostViewModel : état de brouillon, DataStore et partage Android.
- DataStore Preferences : sauvegarde locale des hashtags.
- Android system picker : URI du média sélectionné, sans téléchargement réseau.

## Limites / suite
- Pas de téléchargement TikTok depuis une URL ; vidéo importée localement ou depuis source autorisée.
- Bulle flottante non intégrée à ce MVP UI.
- Pas de connexion TikTok, OAuth ni Content Posting API.
- Le partage générique peut ne pas préremplir la légende selon la version TikTok ; publication manuelle obligatoire.
- Pas encore d'affichage durée/résolution/taille, validation média avancée, historique ou états de chargement.
- Compilation non déclarée vérifiée tant qu'un build Android réel n'a pas été exécuté.

## Confidentialité
Aucun mot de passe TikTok demandé ou stocké. Les préférences sont locales. Le média reste référencé par son URI Android, sans envoi à un serveur.
