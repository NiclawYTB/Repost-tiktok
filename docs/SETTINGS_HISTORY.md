# Module Paramètres & Historique

Développé sur la branche `feature/settings-history`. Le projet reste un shell Android initial : le module vidéo et le service de bulle ne sont pas inclus ni modifiés.

## Paramètres
- Hashtags ajout/suppression/modification, activation individuelle, normalisation et anti-doublons insensibles à la casse.
- Aperçu basé sur la légende par défaut et les tags actifs; le composeur évite d'ajouter un hashtag déjà présent.
- Légende par défaut et mode d'insertion (dans la légende ou section séparée modifiable).
- Preferences DataStore : thème clair/sombre, préférence d'activation de la bulle, destination d'ouverture, politique d'import, nettoyage des temporaires.
- Réinitialisation avec dialogue de confirmation.
- Le réglage de bulle ne démarre/arrête pas de service : le module overlay doit observer la préférence et gérer les permissions Android.
- Le mode d'import et le nettoyage sont des préférences d'intention; aucun traitement de fichier n'est exécuté par cet écran.

## Historique
Room stocke heure epoch, nom du fichier, légende, hashtags, état, erreur et lien publié optionnel.
Statuts enum : PREPARED, SENT_TO_TIKTOK, AWAITING_CONFIRMATION, PUBLISHED, FAILED.
L'UI liste les entrées, affiche les détails, copie une ancienne légende, supprime une entrée ou efface la base avec confirmation. La liste reste vide jusqu'à ce qu'un module de traitement appelle HistoryViewModel.record(...). Aucun faux historique ou succès n'est créé automatiquement.

Exemple :
```kotlin
historyViewModel.record(
    HistoryEntry(
        timestamp = System.currentTimeMillis(),
        videoFileName = draft.fileName,
        caption = caption,
        hashtags = selectedTags.joinToString(" "),
        status = OperationStatus.PREPARED
    )
)
```
Utiliser `updateOutcome` pour les états de progression/échec. `confirmPublished` doit être appelé uniquement après une vraie confirmation TikTok. Aucun mot de passe ni jeton ne doit être enregistré.

## Build & tests
CI GitHub Actions : `.github/workflows/android-ci.yml` configure JDK 17 et SDK Android 35, exécute les tests JVM puis assemble l'APK debug avec Gradle 8.13. En local :
```bash
gradle :app:testDebugUnitTest :app:assembleDebug
```
Le wrapper Gradle n'est pas encore commité. Tests actuels : validation, dédoublonnage et composition des hashtags. Room/DataStore demandent encore des tests de persistance dédiés.

## Limites d'intégration
- Le thème clair/sombre est maintenant appliqué dans le shell.
- Les écrans Paramètres/Historique sont navigables depuis l'activité shell.
- L'agent vidéo doit injecter les opérations dans l'historique et utiliser le composeur de légende.
- La bulle doit réagir à `floatingBubbleEnabled`; aucun service n'est démarré par le module.
- L'application est un shell settings/history, pas encore l'expérience de repost complète.
